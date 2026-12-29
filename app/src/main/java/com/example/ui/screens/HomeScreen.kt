package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.IslandConfig
import com.example.data.IslandEventType
import com.example.data.IslandRuntimeState
import com.example.data.IslandStateHub
import com.example.service.TimerStopwatchController
import com.example.ui.components.NothingCard
import com.example.ui.components.NothingSectionHeader
import com.example.ui.components.StatusDot
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NothingRed
import com.example.ui.theme.SecondaryInk
import com.example.ui.theme.SignalWhite
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.SurfaceHigh
import com.example.ui.theme.WarmAmber
import com.example.util.PermissionChecker

@Composable
fun HomeScreen(
    config: IslandConfig,
    runtime: IslandRuntimeState,
    onToggleOverlay: (Boolean) -> Unit,
    onTestEdgeLight: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenStudio: () -> Unit,
    onPreviewEvent: (IslandEventType) -> Unit
) {
    val context = LocalContext.current
    val perms = runtime.permissions
    val allCoreGranted = perms.overlayGranted && perms.notificationListenerGranted

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Hero Header
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "NOTHINGISLAND",
                            style = MaterialTheme.typography.displayMedium,
                            color = SignalWhite
                        )
                        Text(
                            text = "PHONE (3A) • PUNCH-HOLE CAPSULE",
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryInk
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (runtime.overlayRunning) StatusGreen.copy(alpha = 0.14f) else NothingRed.copy(alpha = 0.14f))
                            .border(
                                1.dp,
                                if (runtime.overlayRunning) StatusGreen.copy(alpha = 0.45f) else NothingRed.copy(alpha = 0.45f),
                                RoundedCornerShape(100.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(granted = runtime.overlayRunning, size = 7.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (runtime.overlayRunning) "LIVE" else "OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (runtime.overlayRunning) StatusGreen else NothingRed
                            )
                        }
                    }
                }
            }
        }

        // Permission Setup Checklist at the top (green/red status)
        item {
            NothingSectionHeader(
                title = "Permission Setup",
                trailing = "${listOf(perms.overlayGranted, perms.notificationListenerGranted, perms.accessibilityGranted, perms.batteryOptimizationIgnored).count { it }}/4 READY"
            )
            Spacer(Modifier.height(6.dp))
            NothingCard(
                borderColor = if (allCoreGranted) HairlineBorder else NothingRed.copy(alpha = 0.5f)
            ) {
                PermissionRow(
                    icon = Icons.Rounded.Layers,
                    title = "Display over other apps",
                    subtitle = "Draws the floating pill over the camera",
                    granted = perms.overlayGranted,
                    requiredLabel = "REQUIRED",
                    onClick = { PermissionChecker.openOverlaySettings(context) },
                    testTag = "perm_overlay_row"
                )
                ChecklistDivider()
                PermissionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notification Access",
                    subtitle = "Reads alerts, media sessions & quick replies",
                    granted = perms.notificationListenerGranted,
                    requiredLabel = "REQUIRED",
                    onClick = { PermissionChecker.openNotificationListenerSettings(context) },
                    testTag = "perm_notif_row"
                )
                ChecklistDivider()
                PermissionRow(
                    icon = Icons.Rounded.TouchApp,
                    title = "Accessibility Service",
                    subtitle = "Optional screenshot & smooth gesture shortcuts",
                    granted = perms.accessibilityGranted,
                    requiredLabel = "OPTIONAL",
                    onClick = { PermissionChecker.openAccessibilitySettings(context) },
                    testTag = "perm_access_row"
                )
                ChecklistDivider()
                PermissionRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Ignore Battery Optimizations",
                    subtitle = "Keeps NothingIsland alive on Nothing OS",
                    granted = perms.batteryOptimizationIgnored,
                    requiredLabel = "RECOMMENDED",
                    onClick = { PermissionChecker.requestIgnoreBatteryOptimizations(context) },
                    testTag = "perm_battery_row"
                )
            }
        }

        // Master Overlay Control Card
        item {
            NothingCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Floating Island Service",
                            style = MaterialTheme.typography.titleLarge,
                            color = SignalWhite
                        )
                        Text(
                            text = if (config.overlayEnabled && perms.overlayGranted) {
                                "Anchored at X:${config.offsetX.toInt()} Y:${config.offsetY.toInt()} • ${config.theme.title}"
                            } else if (!perms.overlayGranted) {
                                "Grant overlay permission above to start"
                            } else {
                                "Service paused"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryInk
                        )
                    }
                    Switch(
                        checked = config.overlayEnabled,
                        onCheckedChange = onToggleOverlay,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SignalWhite,
                            checkedTrackColor = NothingRed,
                            uncheckedThumbColor = SecondaryInk,
                            uncheckedTrackColor = SurfaceHigh,
                            uncheckedBorderColor = HairlineBorder
                        ),
                        modifier = Modifier.testTag("master_overlay_switch")
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onTestEdgeLight,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NothingRed,
                            contentColor = SignalWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("home_test_edge_button")
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("TEST GLOW", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { IslandStateHub.toggleExpanded() },
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("home_toggle_expand_button")
                    ) {
                        Text(
                            text = if (runtime.isExpanded) "COLLAPSE" else "EXPAND PILL",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalWhite
                        )
                    }
                }
            }
        }

        // Live Utility Controls (Real Torch, Countdown Timer, Stopwatch)
        item {
            NothingSectionHeader(title = "Live Island Controls", trailing = "HARDWARE")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickUtilityTile(
                    icon = if (runtime.flashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    title = "Torch",
                    value = if (runtime.flashlightOn) "ON" else "OFF",
                    accent = if (runtime.flashlightOn) SignalWhite else SecondaryInk,
                    active = runtime.flashlightOn,
                    onClick = { IslandStateHub.toggleFlashlight?.invoke() },
                    modifier = Modifier.weight(1f).testTag("utility_torch_tile")
                )
                QuickUtilityTile(
                    icon = Icons.Rounded.Timer,
                    title = "5m Timer",
                    value = if (runtime.timer.isRunning) TimerStopwatchController.formatTimer(runtime.timer.remainingSeconds) else "START",
                    accent = WarmAmber,
                    active = runtime.timer.isRunning,
                    onClick = {
                        if (runtime.timer.isRunning) TimerStopwatchController.pauseTimer()
                        else TimerStopwatchController.startTimer(300)
                    },
                    modifier = Modifier.weight(1f).testTag("utility_timer_tile")
                )
                QuickUtilityTile(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Stopwatch",
                    value = if (runtime.stopwatch.elapsedMs > 0L) TimerStopwatchController.formatStopwatch(runtime.stopwatch.elapsedMs) else "START",
                    accent = Color(0xFF00E5FF),
                    active = runtime.stopwatch.isRunning,
                    onClick = { TimerStopwatchController.toggleStopwatch() },
                    modifier = Modifier.weight(1f).testTag("utility_stopwatch_tile")
                )
            }
        }

        // Quick State Peek Chips (switches what the live floating pill displays)
        item {
            NothingSectionHeader(title = "Inspect Pill Views", trailing = "LIVE")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val items = listOf(
                    IslandEventType.IDLE to "Idle",
                    IslandEventType.CHARGING to "Battery",
                    IslandEventType.RINGER_MODE to "Ringer",
                    IslandEventType.TIMER to "Timer",
                    IslandEventType.STOPWATCH to "Stopwatch",
                    IslandEventType.BLUETOOTH to "Bluetooth",
                    IslandEventType.QUICK_DOCK to "Quick Dock"
                )
                items(items) { (event, label) ->
                    val selected = runtime.activeEvent == event
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) NothingRed else SurfaceHigh)
                            .border(1.dp, if (selected) NothingRed else HairlineBorder, RoundedCornerShape(14.dp))
                            .clickable { onPreviewEvent(event) }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalWhite
                        )
                    }
                }
            }
        }

        // Quick Shortcuts into Studio & Calibration
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NothingCard(
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenCalibration)
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = SignalWhite)
                    Spacer(Modifier.height(8.dp))
                    Text("Calibrate Pill", style = MaterialTheme.typography.titleMedium, color = SignalWhite)
                    Text("X/Y & cutout fit", style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
                }
                NothingCard(
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenStudio)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NothingRed)
                    Spacer(Modifier.height(8.dp))
                    Text("Color Studio", style = MaterialTheme.typography.titleMedium, color = SignalWhite)
                    Text(config.edgeLightMode.title, style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
                }
            }
        }

        // Live Telemetry Footer
        item {
            NothingCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricItem("BATTERY", "${runtime.battery.percentage}%", if (runtime.battery.isCharging) StatusGreen else SignalWhite)
                    MetricItem("TEMP", String.format("%.1f°C", runtime.battery.temperatureC), SignalWhite)
                    MetricItem("RINGER", runtime.ringerMode.label.uppercase(), SecondaryInk)
                    MetricItem("PRIVACY", buildString {
                        if (runtime.cameraInUse) append("CAM ")
                        if (runtime.micInUse) append("MIC")
                        if (isEmpty()) append("CLEAR")
                    }, if (runtime.cameraInUse) StatusGreen else if (runtime.micInUse) Color(0xFFFF8A00) else SecondaryInk)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    requiredLabel: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (granted) StatusGreen.copy(alpha = 0.14f) else NothingRed.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = stringResource(if (granted) R.string.cd_permission_granted else R.string.cd_permission_missing),
                tint = if (granted) StatusGreen else NothingRed,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = SignalWhite)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (granted) "ACTIVE" else requiredLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) StatusGreen else NothingRed
                )
            }
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
        }
        Icon(
            imageVector = if (granted) Icons.Rounded.ChevronRight else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (granted) SecondaryInk else NothingRed,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ChecklistDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(1.dp)
            .background(HairlineBorder.copy(alpha = 0.7f))
    )
}

@Composable
private fun QuickUtilityTile(
    icon: ImageVector,
    title: String,
    value: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (active) accent.copy(alpha = 0.16f) else SurfaceHigh)
            .border(1.dp, if (active) accent.copy(alpha = 0.65f) else HairlineBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = SignalWhite)
        Text(value, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
    }
}

@Composable
private fun MetricItem(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SecondaryInk)
    }
}
