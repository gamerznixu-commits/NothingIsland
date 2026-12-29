package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.NothingIslandApp
import com.example.R
import com.example.data.IslandStateHub
import com.example.ui.overlay.IslandOverlayHost
import com.example.ui.theme.NothingIslandTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Event-driven foreground Service hosting the floating Dynamic Island capsule inside WindowManager.
 * - Completely hidden (`View.GONE`) when idle to eliminate visual clutter and GPU/touch overhead.
 * - Automatically aligned horizontally and vertically to the top DisplayCutout camera punch-hole.
 * - Uses distinctUntilChanged() so wm.updateViewLayout never interrupts active touch gestures.
 * - Collapses expanded pill immediately when the user taps outside.
 */
class IslandOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var systemMonitor: SystemEventMonitor? = null
    private var overlayAdded = false

    private var cutoutBaseXPx: Int = 0
    private var cutoutBaseYPx: Int = 0
    private var currentWindowFocusable: Boolean = false

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED

        createNotificationChannel()
        startForeground(
            NOTIFICATION_ID,
            buildForegroundNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )

        val app = application as? NothingIslandApp
        app?.let {
            serviceScope.launch {
                it.container.settingsRepository.configFlow.collect { cfg ->
                    IslandStateHub.setConfig(cfg)
                }
            }
        }

        systemMonitor = SystemEventMonitor(applicationContext).also { it.start() }
        attachOverlayWindow()
        observeLayoutChanges()

        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        IslandStateHub.updateRuntime { it.copy(overlayRunning = true) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!overlayAdded && Settings.canDrawOverlays(this)) {
            attachOverlayWindow()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun computeCutoutAnchorPx(wm: WindowManager, collapsedHeightDp: Float): Pair<Int, Int> {
        val metrics = wm.currentWindowMetrics
        val displayWidth = metrics.bounds.width()
        val cutout = metrics.windowInsets
            .getInsets(WindowInsets.Type.displayCutout())
        val rawCutout = metrics.windowInsets.displayCutout
        val topRect = rawCutout?.boundingRects?.firstOrNull { it.top < 200 }

        return if (topRect != null) {
            val cutoutCenterX = (topRect.left + topRect.right) / 2
            val displayCenterX = displayWidth / 2
            val baseX = cutoutCenterX - displayCenterX
            val pillHeightPx = dpToPx(collapsedHeightDp)
            val cutoutHeightPx = (topRect.bottom - topRect.top).coerceAtLeast(0)
            val centeredTopY = (topRect.top - ((pillHeightPx - cutoutHeightPx) / 2)).coerceAtLeast(0)
            baseX to centeredTopY
        } else {
            val fallbackY = if (cutout.top > 0) (cutout.top / 4) else dpToPx(8f)
            0 to fallbackY
        }
    }

    private fun attachOverlayWindow() {
        if (overlayAdded || !Settings.canDrawOverlays(this)) return
        val wm = getSystemService(WindowManager::class.java) ?: return
        windowManager = wm

        val cfg = IslandStateHub.config.value
        val (baseX, baseY) = computeCutoutAnchorPx(wm, cfg.collapsedHeight)
        cutoutBaseXPx = baseX
        cutoutBaseYPx = baseY

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            buildWindowFlags(focusable = false, watchOutside = false),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = cutoutBaseXPx + dpToPx(cfg.offsetX)
            y = (cutoutBaseYPx + dpToPx(cfg.offsetY)).coerceAtLeast(0)
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            visibility = View.GONE
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@IslandOverlayService)
            setViewTreeViewModelStoreOwner(this@IslandOverlayService)
            setViewTreeSavedStateRegistryOwner(this@IslandOverlayService)
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE && IslandStateHub.runtime.value.isExpanded) {
                    IslandStateHub.expandOrCollapse(false)
                    true
                } else {
                    false
                }
            }
            setContent {
                val config by IslandStateHub.config.collectAsStateWithLifecycle()
                val runtime by IslandStateHub.runtime.collectAsStateWithLifecycle()
                NothingIslandTheme {
                    IslandOverlayHost(
                        config = config,
                        runtime = runtime,
                        onReplyFocusChanged = { focused -> setWindowFocusable(focused) }
                    )
                }
            }
        }
        overlayView = view

        runCatching {
            wm.addView(view, params)
            overlayAdded = true
        }
    }

    private data class OverlayLayoutSnapshot(
        val offsetX: Float,
        val offsetY: Float,
        val collapsedHeight: Float,
        val shouldShow: Boolean,
        val expanded: Boolean
    )

    private fun observeLayoutChanges() {
        serviceScope.launch {
            combine(IslandStateHub.config, IslandStateHub.runtime) { cfg, rt ->
                OverlayLayoutSnapshot(
                    offsetX = cfg.offsetX,
                    offsetY = cfg.offsetY,
                    collapsedHeight = cfg.collapsedHeight,
                    shouldShow = !rt.isHiddenByFullscreen && rt.hasVisibleContent,
                    expanded = rt.isExpanded
                )
            }
                .distinctUntilChanged()
                .collect { snap ->
                    val view = overlayView ?: return@collect
                    val params = layoutParams ?: return@collect
                    val wm = windowManager ?: return@collect
                    if (!overlayAdded) return@collect

                    val (baseX, baseY) = computeCutoutAnchorPx(wm, snap.collapsedHeight)
                    cutoutBaseXPx = baseX
                    cutoutBaseYPx = baseY

                    val targetVisibility = if (snap.shouldShow) View.VISIBLE else View.GONE
                    if (view.visibility != targetVisibility) {
                        view.visibility = targetVisibility
                    }

                    val newX = cutoutBaseXPx + dpToPx(snap.offsetX)
                    val newY = (cutoutBaseYPx + dpToPx(snap.offsetY)).coerceAtLeast(0)
                    val focusable = snap.expanded && currentWindowFocusable
                    if (!snap.expanded) currentWindowFocusable = false
                    val newFlags = buildWindowFlags(focusable = focusable, watchOutside = snap.expanded)

                    if (params.x != newX || params.y != newY || params.flags != newFlags) {
                        params.x = newX
                        params.y = newY
                        params.flags = newFlags
                        runCatching { wm.updateViewLayout(view, params) }
                    }
                }
        }
    }

    private fun setWindowFocusable(focusable: Boolean) {
        currentWindowFocusable = focusable
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return
        if (!overlayAdded) return
        val expanded = IslandStateHub.runtime.value.isExpanded
        params.flags = buildWindowFlags(focusable = focusable, watchOutside = expanded)
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun buildWindowFlags(focusable: Boolean, watchOutside: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!focusable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        if (watchOutside) flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        return flags
    }

    private fun dpToPx(dp: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        dp,
        resources.displayMetrics
    ).toInt()

    private fun createNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = getString(R.string.overlay_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildForegroundNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        serviceScope.cancel()
        systemMonitor?.stop()
        systemMonitor = null
        if (overlayAdded && overlayView != null) {
            runCatching { windowManager?.removeView(overlayView) }
            overlayAdded = false
        }
        overlayView = null
        store.clear()
        IslandStateHub.updateRuntime { it.copy(overlayRunning = false) }
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "nothing_island_overlay"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.action.STOP_OVERLAY"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, IslandOverlayService::class.java)
            runCatching { context.startForegroundService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, IslandOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}
