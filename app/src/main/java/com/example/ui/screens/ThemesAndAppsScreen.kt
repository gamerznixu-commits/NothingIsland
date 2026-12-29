package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EdgeColorPresets
import com.example.data.GestureAction
import com.example.data.InstalledAppInfo
import com.example.data.IslandConfig
import com.example.data.IslandTheme
import com.example.ui.components.ColorSwatchCircle
import com.example.ui.components.NothingCard
import com.example.ui.components.NothingSectionHeader
import com.example.ui.components.NothingToggleRow
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NothingRed
import com.example.ui.theme.SecondaryInk
import com.example.ui.theme.SignalWhite
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigh
import com.example.util.ColorExtractor

@Composable
fun ThemesAndAppsScreen(
    config: IslandConfig,
    installedApps: List<InstalledAppInfo>,
    appsLoading: Boolean,
    onUpdateConfig: ((IslandConfig) -> IslandConfig) -> Unit,
    onToggleAppEnabled: (String, Boolean) -> Unit,
    onSetAppColor: (String, Long?) -> Unit,
    onToggleQuickLaunch: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var colorPickerApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val filteredApps = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "THEMES & RULES",
                    style = MaterialTheme.typography.displayMedium,
                    color = SignalWhite
                )
                Text(
                    text = "STYLES • GESTURES • PER-APP COLORS",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryInk
                )
            }
        }

        // Nothing OS Theme Switcher
        item {
            NothingSectionHeader(title = "Pill Theme", trailing = "3 STYLES")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IslandTheme.entries.forEach { theme ->
                    val selected = config.theme == theme
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) NothingRed.copy(alpha = 0.16f) else SurfaceElevated)
                            .border(
                                1.5.dp,
                                if (selected) NothingRed else HairlineBorder,
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { onUpdateConfig { it.copy(theme = theme) } }
                            .padding(12.dp)
                            .testTag("theme_${theme.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(CircleShape)
                                .background(
                                    when (theme) {
                                        IslandTheme.PURE_BLACK -> Color.Black
                                        IslandTheme.DOT_MATRIX -> Color(0xFF0A0A0E)
                                        IslandTheme.LIQUID_GLASS -> Color(0xFF282A34)
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (theme == IslandTheme.LIQUID_GLASS) Color(0x88FFFFFF) else HairlineBorder,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = NothingRed,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(theme.title, style = MaterialTheme.typography.titleMedium, color = SignalWhite, maxLines = 1)
                        Text(
                            theme.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Touch Gesture Mapping
        item {
            NothingSectionHeader(title = "Touch Gesture Mapping", trailing = "PILL")
            Spacer(Modifier.height(6.dp))
            NothingCard {
                GestureDropdownRow(
                    label = "Single Tap",
                    selected = config.singleTapAction,
                    onSelect = { a -> onUpdateConfig { it.copy(singleTapAction = a) } }
                )
                GestureDropdownRow(
                    label = "Double Tap",
                    selected = config.doubleTapAction,
                    onSelect = { a -> onUpdateConfig { it.copy(doubleTapAction = a) } }
                )
                GestureDropdownRow(
                    label = "Long Press",
                    selected = config.longPressAction,
                    onSelect = { a -> onUpdateConfig { it.copy(longPressAction = a) } }
                )
                GestureDropdownRow(
                    label = "Swipe Left",
                    selected = config.swipeLeftAction,
                    onSelect = { a -> onUpdateConfig { it.copy(swipeLeftAction = a) } }
                )
                GestureDropdownRow(
                    label = "Swipe Right",
                    selected = config.swipeRightAction,
                    onSelect = { a -> onUpdateConfig { it.copy(swipeRightAction = a) } }
                )
            }
        }

        // Smart Rules
        item {
            NothingSectionHeader(title = "Smart Rules", trailing = "AUTO")
            Spacer(Modifier.height(6.dp))
            NothingCard {
                NothingToggleRow(
                    title = "Auto-Hide in Landscape Fullscreen",
                    subtitle = "Hides the pill automatically during games & videos",
                    checked = config.autoHideLandscapeFullscreen,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoHideLandscapeFullscreen = v) } },
                    testTag = "toggle_auto_hide_landscape"
                )
                NothingToggleRow(
                    title = "Live Activity Pinning",
                    subtitle = "Pin sports scores, delivery ETAs & Maps navigation",
                    checked = config.liveActivityPinningEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(liveActivityPinningEnabled = v) } },
                    testTag = "toggle_live_pinning"
                )
                NothingToggleRow(
                    title = "Charging & Low Battery Alerts",
                    subtitle = "Show charge progress, temperature & 15% warnings",
                    checked = config.batteryAlertsEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(batteryAlertsEnabled = v) } }
                )
                NothingToggleRow(
                    title = "Bluetooth Earbud Popups",
                    subtitle = "Show audio device name & earbud battery level",
                    checked = config.bluetoothAlertsEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(bluetoothAlertsEnabled = v) } }
                )
                NothingToggleRow(
                    title = "Ringer / Vibrate / Silent Pill",
                    subtitle = "Animate mode changes directly around camera cutout",
                    checked = config.ringerAlertsEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(ringerAlertsEnabled = v) } }
                )
                NothingToggleRow(
                    title = "Start Automatically on Boot",
                    subtitle = "Restore NothingIsland after restarting device",
                    checked = config.autoStartOnBoot,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoStartOnBoot = v) } }
                )
            }
        }

        // Installed Apps header + Search
        item {
            NothingSectionHeader(
                title = "App Filter, Colors & Dock",
                trailing = "DOCK ${config.quickLaunchPackages.size}/4"
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps...", color = SecondaryInk) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SecondaryInk) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NothingRed,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = SignalWhite,
                    unfocusedTextColor = SignalWhite,
                    focusedContainerColor = SurfaceElevated,
                    unfocusedContainerColor = SurfaceElevated
                ),
                modifier = Modifier.fillMaxWidth().testTag("apps_search_input")
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Toggle triggers island • Palette sets custom edge light • Pin adds to Quick-Launch Dock (max 4).",
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryInk
            )
        }

        if (appsLoading) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = NothingRed)
                }
            }
        } else if (filteredApps.isEmpty()) {
            item {
                NothingCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Apps, contentDescription = null, tint = SecondaryInk)
                        Spacer(Modifier.width(12.dp))
                        Text("No matching launchable apps found.", style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
                    }
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                val enabled = config.isAppAllowed(app.packageName)
                val customColor = config.getAppCustomColor(app.packageName)
                val pinned = config.quickLaunchPackages.contains(app.packageName)
                val badgeColor = customColor ?: app.dominantColorArgb

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (app.icon != null) {
                        Image(
                            bitmap = app.icon.asImageBitmap(),
                            contentDescription = app.label,
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(SurfaceHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Apps, contentDescription = null, tint = SecondaryInk)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = SignalWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(badgeColor))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (customColor != null) "CUSTOM ${ColorExtractor.formatHex(customColor)}" else "AUTO MATCH",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (customColor != null) Color(customColor) else SecondaryInk
                            )
                        }
                    }
                    IconButton(onClick = { onToggleQuickLaunch(app.packageName) }) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pin to quick-launch dock",
                            tint = if (pinned) StatusGreen else SecondaryInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { colorPickerApp = app }) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Set custom edge light color",
                            tint = if (customColor != null) Color(customColor) else SecondaryInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { onToggleAppEnabled(app.packageName, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SignalWhite,
                            checkedTrackColor = NothingRed,
                            uncheckedThumbColor = SecondaryInk,
                            uncheckedTrackColor = SurfaceHigh,
                            uncheckedBorderColor = HairlineBorder
                        )
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    colorPickerApp?.let { app ->
        PerAppColorDialog(
            app = app,
            currentColorArgb = config.getAppCustomColor(app.packageName),
            onSelectColor = { chosen ->
                onSetAppColor(app.packageName, chosen)
                colorPickerApp = null
            },
            onDismiss = { colorPickerApp = null }
        )
    }
}

