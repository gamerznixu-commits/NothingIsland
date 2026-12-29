package com.example.data

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap

enum class IslandTheme(val title: String, val subtitle: String) {
    PURE_BLACK("Pure Black", "Seamless OLED blend"),
    DOT_MATRIX("Dot-Matrix", "Signature Nothing grid"),
    LIQUID_GLASS("Liquid Glass", "Translucent frosted lens")
}

enum class EdgeLightMode(val title: String, val shortLabel: String) {
    SOLID("Solid Color", "SOLID"),
    GRADIENT("Two-Color Gradient", "GRADIENT"),
    RAINBOW("Rainbow / Aurora", "AURORA"),
    AUTO_APP_COLOR("Auto-Match App", "AUTO APP"),
    PER_APP_OVERRIDE("Per-App Override", "PER-APP")
}

enum class GestureAction(val label: String) {
    EXPAND("Expand Pill"),
    SCREENSHOT("Take Screenshot"),
    PLAY_PAUSE("Play / Pause Media"),
    OPEN_APP("Open Active App"),
    SKIP_NEXT("Next Track"),
    SKIP_PREV("Previous Track"),
    DISMISS("Dismiss Alert"),
    NONE("No Action")
}

enum class IslandEventType {
    IDLE,
    NOTIFICATION,
    MEDIA,
    CALL,
    TIMER,
    STOPWATCH,
    CHARGING,
    BATTERY_LOW,
    BLUETOOTH,
    RINGER_MODE,
    LIVE_ACTIVITY
}

enum class RingerModeState(val label: String) {
    NORMAL("Ring"),
    VIBRATE("Vibrate"),
    SILENT("Silent")
}

data class ColorPreset(
    val name: String,
    val colorArgb: Long
)

val EdgeColorPresets = listOf(
    ColorPreset("Nothing Red", 0xFFD71921),
    ColorPreset("Pure White", 0xFFFFFFFF),
    ColorPreset("Electric Blue", 0xFF2B7CFF),
    ColorPreset("Neon Green", 0xFF39FF14),
    ColorPreset("Cyber Purple", 0xFFA855F7),
    ColorPreset("Gold", 0xFFFFD166),
    ColorPreset("Cyan", 0xFF00E5FF),
    ColorPreset("Amber", 0xFFFFB300)
)

data class AppRule(
    val packageName: String,
    val enabled: Boolean = true,
    val customColorArgb: Long? = null
)

/**
 * Persisted settings stored in Jetpack DataStore Preferences.
 * Default calibration values are tuned for the Nothing Phone (3a) centered punch-hole cutout.
 */
data class IslandConfig(
    val overlayEnabled: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    // Fine-tune calibration relative to auto-detected DisplayCutout center (dp)
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val collapsedWidth: Float = 104f,
    val collapsedHeight: Float = 32f,
    val cornerRadius: Float = 24f,
    val expandedWidth: Float = 360f,
    val expandedHeight: Float = 168f,
    // Edge Light Color Studio
    val edgeLightEnabled: Boolean = true,
    val edgeLightMode: EdgeLightMode = EdgeLightMode.SOLID,
    val solidColorArgb: Long = 0xFFD71921,
    val gradientStartArgb: Long = 0xFFD71921,
    val gradientEndArgb: Long = 0xFF00E5FF,
    val edgeStrokeWidthDp: Float = 3.0f,
    val edgeGlowBlurDp: Float = 10.0f,
    val edgeSpeed: Float = 1.0f,       // 0.4x .. 2.5x
    val edgeDurationMs: Int = 2600,    // 1000 .. 6000 ms
    val edgeRepeatCount: Int = 2,      // 1 .. 6
    // Theme & Behavior
    val theme: IslandTheme = IslandTheme.PURE_BLACK,
    val singleTapAction: GestureAction = GestureAction.EXPAND,
    val doubleTapAction: GestureAction = GestureAction.NONE,
    val longPressAction: GestureAction = GestureAction.NONE,
    val swipeLeftAction: GestureAction = GestureAction.DISMISS,
    val swipeRightAction: GestureAction = GestureAction.DISMISS,
    // Smart Rules
    val autoHideLandscapeFullscreen: Boolean = true,
    val privacyDotsEnabled: Boolean = true,
    val networkSpeedEnabled: Boolean = false,
    val splitActivitiesEnabled: Boolean = true,
    val liveActivityPinningEnabled: Boolean = true,
    val batteryAlertsEnabled: Boolean = true,
    val bluetoothAlertsEnabled: Boolean = true,
    val ringerAlertsEnabled: Boolean = true,
    // Kept for schema compatibility
    val quickLaunchPackages: List<String> = emptyList(),
    // Per-app rules (inclusion + custom edge light color)
    val appRules: Map<String, AppRule> = emptyMap(),
    // App filter mode: true = blacklist mode (all enabled unless disabled), false = whitelist mode
    val allowAllByDefault: Boolean = true
) {
    fun isAppAllowed(packageName: String): Boolean {
        val rule = appRules[packageName]
        return rule?.enabled ?: allowAllByDefault
    }

    fun getAppCustomColor(packageName: String): Long? = appRules[packageName]?.customColorArgb
}

