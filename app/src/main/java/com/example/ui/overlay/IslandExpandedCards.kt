package com.example.ui.overlay

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ActiveMediaInfo
import com.example.data.ActiveNotification
import com.example.data.BatteryInfo
import com.example.data.BluetoothInfo
import com.example.data.CallInfo
import com.example.data.IslandConfig
import com.example.data.IslandStateHub
import com.example.data.LiveActivityInfo
import com.example.data.RingerModeState
import com.example.data.StopwatchState
import com.example.data.TimerState
import com.example.service.TimerStopwatchController
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NothingRed
import com.example.ui.theme.SecondaryInk
import com.example.ui.theme.SignalWhite
import com.example.ui.theme.SpaceMonoFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.SurfaceHigh
import com.example.ui.theme.WarmAmber
import com.example.util.ColorExtractor
import kotlinx.coroutines.delay

@Composable
fun AnimatedWaveformBars(
    isPlaying: Boolean,
    accentColor: Color,
    barCount: Int = 4,
    maxHeightDp: Int = 16
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(maxHeightDp.dp)
    ) {
        for (i in 0 until barCount) {
            val anim by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 360 + i * 110, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$i"
            )
            val fraction = if (isPlaying) anim else 0.25f
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((maxHeightDp * fraction).coerceAtLeast(3f).dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
    }
}

