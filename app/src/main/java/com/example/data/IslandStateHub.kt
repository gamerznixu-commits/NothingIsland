package com.example.data

import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Shared in-process event-driven state hub connecting OverlayService, NotificationListenerService,
 * AccessibilityService, MediaControllerManager, SystemEventMonitor, and MainActivity UI.
 *
 * The pill automatically hides (IslandEventType.IDLE + isExpanded = false) when there are
 * no active notifications, playing media, calls, timers, or calibration preview active.
 */
object IslandStateHub {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _config = MutableStateFlow(IslandConfig())
    val config: StateFlow<IslandConfig> = _config.asStateFlow()

    private val _runtime = MutableStateFlow(IslandRuntimeState())
    val runtime: StateFlow<IslandRuntimeState> = _runtime.asStateFlow()

    private var transientResetJob: Job? = null
    private var mediaPauseHideJob: Job? = null
    private var glowHideJob: Job? = null

    // Action hooks registered by active services
    var mediaSkipNext: (() -> Unit)? = null
    var mediaSkipPrevious: (() -> Unit)? = null
    var mediaTogglePlayPause: (() -> Unit)? = null
    var mediaSeekTo: ((Long) -> Unit)? = null
    var performScreenshot: (() -> Unit)? = null
    var toggleCallMute: (() -> Unit)? = null
    var toggleCallSpeaker: (() -> Unit)? = null

    fun setConfig(newConfig: IslandConfig) {
        _config.value = newConfig
    }

    fun updateRuntime(transform: (IslandRuntimeState) -> IslandRuntimeState) {
        _runtime.update(transform)
    }

    fun setPreviewMode(active: Boolean) {
        _runtime.update { st ->
            st.copy(previewModeActive = active)
        }
    }

    fun triggerEdgeLight(appColorArgb: Long? = null, packageName: String? = null) {
        val cfg = _config.value
        val now = System.currentTimeMillis()
        val singleLapMs = (cfg.edgeDurationMs / cfg.edgeSpeed.coerceIn(0.4f, 2.5f))
            .toLong()
            .coerceIn(600L, 6000L)
        val totalMs = singleLapMs * cfg.edgeRepeatCount.coerceIn(1, 6) + 500L

        _runtime.update {
            it.copy(
                edgeLightTrigger = EdgeLightTrigger(
                    id = now,
                    appColorArgb = appColorArgb,
                    packageName = packageName
                ),
                edgeLightVisible = true
            )
        }
        glowHideJob?.cancel()
        glowHideJob = scope.launch {
            delay(totalMs)
            _runtime.update { it.copy(edgeLightVisible = false) }
        }
    }

    fun onNotificationPosted(notification: ActiveNotification) {
        val cfg = _config.value
        if (!cfg.isAppAllowed(notification.packageName)) return

        _runtime.update { state ->
            val shouldExpand = state.isExpanded && state.activeEvent == IslandEventType.NOTIFICATION
            state.copy(
                activeNotification = notification,
                activeEvent = if (state.activeCall != null) IslandEventType.CALL else IslandEventType.NOTIFICATION,
                isExpanded = shouldExpand
            )
        }

        if (cfg.edgeLightEnabled) {
            val resolvedColor = resolveAppEdgeColor(notification.packageName, notification.dominantColorArgb)
            triggerEdgeLight(appColorArgb = resolvedColor, packageName = notification.packageName)
        }

        scheduleTransientRevert(durationMs = 5500L)
    }

