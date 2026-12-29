package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.IslandConfig
import com.example.data.IslandRuntimeState
import com.example.data.IslandStateHub
import com.example.ui.components.NothingCard
import com.example.ui.components.NothingSectionHeader
import com.example.ui.components.NothingSliderRow
import com.example.ui.components.NothingToggleRow
import com.example.ui.overlay.IslandOverlayHost
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NothingRed
import com.example.ui.theme.SecondaryInk
import com.example.ui.theme.SignalWhite
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.SurfaceMatte

@Composable
fun CalibrationScreen(
    config: IslandConfig,
    runtime: IslandRuntimeState,
    onUpdateConfig: ((IslandConfig) -> IslandConfig) -> Unit,
    onResetPreset: () -> Unit
) {
    var previewExpanded by remember { mutableStateOf(false) }

    // Keep live overlay visible over the camera cutout only while actively calibrating
    DisposableEffect(Unit) {
        IslandStateHub.setPreviewMode(true)
        onDispose {
            IslandStateHub.setPreviewMode(false)
            IslandStateHub.expandOrCollapse(false)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CALIBRATION",
                        style = MaterialTheme.typography.displayMedium,
                        color = SignalWhite
                    )
                    Text(
                        text = "LIVE PUNCH-HOLE ALIGNMENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryInk
                    )
                }
                OutlinedButton(
                    onClick = onResetPreset,
                    border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalWhite),
                    modifier = Modifier.height(48.dp).testTag("calibration_reset_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("3A FIT", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Interactive live preview stage showing both the punch-hole crosshair & pill offset
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (previewExpanded) 244.dp else 118.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceMatte)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.TopCenter
            ) {
                // Reference grid & Nothing Phone (3a) centered punch-hole reticle
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gridStep = 16.dp.toPx()
                    var gx = gridStep
                    while (gx < size.width) {
                        drawLine(Color(0x14FFFFFF), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                        gx += gridStep
                    }
                    var gy = gridStep
                    while (gy < size.height) {
                        drawLine(Color(0x14FFFFFF), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        gy += gridStep
                    }
                    // Camera cutout guide circle
                    val cx = size.width / 2f
                    val cy = 26.dp.toPx()
                    drawCircle(Color(0xFF1F2026), radius = 11.dp.toPx(), center = Offset(cx, cy))
                    drawLine(
                        Color(0x55D71921),
                        Offset(cx, 0f),
                        Offset(cx, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Live scaled preview capsule responding identically to sliders
                Box(
                    modifier = Modifier.offset(
                        x = config.offsetX.dp,
                        y = (12f + config.offsetY).coerceAtLeast(0f).dp
                    )
                ) {
                    IslandOverlayHost(
                        config = config,
                        runtime = runtime.copy(isExpanded = previewExpanded),
                        allowGestureDispatch = false,
                        forceVisible = true
                    )
                }

                Text(
                    text = "AUTO CUTOUT + X ${config.offsetX.roundToInt()}dp • Y ${config.offsetY.roundToInt()}dp • ${config.collapsedWidth.roundToInt()}×${config.collapsedHeight.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryInk,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                )
            }
        }

        // Position sliders (1dp fine increments relative to auto-detected DisplayCutout center)
        item {
            NothingSectionHeader(title = "Position Fine-Tune", trailing = "1 DP STEP")
            Spacer(Modifier.height(6.dp))
            NothingCard {
                NothingSliderRow(
                    label = "X Offset from Cutout Center",
                    valueText = "${config.offsetX.roundToInt()} dp",
                    value = config.offsetX,
                    valueRange = -120f..120f,
                    steps = 239,
                    onValueChange = { v -> onUpdateConfig { it.copy(offsetX = v.roundToInt().toFloat()) } },
                    testTag = "slider_offset_x"
                )
                Spacer(Modifier.height(6.dp))
                NothingSliderRow(
                    label = "Y Offset from Cutout Center",
                    valueText = "${config.offsetY.roundToInt()} dp",
                    value = config.offsetY,
                    valueRange = -24f..48f,
                    steps = 71,
                    onValueChange = { v -> onUpdateConfig { it.copy(offsetY = v.roundToInt().toFloat()) } },
                    testTag = "slider_offset_y"
                )
            }
        }

        // Collapsed Pill sliders
        item {
            NothingSectionHeader(title = "Collapsed Pill Dimensions", trailing = "1 DP STEP")
            Spacer(Modifier.height(6.dp))
            NothingCard {
                NothingSliderRow(
                    label = "Collapsed Width",
                    valueText = "${config.collapsedWidth.roundToInt()} dp",
                    value = config.collapsedWidth,
                    valueRange = 44f..220f,
                    steps = 175,
                    onValueChange = { v ->
                        previewExpanded = false
                        onUpdateConfig { it.copy(collapsedWidth = v.roundToInt().toFloat()) }
                    },
                    testTag = "slider_collapsed_w"
                )
                Spacer(Modifier.height(6.dp))
                NothingSliderRow(
                    label = "Collapsed Height",
                    valueText = "${config.collapsedHeight.roundToInt()} dp",
                    value = config.collapsedHeight,
                    valueRange = 20f..54f,
                    steps = 33,
                    onValueChange = { v ->
                        previewExpanded = false
                        onUpdateConfig { it.copy(collapsedHeight = v.roundToInt().toFloat()) }
                    },
                    testTag = "slider_collapsed_h"
                )
                Spacer(Modifier.height(6.dp))
                NothingSliderRow(
                    label = "Corner Radius",
                    valueText = "${config.cornerRadius.roundToInt()} dp",
                    value = config.cornerRadius,
                    valueRange = 4f..32f,
                    steps = 27,
                    onValueChange = { v -> onUpdateConfig { it.copy(cornerRadius = v.roundToInt().toFloat()) } },
                    testTag = "slider_corner_radius"
                )
            }
        }

        // Expanded Pill sliders
        item {
            NothingSectionHeader(title = "Expanded Pill Dimensions", trailing = "1 DP STEP")
            Spacer(Modifier.height(6.dp))
            NothingCard {
                NothingSliderRow(
                    label = "Expanded Width",
                    valueText = "${config.expandedWidth.roundToInt()} dp",
                    value = config.expandedWidth,
                    valueRange = 260f..396f,
                    steps = 135,
                    onValueChange = { v ->
                        previewExpanded = true
                        IslandStateHub.expandOrCollapse(true)
                        onUpdateConfig { it.copy(expandedWidth = v.roundToInt().toFloat()) }
                    },
                    testTag = "slider_expanded_w"
                )
                Spacer(Modifier.height(6.dp))
                NothingSliderRow(
                    label = "Expanded Height",
                    valueText = "${config.expandedHeight.roundToInt()} dp",
                    value = config.expandedHeight,
                    valueRange = 110f..260f,
                    steps = 149,
                    onValueChange = { v ->
                        previewExpanded = true
                        IslandStateHub.expandOrCollapse(true)
                        onUpdateConfig { it.copy(expandedHeight = v.roundToInt().toFloat()) }
                    },
                    testTag = "slider_expanded_h"
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            previewExpanded = !previewExpanded
                            IslandStateHub.expandOrCollapse(previewExpanded)
                        },
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (previewExpanded) NothingRed else HairlineBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(
                            text = if (previewExpanded) "COLLAPSE LIVE PILL" else "EXPAND LIVE PILL TO PREVIEW",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalWhite
                        )
                    }
                }
            }
        }

        // Cutout Indicators & Split Activity toggles
        item {
            NothingSectionHeader(title = "Cutout Indicators", trailing = "LIVE")
            Spacer(Modifier.height(6.dp))
            NothingCard {
                NothingToggleRow(
                    title = "Privacy Indicator Dots",
                    subtitle = "Green dot for camera & orange dot for mic inside pill",
                    checked = config.privacyDotsEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(privacyDotsEnabled = v) } },
                    testTag = "toggle_privacy_dots"
                )
                NothingToggleRow(
                    title = "Dual / Split Activities",
                    subtitle = "Show second bubble beside pill (e.g. music + timer)",
                    checked = config.splitActivitiesEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(splitActivitiesEnabled = v) } },
                    testTag = "toggle_split_activities"
                )
            }
        }

        item {
            Text(
                text = "Auto-centered to your Nothing Phone (3a) DisplayCutout camera. The live pill stays visible only while calibrating and auto-hides when idle.",
                style = MaterialTheme.typography.bodyMedium,
                color = StatusGreen.copy(alpha = 0.8f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