@Composable
private fun GestureDropdownRow(
    label: String,
    selected: GestureAction,
    onSelect: (GestureAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = SignalWhite)
        Box {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceHigh)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(selected.label, style = MaterialTheme.typography.labelMedium, color = NothingRed)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = SurfaceElevated
            ) {
                GestureAction.entries.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.label, color = SignalWhite) },
                        onClick = {
                            onSelect(action)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerAppColorDialog(
    app: InstalledAppInfo,
    currentColorArgb: Long?,
    onSelectColor: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleLarge,
                color = SignalWhite
            )
        },
        text = {
            Column {
                Text(
                    text = "Choose a custom Edge Light override for this app's notifications:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryInk
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EdgeColorPresets.forEach { preset ->
                        ColorSwatchCircle(
                            colorArgb = preset.colorArgb,
                            selected = currentColorArgb == preset.colorArgb,
                            onClick = { onSelectColor(preset.colorArgb) }
                        )
                    }
                    // Also offer extracted app icon color
                    ColorSwatchCircle(
                        colorArgb = app.dominantColorArgb,
                        selected = currentColorArgb == app.dominantColorArgb,
                        onClick = { onSelectColor(app.dominantColorArgb) }
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { onSelectColor(null) }) {
                Text("USE AUTO", color = SecondaryInk)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("DONE", color = NothingRed)
            }
        }
    )
}