@Composable
fun ExpandedNotificationCard(
    notification: ActiveNotification,
    onReplyFocusChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var replyDraft by remember(notification.key) { mutableStateOf("") }
    val supportsReply = notification.replyIntent != null && notification.remoteInputs.isNotEmpty()

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (notification.appIcon != null) {
                Image(
                    bitmap = notification.appIcon.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_app_icon),
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(Color(notification.dominantColorArgb).copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = Color(notification.dominantColorArgb),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = SignalWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (notification.liveBadge != null) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = notification.liveBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusGreen,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(StatusGreen.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = notification.text.ifBlank { notification.appName },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { IslandStateHub.openActiveApp(context, notification.packageName) },
                modifier = Modifier.testTag("pill_open_notif_app")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.cd_open_app),
                    tint = SignalWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { IslandStateHub.dismissCurrentEvent() },
                modifier = Modifier.testTag("pill_dismiss_notif")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_dismiss),
                    tint = SecondaryInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (supportsReply) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceHigh)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(start = 12.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (replyDraft.isEmpty()) {
                        Text(
                            text = "Quick reply...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryInk
                        )
                    }
                    BasicTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        singleLine = true,
                        cursorBrush = SolidColor(NothingRed),
                        textStyle = TextStyle(
                            color = SignalWhite,
                            fontSize = 13.sp,
                            fontFamily = SpaceMonoFontFamily
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { onReplyFocusChanged(it.isFocused) }
                            .testTag("pill_quick_reply_input")
                    )
                }
                IconButton(
                    onClick = {
                        if (replyDraft.isNotBlank()) {
                            IslandStateHub.sendQuickReply(context, notification, replyDraft.trim())
                            replyDraft = ""
                            onReplyFocusChanged(false)
                        }
                    },
                    modifier = Modifier.testTag("pill_send_reply")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send_reply),
                        tint = if (replyDraft.isNotBlank()) NothingRed else SecondaryInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = notification.appName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryInk
                )
                Text(
                    text = "TAP OPEN • SWIPE DISMISS",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryInk.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@Composable
fun ExpandedMediaCard(media: ActiveMediaInfo) {
    val context = LocalContext.current
    val accent = Color(media.dominantColorArgb)
    val duration = media.durationMs.coerceAtLeast(1L)
    var draggingValue by remember { mutableStateOf<Float?>(null) }
    val currentFraction = draggingValue ?: (media.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (media.albumArt != null) {
                Image(
                    bitmap = media.albumArt.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = stringResource(R.string.cd_album_art),
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SignalWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = media.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            AnimatedWaveformBars(isPlaying = media.isPlaying, accentColor = accent, barCount = 5, maxHeightDp = 22)
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formatMs(media.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryInk
                )
                Slider(
                    value = currentFraction,
                    onValueChange = { draggingValue = it },
                    onValueChangeFinished = {
                        draggingValue?.let { frac ->
                            IslandStateHub.mediaSeekTo?.invoke((frac * duration).toLong())
                        }
                        draggingValue = null
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = SignalWhite,
                        activeTrackColor = accent,
                        inactiveTrackColor = HairlineBorder
                    ),
                    modifier = Modifier.weight(1f).height(24.dp)
                )
                Text(
                    text = formatMs(media.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryInk
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { IslandStateHub.openActiveApp(context, media.packageName) },
                    modifier = Modifier.testTag("pill_media_open")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_app),
                        tint = SecondaryInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { IslandStateHub.mediaSkipPrevious?.invoke() },
                    modifier = Modifier.testTag("pill_media_prev")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = SignalWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(
                    onClick = { IslandStateHub.mediaTogglePlayPause?.invoke() },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SignalWhite)
                        .testTag("pill_media_play_pause")
                ) {
                    Icon(
                        imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.Black,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(
                    onClick = { IslandStateHub.mediaSkipNext?.invoke() },
                    modifier = Modifier.testTag("pill_media_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = SignalWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(
                    onClick = { IslandStateHub.expandOrCollapse(false) },
                    modifier = Modifier.testTag("pill_media_collapse")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_expanded),
                        tint = SecondaryInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ExpandedCallCard(call: CallInfo) {
    var elapsedSec by remember(call.startedAtMs) {
        mutableLongStateOf(((System.currentTimeMillis() - call.startedAtMs) / 1000L).coerceAtLeast(0L))
    }
    LaunchedEffect(call.startedAtMs, call.isIncoming) {
        if (!call.isIncoming) {
            while (true) {
                delay(1000L)
                elapsedSec = ((System.currentTimeMillis() - call.startedAtMs) / 1000L).coerceAtLeast(0L)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(StatusGreen.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = StatusGreen,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = call.callerName,
                    style = MaterialTheme.typography.titleLarge,
                    color = SignalWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (call.isIncoming) call.statusText else formatDuration(elapsedSec),
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusGreen
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { IslandStateHub.toggleCallMute?.invoke() },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (call.isMuted) SignalWhite else SurfaceHigh)
            ) {
                Icon(
                    imageVector = if (call.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.cd_call_mute),
                    tint = if (call.isMuted) Color.Black else SignalWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { IslandStateHub.toggleCallSpeaker?.invoke() },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (call.isSpeaker) SignalWhite else SurfaceHigh)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_call_speaker),
                    tint = if (call.isSpeaker) Color.Black else SignalWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (call.isIncoming && call.answerIntent != null) {
                IconButton(
                    onClick = { runCatching { call.answerIntent.send() } },
                    modifier = Modifier.clip(CircleShape).background(StatusGreen)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "Answer call",
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(
                onClick = {
                    runCatching { call.declineIntent?.send() }
                    IslandStateHub.updateRuntime { it.copy(activeCall = null, isExpanded = false) }
                },
                modifier = Modifier.clip(CircleShape).background(NothingRed)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CallEnd,
                    contentDescription = stringResource(R.string.cd_call_end),
                    tint = SignalWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ExpandedTimerCard(timer: TimerState) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = if (timer.isFinished) "TIME UP" else "TIMER",
                style = MaterialTheme.typography.labelSmall,
                color = if (timer.isFinished) NothingRed else WarmAmber
            )
            Text(
                text = TimerStopwatchController.formatTimer(timer.remainingSeconds),
                style = MaterialTheme.typography.displayMedium,
                color = SignalWhite
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = {
                    if (timer.isRunning) TimerStopwatchController.pauseTimer()
                    else TimerStopwatchController.resumeTimer()
                },
                modifier = Modifier.clip(CircleShape).background(WarmAmber)
            ) {
                Icon(
                    imageVector = if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (timer.isRunning) "Pause timer" else "Resume timer",
                    tint = Color.Black
                )
            }
            IconButton(
                onClick = { TimerStopwatchController.resetTimer() },
                modifier = Modifier.clip(CircleShape).background(SurfaceHigh)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset timer",
                    tint = SignalWhite
                )
            }
        }
    }
}

@Composable
fun ExpandedStopwatchCard(sw: StopwatchState) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "STOPWATCH",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF00E5FF)
            )
            Text(
                text = TimerStopwatchController.formatStopwatch(sw.elapsedMs),
                style = MaterialTheme.typography.displayMedium,
                color = SignalWhite
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = { TimerStopwatchController.toggleStopwatch() },
                modifier = Modifier.clip(CircleShape).background(Color(0xFF00E5FF))
            ) {
                Icon(
                    imageVector = if (sw.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Toggle stopwatch",
                    tint = Color.Black
                )
            }
            IconButton(
                onClick = { TimerStopwatchController.resetStopwatch() },
                modifier = Modifier.clip(CircleShape).background(SurfaceHigh)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset stopwatch",
                    tint = SignalWhite
                )
            }
        }
    }
}

@Composable
fun ExpandedBatteryCard(battery: BatteryInfo) {
    val accent = when {
        battery.isLow -> NothingRed
        battery.isCharging -> StatusGreen
        else -> SignalWhite
    }
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp)) {
                CircularProgressIndicator(
                    progress = { (battery.percentage / 100f).coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = HairlineBorder,
                    strokeWidth = 5.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(
                    imageVector = if (battery.isLow) Icons.Rounded.BatteryAlert else Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = "${battery.percentage}%",
                    style = MaterialTheme.typography.displayMedium,
                    color = SignalWhite
                )
                Text(
                    text = when {
                        battery.isFastCharging -> "FAST CHARGE • ${battery.plugTypeLabel}"
                        battery.isCharging -> "CHARGING • ${battery.plugTypeLabel}"
                        battery.isLow -> "LOW BATTERY"
                        else -> "BATTERY STATUS"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = String.format("%.1f°C", battery.temperatureC),
                style = MaterialTheme.typography.labelLarge,
                color = SignalWhite
            )
            Text(
                text = "TEMP",
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryInk
            )
        }
    }
}

@Composable
fun ExpandedBluetoothCard(bt: BluetoothInfo?) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF2B7CFF).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.BluetoothAudio,
                    contentDescription = null,
                    tint = Color(0xFF2B7CFF),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = bt?.deviceName ?: "Bluetooth Audio",
                    style = MaterialTheme.typography.titleMedium,
                    color = SignalWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (bt?.connected == true) "CONNECTED" else "DISCONNECTED",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusGreen
                )
            }
        }
        val btPct = bt?.batteryPercent ?: -1
        if (btPct >= 0) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
                CircularProgressIndicator(
                    progress = { (btPct / 100f).coerceIn(0f, 1f) },
                    color = StatusGreen,
                    trackColor = HairlineBorder,
                    strokeWidth = 4.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = "$btPct",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalWhite
                )
            }
        }
    }
}

