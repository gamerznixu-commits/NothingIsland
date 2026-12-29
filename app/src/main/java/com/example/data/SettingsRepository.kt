package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.islandDataStore: DataStore<Preferences> by preferencesDataStore(name = "nothing_island_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val AUTO_START_BOOT = booleanPreferencesKey("auto_start_boot")
        val OFFSET_X = floatPreferencesKey("offset_x")
        val OFFSET_Y = floatPreferencesKey("offset_y")
        val COLLAPSED_W = floatPreferencesKey("collapsed_w")
        val COLLAPSED_H = floatPreferencesKey("collapsed_h")
        val CORNER_RADIUS = floatPreferencesKey("corner_radius")
        val EXPANDED_W = floatPreferencesKey("expanded_w")
        val EXPANDED_H = floatPreferencesKey("expanded_h")

        val EDGE_ENABLED = booleanPreferencesKey("edge_enabled")
        val EDGE_MODE = stringPreferencesKey("edge_mode")
        val SOLID_COLOR = longPreferencesKey("solid_color")
        val GRADIENT_START = longPreferencesKey("gradient_start")
        val GRADIENT_END = longPreferencesKey("gradient_end")
        val EDGE_STROKE = floatPreferencesKey("edge_stroke")
        val EDGE_BLUR = floatPreferencesKey("edge_blur")
        val EDGE_SPEED = floatPreferencesKey("edge_speed")
        val EDGE_DURATION = intPreferencesKey("edge_duration")
        val EDGE_REPEATS = intPreferencesKey("edge_repeats")

        val THEME = stringPreferencesKey("theme")
        val SINGLE_TAP = stringPreferencesKey("single_tap")
        val DOUBLE_TAP = stringPreferencesKey("double_tap")
        val LONG_PRESS = stringPreferencesKey("long_press")
        val SWIPE_LEFT = stringPreferencesKey("swipe_left")
        val SWIPE_RIGHT = stringPreferencesKey("swipe_right")

        val AUTO_HIDE_LANDSCAPE = booleanPreferencesKey("auto_hide_landscape")
        val PRIVACY_DOTS = booleanPreferencesKey("privacy_dots")
        val NETWORK_SPEED = booleanPreferencesKey("network_speed")
        val SPLIT_ACTIVITIES = booleanPreferencesKey("split_activities")
        val LIVE_ACTIVITY_PIN = booleanPreferencesKey("live_activity_pin")
        val BATTERY_ALERTS = booleanPreferencesKey("battery_alerts")
        val BLUETOOTH_ALERTS = booleanPreferencesKey("bluetooth_alerts")
        val RINGER_ALERTS = booleanPreferencesKey("ringer_alerts")
        val ALLOW_ALL_DEFAULT = booleanPreferencesKey("allow_all_default")

        val QUICK_LAUNCH_PKGS = stringPreferencesKey("quick_launch_pkgs")
        val APP_RULES_SERIALIZED = stringSetPreferencesKey("app_rules_serialized")
    }

    val configFlow: Flow<IslandConfig> = context.islandDataStore.data.map { p ->
        val quickPkgs = p[Keys.QUICK_LAUNCH_PKGS]
            ?.split("|")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val appRulesMap = p[Keys.APP_RULES_SERIALIZED]
            ?.mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size >= 2) {
                    val pkg = parts[0]
                    val enabled = parts[1] == "1"
                    val color = parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.toLongOrNull()
                    pkg to AppRule(packageName = pkg, enabled = enabled, customColorArgb = color)
                } else null
            }
            ?.toMap()
            ?: emptyMap()

        IslandConfig(
            overlayEnabled = p[Keys.OVERLAY_ENABLED] ?: true,
            autoStartOnBoot = p[Keys.AUTO_START_BOOT] ?: true,
            offsetX = p[Keys.OFFSET_X] ?: 0f,
            offsetY = p[Keys.OFFSET_Y] ?: 10f,
            collapsedWidth = p[Keys.COLLAPSED_W] ?: 96f,
            collapsedHeight = p[Keys.COLLAPSED_H] ?: 32f,
            cornerRadius = p[Keys.CORNER_RADIUS] ?: 24f,
            expandedWidth = p[Keys.EXPANDED_W] ?: 360f,
            expandedHeight = p[Keys.EXPANDED_H] ?: 176f,
            edgeLightEnabled = p[Keys.EDGE_ENABLED] ?: true,
            edgeLightMode = parseEnum(p[Keys.EDGE_MODE], EdgeLightMode.SOLID),
            solidColorArgb = p[Keys.SOLID_COLOR] ?: 0xFFD71921,
            gradientStartArgb = p[Keys.GRADIENT_START] ?: 0xFFD71921,
            gradientEndArgb = p[Keys.GRADIENT_END] ?: 0xFF00E5FF,
            edgeStrokeWidthDp = p[Keys.EDGE_STROKE] ?: 3.0f,
            edgeGlowBlurDp = p[Keys.EDGE_BLUR] ?: 10.0f,
            edgeSpeed = p[Keys.EDGE_SPEED] ?: 1.0f,
            edgeDurationMs = p[Keys.EDGE_DURATION] ?: 2600,
            edgeRepeatCount = p[Keys.EDGE_REPEATS] ?: 2,
            theme = parseEnum(p[Keys.THEME], IslandTheme.PURE_BLACK),
            singleTapAction = parseEnum(p[Keys.SINGLE_TAP], GestureAction.EXPAND),
            doubleTapAction = parseEnum(p[Keys.DOUBLE_TAP], GestureAction.FLASHLIGHT),
            longPressAction = parseEnum(p[Keys.LONG_PRESS], GestureAction.PLAY_PAUSE),
            swipeLeftAction = parseEnum(p[Keys.SWIPE_LEFT], GestureAction.SKIP_NEXT),
            swipeRightAction = parseEnum(p[Keys.SWIPE_RIGHT], GestureAction.DISMISS),
            autoHideLandscapeFullscreen = p[Keys.AUTO_HIDE_LANDSCAPE] ?: true,
            privacyDotsEnabled = p[Keys.PRIVACY_DOTS] ?: true,
            networkSpeedEnabled = p[Keys.NETWORK_SPEED] ?: false,
            splitActivitiesEnabled = p[Keys.SPLIT_ACTIVITIES] ?: true,
            liveActivityPinningEnabled = p[Keys.LIVE_ACTIVITY_PIN] ?: true,
            batteryAlertsEnabled = p[Keys.BATTERY_ALERTS] ?: true,
            bluetoothAlertsEnabled = p[Keys.BLUETOOTH_ALERTS] ?: true,
            ringerAlertsEnabled = p[Keys.RINGER_ALERTS] ?: true,
            allowAllByDefault = p[Keys.ALLOW_ALL_DEFAULT] ?: true,
            quickLaunchPackages = quickPkgs,
            appRules = appRulesMap
        )
    }

    suspend fun update(transform: (IslandConfig) -> IslandConfig) {
        context.islandDataStore.edit { p ->
            val current = mapPrefsToConfig(p)
            val updated = transform(current)
            p[Keys.OVERLAY_ENABLED] = updated.overlayEnabled
            p[Keys.AUTO_START_BOOT] = updated.autoStartOnBoot
            p[Keys.OFFSET_X] = updated.offsetX
            p[Keys.OFFSET_Y] = updated.offsetY
            p[Keys.COLLAPSED_W] = updated.collapsedWidth
            p[Keys.COLLAPSED_H] = updated.collapsedHeight
            p[Keys.CORNER_RADIUS] = updated.cornerRadius
            p[Keys.EXPANDED_W] = updated.expandedWidth
            p[Keys.EXPANDED_H] = updated.expandedHeight
            p[Keys.EDGE_ENABLED] = updated.edgeLightEnabled
            p[Keys.EDGE_MODE] = updated.edgeLightMode.name
            p[Keys.SOLID_COLOR] = updated.solidColorArgb
            p[Keys.GRADIENT_START] = updated.gradientStartArgb
            p[Keys.GRADIENT_END] = updated.gradientEndArgb
            p[Keys.EDGE_STROKE] = updated.edgeStrokeWidthDp
            p[Keys.EDGE_BLUR] = updated.edgeGlowBlurDp
            p[Keys.EDGE_SPEED] = updated.edgeSpeed
            p[Keys.EDGE_DURATION] = updated.edgeDurationMs
            p[Keys.EDGE_REPEATS] = updated.edgeRepeatCount
            p[Keys.THEME] = updated.theme.name
            p[Keys.SINGLE_TAP] = updated.singleTapAction.name
            p[Keys.DOUBLE_TAP] = updated.doubleTapAction.name
            p[Keys.LONG_PRESS] = updated.longPressAction.name
            p[Keys.SWIPE_LEFT] = updated.swipeLeftAction.name
            p[Keys.SWIPE_RIGHT] = updated.swipeRightAction.name
            p[Keys.AUTO_HIDE_LANDSCAPE] = updated.autoHideLandscapeFullscreen
            p[Keys.PRIVACY_DOTS] = updated.privacyDotsEnabled
            p[Keys.NETWORK_SPEED] = updated.networkSpeedEnabled
            p[Keys.SPLIT_ACTIVITIES] = updated.splitActivitiesEnabled
            p[Keys.LIVE_ACTIVITY_PIN] = updated.liveActivityPinningEnabled
            p[Keys.BATTERY_ALERTS] = updated.batteryAlertsEnabled
            p[Keys.BLUETOOTH_ALERTS] = updated.bluetoothAlertsEnabled
            p[Keys.RINGER_ALERTS] = updated.ringerAlertsEnabled
            p[Keys.ALLOW_ALL_DEFAULT] = updated.allowAllByDefault
            p[Keys.QUICK_LAUNCH_PKGS] = updated.quickLaunchPackages.take(4).joinToString("|")
            p[Keys.APP_RULES_SERIALIZED] = updated.appRules.values.map { rule ->
                "${rule.packageName}|${if (rule.enabled) "1" else "0"}|${rule.customColorArgb ?: ""}"
            }.toSet()
        }
    }

    private fun mapPrefsToConfig(p: Preferences): IslandConfig {
        val quickPkgs = p[Keys.QUICK_LAUNCH_PKGS]
            ?.split("|")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        val appRulesMap = p[Keys.APP_RULES_SERIALIZED]
            ?.mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size >= 2) {
                    val pkg = parts[0]
                    val enabled = parts[1] == "1"
                    val color = parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.toLongOrNull()
                    pkg to AppRule(packageName = pkg, enabled = enabled, customColorArgb = color)
                } else null
            }
            ?.toMap()
            ?: emptyMap()
        return IslandConfig(
            overlayEnabled = p[Keys.OVERLAY_ENABLED] ?: true,
            autoStartOnBoot = p[Keys.AUTO_START_BOOT] ?: true,
            offsetX = p[Keys.OFFSET_X] ?: 0f,
            offsetY = p[Keys.OFFSET_Y] ?: 10f,
            collapsedWidth = p[Keys.COLLAPSED_W] ?: 96f,
            collapsedHeight = p[Keys.COLLAPSED_H] ?: 32f,
            cornerRadius = p[Keys.CORNER_RADIUS] ?: 24f,
            expandedWidth = p[Keys.EXPANDED_W] ?: 360f,
            expandedHeight = p[Keys.EXPANDED_H] ?: 176f,
            edgeLightEnabled = p[Keys.EDGE_ENABLED] ?: true,
            edgeLightMode = parseEnum(p[Keys.EDGE_MODE], EdgeLightMode.SOLID),
            solidColorArgb = p[Keys.SOLID_COLOR] ?: 0xFFD71921,
            gradientStartArgb = p[Keys.GRADIENT_START] ?: 0xFFD71921,
            gradientEndArgb = p[Keys.GRADIENT_END] ?: 0xFF00E5FF,
            edgeStrokeWidthDp = p[Keys.EDGE_STROKE] ?: 3.0f,
            edgeGlowBlurDp = p[Keys.EDGE_BLUR] ?: 10.0f,
            edgeSpeed = p[Keys.EDGE_SPEED] ?: 1.0f,
            edgeDurationMs = p[Keys.EDGE_DURATION] ?: 2600,
            edgeRepeatCount = p[Keys.EDGE_REPEATS] ?: 2,
            theme = parseEnum(p[Keys.THEME], IslandTheme.PURE_BLACK),
            singleTapAction = parseEnum(p[Keys.SINGLE_TAP], GestureAction.EXPAND),
            doubleTapAction = parseEnum(p[Keys.DOUBLE_TAP], GestureAction.FLASHLIGHT),
            longPressAction = parseEnum(p[Keys.LONG_PRESS], GestureAction.PLAY_PAUSE),
            swipeLeftAction = parseEnum(p[Keys.SWIPE_LEFT], GestureAction.SKIP_NEXT),
            swipeRightAction = parseEnum(p[Keys.SWIPE_RIGHT], GestureAction.DISMISS),
            autoHideLandscapeFullscreen = p[Keys.AUTO_HIDE_LANDSCAPE] ?: true,
            privacyDotsEnabled = p[Keys.PRIVACY_DOTS] ?: true,
            networkSpeedEnabled = p[Keys.NETWORK_SPEED] ?: false,
            splitActivitiesEnabled = p[Keys.SPLIT_ACTIVITIES] ?: true,
            liveActivityPinningEnabled = p[Keys.LIVE_ACTIVITY_PIN] ?: true,
            batteryAlertsEnabled = p[Keys.BATTERY_ALERTS] ?: true,
            bluetoothAlertsEnabled = p[Keys.BLUETOOTH_ALERTS] ?: true,
            ringerAlertsEnabled = p[Keys.RINGER_ALERTS] ?: true,
            allowAllByDefault = p[Keys.ALLOW_ALL_DEFAULT] ?: true,
            quickLaunchPackages = quickPkgs,
            appRules = appRulesMap
        )
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