    fun onNotificationRemoved(key: String) {
        _runtime.update { state ->
            val clearedNotif = if (state.activeNotification?.key == key) null else state.activeNotification
            val clearedCall = if (state.activeCall?.key == key) null else state.activeCall
            val clearedLive = if (state.liveActivity?.key == key) null else state.liveActivity
            val nextEvent = computeRestingEvent(
                state.copy(
                    activeNotification = clearedNotif,
                    activeCall = clearedCall,
                    liveActivity = clearedLive
                )
            )
            val clearedAffected = state.activeNotification?.key == key || state.activeCall?.key == key
            state.copy(
                activeNotification = clearedNotif,
                activeCall = clearedCall,
                liveActivity = clearedLive,
                activeEvent = if (clearedAffected) nextEvent else state.activeEvent,
                isExpanded = if (nextEvent == IslandEventType.IDLE && clearedAffected) false else state.isExpanded
            )
        }
    }

    fun onMediaPaused() {
        mediaPauseHideJob?.cancel()
        mediaPauseHideJob = scope.launch {
            delay(4000L)
            _runtime.update { st ->
                if (st.activeMedia?.isPlaying != true && !st.isExpanded && st.activeEvent == IslandEventType.MEDIA) {
                    st.copy(activeEvent = computeRestingEvent(st, ignorePausedMedia = true))
                } else st
            }
        }
    }

    fun cancelMediaPauseHide() {
        mediaPauseHideJob?.cancel()
    }

    fun showTransientEvent(event: IslandEventType, durationMs: Long = 3400L) {
        _runtime.update { it.copy(activeEvent = event) }
        scheduleTransientRevert(durationMs)
    }

    fun expandOrCollapse(expand: Boolean) {
        _runtime.update { state ->
            if (!expand) {
                // Collapsing paused media returns pill to auto-hidden idle state if nothing else is playing
                val resting = if (state.activeEvent == IslandEventType.MEDIA && state.activeMedia?.isPlaying != true) {
                    computeRestingEvent(state, ignorePausedMedia = true)
                } else {
                    state.activeEvent
                }
                state.copy(isExpanded = false, activeEvent = resting)
            } else {
                val target = if (state.activeEvent == IslandEventType.IDLE) {
                    computeExpandedFallbackEvent(state)
                } else {
                    state.activeEvent
                }
                if (target == IslandEventType.IDLE && !state.previewModeActive) {
                    state
                } else {
                    state.copy(isExpanded = true, activeEvent = target)
                }
            }
        }
    }

    fun toggleExpanded() {
        expandOrCollapse(!_runtime.value.isExpanded)
    }

    fun dismissCurrentEvent() {
        transientResetJob?.cancel()
        _runtime.update { state ->
            val clearedNotif = if (state.activeEvent == IslandEventType.NOTIFICATION) null else state.activeNotification
            val updated = state.copy(
                activeNotification = clearedNotif,
                isExpanded = false
            )
            val ignorePaused = state.activeEvent == IslandEventType.MEDIA && state.activeMedia?.isPlaying != true
            updated.copy(activeEvent = computeRestingEvent(updated, ignoreTransient = true, ignorePausedMedia = ignorePaused))
        }
    }

    fun sendQuickReply(context: Context, notification: ActiveNotification, replyText: String): Boolean {
        val replyIntent = notification.replyIntent ?: return false
        val inputs = notification.remoteInputs
        if (inputs.isEmpty()) return false
        return runCatching {
            val bundle = Bundle()
            for (input in inputs) {
                bundle.putCharSequence(input.resultKey, replyText)
            }
            val fillIntent = Intent()
            RemoteInput.addResultsToIntent(inputs.toTypedArray(), fillIntent, bundle)
            replyIntent.send(context, 0, fillIntent)
            dismissCurrentEvent()
            true
        }.getOrDefault(false)
    }

