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
import kotlinx.coroutines.launch

/**
 * Persistent foreground Service drawing the floating Dynamic Island capsule and Edge Light
 * directly over the punch-hole camera cutout across all apps using WindowManager.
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

        // Hydrate persisted config immediately when service starts standalone (e.g., on boot)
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

    private fun attachOverlayWindow() {
        if (overlayAdded || !Settings.canDrawOverlays(this)) return
        val wm = getSystemService(WindowManager::class.java) ?: return
        windowManager = wm

        val cfg = IslandStateHub.config.value
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dpToPx(cfg.offsetX)
            y = dpToPx(cfg.offsetY)
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@IslandOverlayService)
            setViewTreeViewModelStoreOwner(this@IslandOverlayService)
            setViewTreeSavedStateRegistryOwner(this@IslandOverlayService)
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

    private fun observeLayoutChanges() {
        serviceScope.launch {
            combine(IslandStateHub.config, IslandStateHub.runtime) { cfg, rt ->
                Triple(cfg.offsetX, cfg.offsetY, rt.isExpanded to rt.isHiddenByFullscreen)
            }.collect { (ox, oy, flags) ->
                val view = overlayView ?: return@collect
                val params = layoutParams ?: return@collect
                val wm = windowManager ?: return@collect
                if (!overlayAdded) return@collect

                val (expanded, hidden) = flags
                val newX = dpToPx(ox)
                val newY = dpToPx(oy)
                val nextFlags = buildWindowFlags(focusable = false)
                val changed = params.x != newX || params.y != newY || (!expanded && params.flags != nextFlags)

                view.visibility = if (hidden) android.view.View.GONE else android.view.View.VISIBLE

                if (changed) {
                    params.x = newX
                    params.y = newY
                    if (!expanded) params.flags = nextFlags
                    runCatching { wm.updateViewLayout(view, params) }
                }
            }
        }
    }

    private fun setWindowFocusable(focusable: Boolean) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return
        if (!overlayAdded) return
        params.flags = buildWindowFlags(focusable)
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun buildWindowFlags(focusable: Boolean): Int {
        val base = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        return if (focusable) base else (base or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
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
