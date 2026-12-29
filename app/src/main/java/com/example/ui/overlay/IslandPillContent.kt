package com.example.ui.overlay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.IslandConfig
import com.example.data.IslandEventType
import com.example.data.IslandRuntimeState
import com.example.data.IslandStateHub
import com.example.data.IslandTheme
import com.example.data.RingerModeState
import com.example.service.TimerStopwatchController
import com.example.ui.theme.NothingRed
import com.example.ui.theme.PrivacyOrange
import com.example.ui.theme.SignalWhite
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.WarmAmber

/**
 * Shared Dynamic Island host rendered identically inside WindowManager overlay
 * and the in-app Calibration / Studio live previews.
 *
 * Touch handling is instant:
 * - Single tap on the collapsed pill expands immediately (no double-tap wait or competing detectors).
 * - Tapping outside or swiping left/right dismisses/collapses smoothly.
 * - Snappy spring animation (~180–220ms).
 */
@Composable
fun IslandOverlayHost(
    config: IslandConfig,
    runtime: IslandRuntimeState,
    onReplyFocusChanged: (Boolean) -> Unit = {},
    alwaysAnimateEdgeLight: Boolean = false,
    allowGestureDispatch: Boolean = true,
    forceVisible: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val shouldBeVisible = forceVisible || alwaysAnimateEdgeLight || runtime.hasVisibleContent
    val isExpanded = runtime.isExpanded
    val showDualBubble = !isExpanded &&
        config.splitActivitiesEnabled &&
        hasSecondaryActivity(runtime)

    val targetWidthDp = when {
        isExpanded -> config.expandedWidth.dp
        runtime.activeEvent == IslandEventType.IDLE -> config.collapsedWidth.dp
        runtime.activeEvent == IslandEventType.MEDIA -> (config.collapsedWidth + 92f).dp
        runtime.activeEvent == IslandEventType.CALL -> (config.collapsedWidth + 104f).dp
        runtime.activeEvent == IslandEventType.TIMER ||
            runtime.activeEvent == IslandEventType.STOPWATCH -> (config.collapsedWidth + 88f).dp
        runtime.activeEvent == IslandEventType.NOTIFICATION -> (config.collapsedWidth + 128f).dp
        runtime.activeEvent == IslandEventType.CHARGING ||
            runtime.activeEvent == IslandEventType.BATTERY_LOW -> (config.collapsedWidth + 90f).dp
        runtime.activeEvent == IslandEventType.BLUETOOTH -> (config.collapsedWidth + 96f).dp
        runtime.activeEvent == IslandEventType.RINGER_MODE -> (config.collapsedWidth + 82f).dp
        runtime.activeEvent == IslandEventType.LIVE_ACTIVITY -> (config.collapsedWidth + 114f).dp
        else -> (config.collapsedWidth + 46f).dp
    }
    val targetHeightDp = if (isExpanded) config.expandedHeight.dp else config.collapsedHeight.dp
    val targetRadiusDp = if (isExpanded) 30.dp else config.cornerRadius.dp

    // Snappy spring physics (~180–220ms settle)
    val snappySpring = remember {
        spring<androidx.compose.ui.unit.Dp>(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMedium
        )
    }

    val animatedWidth by animateDpAsState(targetValue = targetWidthDp, animationSpec = snappySpring, label = "pill_width")
    val animatedHeight by animateDpAsState(targetValue = targetHeightDp, animationSpec = snappySpring, label = "pill_height")
    val animatedRadius by animateDpAsState(targetValue = targetRadiusDp, animationSpec = snappySpring, label = "pill_radius")

    val glowBuffer = (config.edgeGlowBlurDp * 1.2f + 6f).dp
    val pillShape = RoundedCornerShape(animatedRadius)
    var dragAccum by remember { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = shouldBeVisible,
        enter = scaleIn(initialScale = 0.82f, animationSpec = tween(170)) + fadeIn(tween(140)),
        exit = scaleOut(targetScale = 0.82f, animationSpec = tween(130)) + fadeOut(tween(110)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Outer container reserves room for glow without stealing inner single taps
            Box(
                modifier = Modifier
                    .width(animatedWidth + glowBuffer * 2)
                    .heightIn(min = 48.dp)
                    .height(animatedHeight + glowBuffer * 2),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(animatedWidth)
                        .height(animatedHeight)
                        .clip(pillShape)
                        .then(themedPillModifier(config.theme, pillShape))
                        .semantics { contentDescription = "Dynamic Island floating capsule" }
                        .testTag("dynamic_island_pill")
                        .then(
                            if (allowGestureDispatch) {
                                Modifier
                                    .draggable(
                                        orientation = Orientation.Horizontal,
                                        state = rememberDraggableState { delta -> dragAccum += delta },
                                        onDragStarted = { dragAccum = 0f },
                                        onDragStopped = {
                                            if (dragAccum < -42f) {
                                                IslandStateHub.executeGesture(context, config.swipeLeftAction)
                                            } else if (dragAccum > 42f) {
                                                IslandStateHub.executeGesture(context, config.swipeRightAction)
                                            }
                                            dragAccum = 0f
                                        }
                                    )
                                    .then(
                                        if (!isExpanded) {
                                            Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                IslandStateHub.executeGesture(context, config.singleTapAction)
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                            } else Modifier
                        )
                ) {
                    if (config.theme == IslandTheme.DOT_MATRIX) {
                        DotMatrixPillBackground()
                    }

                    AnimatedContent(
                        targetState = isExpanded to runtime.activeEvent,
                        transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
                        label = "pill_content"
                    ) { (expanded, event) ->
                        if (expanded) {
                            when (event) {
                                IslandEventType.NOTIFICATION -> runtime.activeNotification?.let {
                                    ExpandedNotificationCard(it, onReplyFocusChanged)
                                } ?: ExpandedMinimalCard(
                                    label = "No active alert",
                                    onClose = { IslandStateHub.expandOrCollapse(false) }
                                )
                                IslandEventType.MEDIA -> runtime.activeMedia?.let {
                                    ExpandedMediaCard(it)
                                } ?: ExpandedMinimalCard(
                                    label = "No active media",
                                    onClose = { IslandStateHub.expandOrCollapse(false) }
                                )
                                IslandEventType.CALL -> runtime.activeCall?.let {
                                    ExpandedCallCard(it)
                                } ?: ExpandedMinimalCard(
                                    label = "No active call",
                                    onClose = { IslandStateHub.expandOrCollapse(false) }
                                )
                                IslandEventType.TIMER -> ExpandedTimerCard(runtime.timer)
                                IslandEventType.STOPWATCH -> ExpandedStopwatchCard(runtime.stopwatch)
                                IslandEventType.CHARGING, IslandEventType.BATTERY_LOW ->
                                    ExpandedBatteryCard(runtime.battery)
                                IslandEventType.BLUETOOTH -> ExpandedBluetoothCard(runtime.bluetooth)
                                IslandEventType.RINGER_MODE -> ExpandedRingerCard(runtime.ringerMode)
                                IslandEventType.LIVE_ACTIVITY -> runtime.liveActivity?.let {
                                    ExpandedLiveActivityCard(it)
                                } ?: ExpandedMinimalCard(
                                    label = "No live activity",
                                    onClose = { IslandStateHub.expandOrCollapse(false) }
                                )
                                IslandEventType.IDLE -> ExpandedMinimalCard(
                                    label = "Ready for alerts & media",
                                    onClose = { IslandStateHub.expandOrCollapse(false) }
                                )
                            }
                        } else {
                            CompactPillContent(event = event, config = config, runtime = runtime)
                        }
                    }
                }

                // Luminous animated Edge Light around the exact pill perimeter
                EdgeLightCanvas(
                    config = config,
                    cornerRadius = animatedRadius,
                    trigger = runtime.edgeLightTrigger,
                    alwaysAnimate = alwaysAnimateEdgeLight,
                    insetPadding = glowBuffer,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Dual / Split secondary floating bubble (e.g., music + timer or notification)
            if (showDualBubble) {
                SecondarySplitBubble(
                    config = config,
                    runtime = runtime,
                    height = animatedHeight,
                    onClick = { IslandStateHub.expandOrCollapse(true) }
                )
            }
        }
    }
}

@Composable
private fun CompactPillContent(
    event: IslandEventType,
    config: IslandConfig,
    runtime: IslandRuntimeState
) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        when (event) {
            IslandEventType.MEDIA -> {
                val m = runtime.activeMedia
                if (m?.albumArt != null) {
                    Image(
                        bitmap = m.albumArt.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(18.dp).clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color(m?.dominantColorArgb ?: 0xFFD71921),
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                AnimatedWaveformBars(
                    isPlaying = m?.isPlaying == true,
                    accentColor = Color(m?.dominantColorArgb ?: 0xFFD71921),
                    barCount = 4,
                    maxHeightDp = 14
                )
            }
            IslandEventType.NOTIFICATION -> {
                val n = runtime.activeNotification
                if (n?.appIcon != null) {
                    Image(
                        bitmap = n.appIcon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp).clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = NothingRed,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = n?.title.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            IslandEventType.CALL -> {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = StatusGreen,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = runtime.activeCall?.callerName.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            IslandEventType.TIMER -> {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = WarmAmber,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = TimerStopwatchController.formatTimer(runtime.timer.remainingSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmAmber
                )
            }
            IslandEventType.STOPWATCH -> {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = TimerStopwatchController.formatStopwatch(runtime.stopwatch.elapsedMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF00E5FF)
                )
            }
            IslandEventType.CHARGING, IslandEventType.BATTERY_LOW -> {
                val c = if (runtime.battery.isLow) NothingRed else StatusGreen
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = c,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${runtime.battery.percentage}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = c
                )
            }
            IslandEventType.BLUETOOTH -> {
                Icon(
                    imageVector = Icons.Rounded.BluetoothAudio,
                    contentDescription = null,
                    tint = Color(0xFF2B7CFF),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.weight(1f))
                val pct = runtime.bluetooth?.batteryPercent ?: -1
                Text(
                    text = if (pct >= 0) "$pct%" else "BT",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF2B7CFF)
                )
            }
            IslandEventType.RINGER_MODE -> {
                val (icon, color) = when (runtime.ringerMode) {
                    RingerModeState.SILENT -> Icons.Rounded.VolumeOff to NothingRed
                    RingerModeState.VIBRATE -> Icons.Rounded.Vibration to WarmAmber
                    RingerModeState.NORMAL -> Icons.Rounded.VolumeUp to StatusGreen
                }
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
                Spacer(Modifier.weight(1f))
                Text(
                    text = runtime.ringerMode.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = color
                )
            }
            IslandEventType.LIVE_ACTIVITY -> {
                val live = runtime.liveActivity
                val accent = Color(live?.accentColorArgb ?: 0xFF2EE57DL)
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = live?.title.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            IslandEventType.IDLE -> {
                Spacer(Modifier.weight(1f))
                if (config.privacyDotsEnabled && (runtime.cameraInUse || runtime.micInUse)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (runtime.cameraInUse) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(StatusGreen))
                        }
                        if (runtime.micInUse) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(PrivacyOrange))
                        }
                    }
                }
            }
        }

        if (event != IslandEventType.IDLE && config.privacyDotsEnabled && (runtime.cameraInUse || runtime.micInUse)) {
            Spacer(Modifier.width(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (runtime.cameraInUse) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(StatusGreen))
                }
                if (runtime.micInUse) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(PrivacyOrange))
                }
            }
        }
    }
}