    fun openActiveApp(context: Context, packageName: String?) {
        if (packageName.isNullOrBlank()) return
        runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
            }
            expandOrCollapse(false)
        }
    }

    fun executeGesture(context: Context, action: GestureAction) {
        when (action) {
            GestureAction.EXPAND -> toggleExpanded()
            GestureAction.SCREENSHOT -> performScreenshot?.invoke()
            GestureAction.PLAY_PAUSE -> mediaTogglePlayPause?.invoke()
            GestureAction.SKIP_NEXT -> mediaSkipNext?.invoke()
            GestureAction.SKIP_PREV -> mediaSkipPrevious?.invoke()
            GestureAction.DISMISS -> dismissCurrentEvent()
            GestureAction.OPEN_APP -> {
                val state = _runtime.value
                val targetPkg = when (state.activeEvent) {
                    IslandEventType.NOTIFICATION -> state.activeNotification?.packageName
                    IslandEventType.MEDIA -> state.activeMedia?.packageName
                    IslandEventType.CALL -> state.activeCall?.packageName
                    IslandEventType.LIVE_ACTIVITY -> state.liveActivity?.packageName
                    else -> state.activeMedia?.packageName ?: state.activeNotification?.packageName
                }
                openActiveApp(context, targetPkg)
            }
            GestureAction.NONE -> Unit
        }
    }

    fun resolveAppEdgeColor(packageName: String?, dominantArgb: Long?): Long {
        val cfg = _config.value
        return when (cfg.edgeLightMode) {
            EdgeLightMode.PER_APP_OVERRIDE -> {
                packageName?.let { cfg.getAppCustomColor(it) } ?: dominantArgb ?: cfg.solidColorArgb
            }
            EdgeLightMode.AUTO_APP_COLOR -> dominantArgb ?: cfg.solidColorArgb
            EdgeLightMode.GRADIENT -> cfg.gradientStartArgb
            EdgeLightMode.SOLID, EdgeLightMode.RAINBOW -> cfg.solidColorArgb
        }
    }

    private fun scheduleTransientRevert(durationMs: Long) {
        transientResetJob?.cancel()
        transientResetJob = scope.launch {
            delay(durationMs)
            _runtime.update { state ->
                if (!state.isExpanded && (
                        state.activeEvent == IslandEventType.NOTIFICATION ||
                            state.activeEvent == IslandEventType.CHARGING ||
                            state.activeEvent == IslandEventType.BATTERY_LOW ||
                            state.activeEvent == IslandEventType.BLUETOOTH ||
                            state.activeEvent == IslandEventType.RINGER_MODE
                        )
                ) {
                    state.copy(
                        activeEvent = computeRestingEvent(
                            state,
                            ignoreTransient = true,
                            ignorePausedMedia = true
                        )
                    )
                } else state
            }
        }
    }

    private fun computeExpandedFallbackEvent(state: IslandRuntimeState): IslandEventType {
        return when {
            state.activeCall != null -> IslandEventType.CALL
            state.activeNotification != null -> IslandEventType.NOTIFICATION
            state.activeMedia?.isPlaying == true -> IslandEventType.MEDIA
            state.activeMedia?.isActive == true -> IslandEventType.MEDIA
            state.timer.isRunning || state.timer.isFinished -> IslandEventType.TIMER
            state.stopwatch.isRunning -> IslandEventType.STOPWATCH
            state.liveActivity != null -> IslandEventType.LIVE_ACTIVITY
            else -> IslandEventType.IDLE
        }
    }

    private fun computeRestingEvent(
        state: IslandRuntimeState,
        ignoreTransient: Boolean = false,
        ignorePausedMedia: Boolean = false
    ): IslandEventType {
        return when {
            state.activeCall != null -> IslandEventType.CALL
            !ignoreTransient && state.activeNotification != null -> IslandEventType.NOTIFICATION
            state.activeMedia?.isPlaying == true -> IslandEventType.MEDIA
            state.timer.isRunning -> IslandEventType.TIMER
            state.stopwatch.isRunning -> IslandEventType.STOPWATCH
            state.liveActivity != null && _config.value.liveActivityPinningEnabled -> IslandEventType.LIVE_ACTIVITY
            !ignorePausedMedia && state.activeMedia?.isActive == true -> IslandEventType.MEDIA
            else -> IslandEventType.IDLE
        }
    }
}