data class PermissionStatus(
    val overlayGranted: Boolean = false,
    val notificationListenerGranted: Boolean = false,
    val accessibilityGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val bluetoothConnectGranted: Boolean = false
)

data class ActiveNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val appIcon: Bitmap? = null,
    val dominantColorArgb: Long = 0xFFD71921,
    val contentIntent: PendingIntent? = null,
    val replyIntent: PendingIntent? = null,
    val remoteInputs: List<RemoteInput> = emptyList(),
    val isLiveActivity: Boolean = false,
    val liveBadge: String? = null
)

data class ActiveMediaInfo(
    val packageName: String = "",
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val dominantColorArgb: Long = 0xFFD71921,
    val updatedAtMs: Long = 0L
) {
    val isActive: Boolean get() = title.isNotBlank()
}

data class CallInfo(
    val key: String = "",
    val packageName: String = "",
    val callerName: String = "",
    val statusText: String = "",
    val isIncoming: Boolean = false,
    val startedAtMs: Long = 0L,
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = false,
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null,
    val contentIntent: PendingIntent? = null
)

data class BatteryInfo(
    val percentage: Int = 100,
    val isCharging: Boolean = false,
    val isFastCharging: Boolean = false,
    val isLow: Boolean = false,
    val temperatureC: Float = 28.0f,
    val plugTypeLabel: String = "USB"
)

data class BluetoothInfo(
    val deviceName: String = "",
    val connected: Boolean = false,
    val batteryPercent: Int = -1
)

data class TimerState(
    val isRunning: Boolean = false,
    val totalSeconds: Int = 300,
    val remainingSeconds: Int = 300,
    val isFinished: Boolean = false
)

data class StopwatchState(
    val isRunning: Boolean = false,
    val elapsedMs: Long = 0L
)

data class LiveActivityInfo(
    val key: String,
    val packageName: String,
    val category: String, // "SPORTS", "DELIVERY", "MAPS"
    val title: String,
    val detail: String,
    val accentColorArgb: Long,
    val contentIntent: PendingIntent? = null,
    val appIcon: Bitmap? = null
)

data class NetworkTelemetry(
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val hotspotActive: Boolean = false
)

data class EdgeLightTrigger(
    val id: Long = 0L,
    val appColorArgb: Long? = null,
    val packageName: String? = null
)

data class IslandRuntimeState(
    val activeEvent: IslandEventType = IslandEventType.IDLE,
    val isExpanded: Boolean = false,
    val isHiddenByFullscreen: Boolean = false,
    val activeNotification: ActiveNotification? = null,
    val activeMedia: ActiveMediaInfo? = null,
    val activeCall: CallInfo? = null,
    val battery: BatteryInfo = BatteryInfo(),
    val bluetooth: BluetoothInfo? = null,
    val ringerMode: RingerModeState = RingerModeState.NORMAL,
    val timer: TimerState = TimerState(),
    val stopwatch: StopwatchState = StopwatchState(),
    val liveActivity: LiveActivityInfo? = null,
    val network: NetworkTelemetry = NetworkTelemetry(),
    val cameraInUse: Boolean = false,
    val micInUse: Boolean = false,
    val edgeLightTrigger: EdgeLightTrigger = EdgeLightTrigger(),
    val edgeLightVisible: Boolean = false,
    val overlayRunning: Boolean = false,
    val permissions: PermissionStatus = PermissionStatus(),
    val previewModeActive: Boolean = false
) {
    val hasVisibleContent: Boolean
        get() = previewModeActive ||
            isExpanded ||
            edgeLightVisible ||
            activeEvent != IslandEventType.IDLE
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Bitmap? = null,
    val dominantColorArgb: Long = 0xFFD71921
)