@Composable
fun ExpandedRingerCard(mode: RingerModeState) {
    val (icon, tint) = when (mode) {
        RingerModeState.SILENT -> Icons.Rounded.VolumeOff to NothingRed
        RingerModeState.VIBRATE -> Icons.Rounded.Vibration to WarmAmber
        RingerModeState.NORMAL -> Icons.Rounded.VolumeUp to StatusGreen
    }
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(text = mode.label.uppercase(), style = MaterialTheme.typography.headlineMedium, color = SignalWhite)
            Text(text = "RINGER MODE", style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}

@Composable
fun ExpandedLiveActivityCard(live: LiveActivityInfo) {
    val context = LocalContext.current
    val accent = Color(live.accentColorArgb)
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (live.appIcon != null) {
            Image(
                bitmap = live.appIcon.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_app_icon),
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = Icons.Rounded.Timer, contentDescription = null, tint = accent)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "PINNED • ${live.category}",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            Text(
                text = live.title,
                style = MaterialTheme.typography.titleMedium,
                color = SignalWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (live.detail.isNotBlank()) {
                Text(
                    text = live.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = { IslandStateHub.openActiveApp(context, live.packageName) }) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = stringResource(R.string.cd_open_app),
                tint = SignalWhite,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun ExpandedQuickDockCard(config: IslandConfig, flashlightOn: Boolean) {
    val context = LocalContext.current
    val pm = context.packageManager

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QUICK LAUNCH & TORCH",
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryInk
            )
            IconButton(onClick = { IslandStateHub.expandOrCollapse(false) }) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_expanded),
                    tint = SecondaryInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flashlight shortcut
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = { IslandStateHub.toggleFlashlight?.invoke() },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (flashlightOn) SignalWhite else SurfaceHigh)
                        .testTag("pill_dock_torch")
                ) {
                    Icon(
                        imageVector = if (flashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = stringResource(R.string.cd_flashlight),
                        tint = if (flashlightOn) Color.Black else SignalWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text("TORCH", style = MaterialTheme.typography.labelSmall, color = SecondaryInk)
            }

            // User-selected favorite apps (up to 4)
            config.quickLaunchPackages.take(4).forEach { pkg ->
                val info = remember(pkg) {
                    runCatching {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        val label = pm.getApplicationLabel(ai).toString().take(6)
                        val icon = ColorExtractor.drawableToBitmap(pm.getApplicationIcon(pkg), 64)
                        label to icon
                    }.getOrNull()
                }
                if (info != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = { IslandStateHub.openActiveApp(context, pkg) }
                        ) {
                            if (info.second != null) {
                                Image(
                                    bitmap = info.second!!.asImageBitmap(),
                                    contentDescription = info.first,
                                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = info.first.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                            color = SecondaryInk,
                            maxLines = 1
                        )
                    }
                }
            }
            if (config.quickLaunchPackages.isEmpty()) {
                Text(
                    text = "Pin apps in Rules",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryInk
                )
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return String.format("%d:%02d", total / 60L, total % 60L)
}

private fun formatDuration(sec: Long): String =
    String.format("%02d:%02d", sec / 60L, sec % 60L)
