package com.example.ui.screens

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.EdgeColorPresets
import com.example.data.EdgeLightMode
import com.example.data.IslandConfig
import com.example.data.IslandEventType
import com.example.data.IslandRuntimeState
import com.example.ui.components.ColorSwatchCircle
import com.example.ui.components.HsvColorWheel
import com.example.ui.components.NothingCard
import com.example.ui.components.NothingSectionHeader
import com.example.ui.components.NothingSliderRow
import com.example.ui.components.NothingToggleRow
import com.example.ui.overlay.IslandOverlayHost
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NothingRed
import com.example.ui.theme.SecondaryInk
import com.example.ui.theme.SignalWhite
import com.example.ui.theme.SpaceMonoFontFamily
import com.example.ui.theme.SurfaceHigh
import com.example.ui.theme.SurfaceMatte
import com.example.util.ColorExtractor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EdgeLightStudioScreen(
    config: IslandConfig,
    runtime: IslandRuntimeState,
    onUpdateConfig: ((IslandConfig) -> IslandConfig) -> Unit,
    onTestEdgeLight: () -> Unit,
    onOpenAppsTab: () -> Unit
) {
    var editingGradientEnd by remember { mutableStateOf(false) }
    val activeColorArgb = when {
        config.edgeLightMode == EdgeLightMode.GRADIENT && editingGradientEnd -> config.gradientEndArgb
        config.edgeLightMode == EdgeLightMode.GRADIENT -> config.gradientStartArgb
        else -> config.solidColorArgb
    }
    var hexInput by remember(activeColorArgb) {
        mutableStateOf(ColorExtractor.formatHex(activeColorArgb))
    }

    val r = AndroidColor.red(activeColorArgb.toInt()).toFloat()
    val g = AndroidColor.green(activeColorArgb.toInt()).toFloat()
    val b = AndroidColor.blue(activeColorArgb.toInt()).toFloat()

    fun applyColor(newArgb: Long) {
        if (config.edgeLightMode == EdgeLightMode.GRADIENT) {
            if (editingGradientEnd) onUpdateConfig { it.copy(gradientEndArgb = newArgb) }
            else onUpdateConfig { it.copy(gradientStartArgb = newArgb) }
        } else {
            onUpdateConfig { it.copy(solidColorArgb = newArgb) }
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
                    text = "EDGE LIGHT STUDIO",
                    style = MaterialTheme.typography.displayMedium,
                    color = SignalWhite
                )
                Text(
                    text = "PERIMETER COMET GLOW ENGINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryInk
                )
            }
        }

        // Live animated glow preview stage
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceMatte)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                IslandOverlayHost(
                    config = config.copy(collapsedWidth = 176f, collapsedHeight = 40f),
                    runtime = runtime.copy(
                        activeEvent = IslandEventType.IDLE,
                        isExpanded = false
                    ),
                    alwaysAnimateEdgeLight = true,
                    allowGestureDispatch = false
                )
                Text(
                    text = config.edgeLightMode.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryInk,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                )
            }
        }

        // Test button + master glow toggle
        item {
            NothingCard {
                Button(
                    onClick = onTestEdgeLight,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NothingRed,
                        contentColor = SignalWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("studio_test_edge_button")
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("TEST EDGE LIGHT ON LIVE PILL", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(8.dp))
                NothingToggleRow(
                    title = "Edge Light on Notifications",
                    subtitle = "Automatically orbit around cutout when alerts arrive",
                    checked = config.edgeLightEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(edgeLightEnabled = v) } },
                    testTag = "toggle_edge_enabled"
                )
            }
        }

        // Mode Selector (all 5 modes)
        item {
            NothingSectionHeader(title = "Color Mode", trailing = "5 MODES")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EdgeLightMode.entries) { mode ->
                    val selected = config.edgeLightMode == mode
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) NothingRed else SurfaceHigh)
                            .border(1.dp, if (selected) NothingRed else HairlineBorder, RoundedCornerShape(14.dp))
                            .clickable { onUpdateConfig { it.copy(edgeLightMode = mode) } }
                            .padding(horizontal = 16.dp)
                            .testTag("edge_mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalWhite
                        )
                    }
                }
            }
        }

        // Mode-specific color controls
        item {
            when (config.edgeLightMode) {
                EdgeLightMode.SOLID, EdgeLightMode.GRADIENT -> {
                    NothingCard {
                        if (config.edgeLightMode == EdgeLightMode.GRADIENT) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GradientEndpointChip(
                                    label = "START COLOR",
                                    colorArgb = config.gradientStartArgb,
                                    selected = !editingGradientEnd,
                                    onClick = { editingGradientEnd = false },
                                    modifier = Modifier.weight(1f)
                                )
                                GradientEndpointChip(
                                    label = "END COLOR",
                                    colorArgb = config.gradientEndArgb,
                                    selected = editingGradientEnd,
                                    onClick = { editingGradientEnd = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // 8 Quick Presets
                        Text(
                            text = "QUICK PRESETS",
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryInk
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            EdgeColorPresets.forEach { preset ->
                                ColorSwatchCircle(
                                    colorArgb = preset.colorArgb,
                                    selected = (activeColorArgb and 0xFFFFFFL) == (preset.colorArgb and 0xFFFFFFL),
                                    onClick = { applyColor(preset.colorArgb) },
                                    modifier = Modifier.testTag("preset_${preset.name.lowercase().replace(" ", "_")}")
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        HsvColorWheel(
                            selectedColorArgb = activeColorArgb,
                            onColorChanged = { applyColor(it) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(10.dp))
                        // RGB fine sliders
                        NothingSliderRow(
                            label = "Red (R)",
                            valueText = r.toInt().toString(),
                            value = r,
                            valueRange = 0f..255f,
                            onValueChange = { nr ->
                                applyColor(AndroidColor.rgb(nr.toInt(), g.toInt(), b.toInt()).toLong() and 0xFFFFFFFFL)
                            },
                            accentColor = Color(0xFFFF4D4F)
                        )
                        NothingSliderRow(
                            label = "Green (G)",
                            valueText = g.toInt().toString(),
                            value = g,
                            valueRange = 0f..255f,
                            onValueChange = { ng ->
                                applyColor(AndroidColor.rgb(r.toInt(), ng.toInt(), b.toInt()).toLong() and 0xFFFFFFFFL)
                            },
                            accentColor = Color(0xFF2EE57D)
                        )
                        NothingSliderRow(
                            label = "Blue (B)",
                            valueText = b.toInt().toString(),
                            value = b,
                            valueRange = 0f..255f,
                            onValueChange = { nb ->
                                applyColor(AndroidColor.rgb(r.toInt(), g.toInt(), nb.toInt()).toLong() and 0xFFFFFFFFL)
                            },
                            accentColor = Color(0xFF2B7CFF)
                        )

                        Spacer(Modifier.height(8.dp))
                        // Hex input
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(activeColorArgb))
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                            )
                            OutlinedTextField(
                                value = hexInput,
                                onValueChange = { raw ->
                                    hexInput = raw
                                    ColorExtractor.parseHexColor(raw)?.let { applyColor(it) }
                                },
                                label = { Text("HEX CODE", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = SpaceMonoFontFamily),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NothingRed,
                                    unfocusedBorderColor = HairlineBorder,
                                    focusedTextColor = SignalWhite,
                                    unfocusedTextColor = SignalWhite,
                                    cursorColor = NothingRed
                                ),
                                modifier = Modifier.weight(1f).testTag("studio_hex_input")
                            )
                        }
                    }
                }
                EdgeLightMode.RAINBOW -> {
                    NothingCard {
                        Text(
                            text = "Rainbow / Aurora Wave",
                            style = MaterialTheme.typography.titleLarge,
                            color = SignalWhite
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Cycles smoothly across Red, Amber, Green, Cyan, Blue, and Purple around your pill perimeter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryInk
                        )
                    }
                }
                EdgeLightMode.AUTO_APP_COLOR -> {
                    NothingCard {
                        Text(
                            text = "Auto-Match App Color",
                            style = MaterialTheme.typography.titleLarge,
                            color = SignalWhite
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Automatically extracts the dominant vibrant accent from each incoming notification's app icon (e.g., green for Spotify/WhatsApp, red for YouTube).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryInk
                        )
                    }
                }
                EdgeLightMode.PER_APP_OVERRIDE -> {
                    NothingCard {
                        Text(
                            text = "Per-App Custom Color Override",
                            style = MaterialTheme.typography.titleLarge,
                            color = SignalWhite
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Assign individual glow colors to any installed app. Apps without an override fall back to their extracted icon color.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryInk
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onOpenAppsTab,
                            border = androidx.compose.foundation.BorderStroke(1.dp, NothingRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = SignalWhite, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("MANAGE PER-APP COLORS", style = MaterialTheme.typography.labelLarge, color = SignalWhite)
                        }
                    }
                }
            }
        }

        // Behavior sliders
        item {
            NothingSectionHeader(title = "Animation Behavior", trailing = "TUNING")
            Spacer(Modifier.height(6.dp))
            NothingCard {
                NothingSliderRow(
                    label = "Stroke Thickness",
                    valueText = String.format("%.1f dp", config.edgeStrokeWidthDp),
                    value = config.edgeStrokeWidthDp,
                    valueRange = 1.5f..6.5f,
                    onValueChange = { v -> onUpdateConfig { it.copy(edgeStrokeWidthDp = v) } },
                    testTag = "slider_edge_stroke"
                )
                Spacer(Modifier.height(6.dp))
                NothingSliderRow(
                    label = "Glow Blur Radius",
                    valueText = "${config.edgeGlowBlurDp.toInt()} dp",
                    value = config.edgeGlowBlurDp,
                    valueRange = 2f..22f,
                    onValueChange = { v -> onUpdateConfig { it.copy(edgeGlowBlurDp = v) } },
                    testTag = "slider_edge_blur"
                )
                Spacer(Modifier.height(6.dp))
                NothingSliderRow(
                    label = "Travel Speed",
                    valueText = String.format("%.1fx", config.edgeSpeed),
                    value = config.edgeSpeed,
                    valueRange = 0.4f..2.5f,
                    onValueChange = { v -> onUpdateConfig { it.copy(edgeSpeed = v) } },
                    testTag = "slider_edge_speed"
                )
                Spacer(Modifier.height(6.dp))
                NothingSliderRow(
                    label = "Lap Duration",
                    valueText = String.format("%.1fs", config.edgeDurationMs / 1000f),
                    value = config.edgeDurationMs.toFloat(),
                    valueRange = 1000f..6000f,
                    onValueChange = { v -> onUpdateConfig { it.copy(edgeDurationMs = v.toInt()) } },
                    testTag = "slider_edge_duration"
                )
                Spacer(Modifier.height(6.dp))
                NothingSliderRow(
                    label = "Repeat Count",
                    valueText = "${config.edgeRepeatCount}×",
                    value = config.edgeRepeatCount.toFloat(),
                    valueRange = 1f..6f,
                    steps = 4,
                    onValueChange = { v -> onUpdateConfig { it.copy(edgeRepeatCount = v.toInt()) } },
                    testTag = "slider_edge_repeat"
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun GradientEndpointChip(
    label: String,
    colorArgb: Long,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) SurfaceHigh else SurfaceMatte)
            .border(1.5.dp, if (selected) Color(colorArgb) else HairlineBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(Color(colorArgb))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) SignalWhite else SecondaryInk,
            maxLines = 1
        )
    }
}