@Composable
private fun SecondarySplitBubble(
    config: IslandConfig,
    runtime: IslandRuntimeState,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val icon = when {
        runtime.activeEvent != IslandEventType.TIMER && runtime.timer.isRunning -> Icons.Rounded.Timer to WarmAmber
        runtime.activeEvent != IslandEventType.NOTIFICATION && runtime.activeNotification != null ->
            Icons.Rounded.NotificationsActive to NothingRed
        runtime.activeEvent != IslandEventType.MEDIA && runtime.activeMedia?.isPlaying == true ->
            Icons.Rounded.MusicNote to Color(runtime.activeMedia.dominantColorArgb)
        else -> return
    }
    Box(
        modifier = Modifier
            .size(height.coerceAtLeast(36.dp))
            .clip(CircleShape)
            .then(themedPillModifier(config.theme, CircleShape))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon.first,
            contentDescription = "Secondary active item",
            tint = icon.second,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun hasSecondaryActivity(rt: IslandRuntimeState): Boolean {
    var count = 0
    if (rt.activeMedia?.isPlaying == true) count++
    if (rt.timer.isRunning) count++
    if (rt.activeNotification != null) count++
    if (rt.activeCall != null) count++
    return count >= 2
}

private fun themedPillModifier(theme: IslandTheme, shape: RoundedCornerShape): Modifier =
    when (theme) {
        IslandTheme.PURE_BLACK -> Modifier
            .background(Color.Black, shape)
            .border(0.75.dp, Color(0xFF1D1D22), shape)
        IslandTheme.DOT_MATRIX -> Modifier
            .background(Color(0xFF070709), shape)
            .border(1.dp, Color(0xFF2B2B35), shape)
        IslandTheme.LIQUID_GLASS -> Modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xE0252730), Color(0xCC0D0E12))
                ),
                shape
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    colors = listOf(Color(0x70FFFFFF), Color(0x18FFFFFF))
                ),
                shape
            )
    }

@Composable
private fun DotMatrixPillBackground() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val spacing = 9.dp.toPx()
        var y = spacing / 2f
        while (y < size.height) {
            var x = spacing / 2f
            while (x < size.width) {
                drawCircle(
                    color = Color(0x28FFFFFF),
                    radius = 1.dp.toPx(),
                    center = Offset(x, y)
                )
                x += spacing
            }
            y += spacing
        }
    }
}
