package com.example.ui.overlay

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.EdgeLightMode
import com.example.data.EdgeLightTrigger
import com.example.data.IslandConfig
import kotlin.math.min

/**
 * Draws a luminous animated light trail traveling around the exact rounded-capsule
 * perimeter using native PathMeasure + BlurMaskFilter for hardware-accelerated OLED glow.
 */
@Composable
fun EdgeLightCanvas(
    config: IslandConfig,
    cornerRadius: Dp,
    trigger: EdgeLightTrigger,
    modifier: Modifier = Modifier,
    alwaysAnimate: Boolean = false,
    insetPadding: Dp = 0.dp
) {
    if (!config.edgeLightEnabled && !alwaysAnimate) return

    val oneShotProgress = remember { Animatable(0f) }
    val oneShotAlpha = remember { Animatable(0f) }

    LaunchedEffect(trigger.id) {
        if (trigger.id == 0L || alwaysAnimate) return@LaunchedEffect
        val singleLapMs = (config.edgeDurationMs / config.edgeSpeed.coerceIn(0.4f, 2.5f))
            .toInt()
            .coerceIn(600, 6000)
        val repeats = config.edgeRepeatCount.coerceIn(1, 6)
        oneShotAlpha.snapTo(1f)
        oneShotProgress.snapTo(0f)
        for (i in 0 until repeats) {
            oneShotProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = singleLapMs, easing = LinearEasing)
            )
            if (i < repeats - 1) oneShotProgress.snapTo(0f)
        }
        oneShotAlpha.animateTo(0f, animationSpec = tween(380))
    }

    val infinite = rememberInfiniteTransition(label = "edge_light_preview")
    val previewLapMs = (config.edgeDurationMs / config.edgeSpeed.coerceIn(0.4f, 2.5f))
        .toInt()
        .coerceIn(600, 6000)
    val continuousProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = previewLapMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "edge_phase"
    )

    val phase = if (alwaysAnimate) continuousProgress else oneShotProgress.value
    val alphaFactor = if (alwaysAnimate) 1f else oneShotAlpha.value
    if (alphaFactor <= 0.01f) return

    val glowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    val corePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    val fullPath = remember { Path() }
    val segmentPath = remember { Path() }
    val rectF = remember { RectF() }
    val pathMeasure = remember { PathMeasure() }

    val primaryColor = remember(
        config.edgeLightMode,
        config.solidColorArgb,
        config.gradientStartArgb,
        trigger.appColorArgb
    ) {
        when (config.edgeLightMode) {
            EdgeLightMode.SOLID -> Color(config.solidColorArgb)
            EdgeLightMode.GRADIENT -> Color(config.gradientStartArgb)
            EdgeLightMode.AUTO_APP_COLOR,
            EdgeLightMode.PER_APP_OVERRIDE -> Color(trigger.appColorArgb ?: config.solidColorArgb)
            EdgeLightMode.RAINBOW -> Color(0xFFD71921)
        }
    }
    val secondaryColor = remember(config.gradientEndArgb) { Color(config.gradientEndArgb) }

    val rainbowStops = remember {
        listOf(
            Color(0xFFD71921),
            Color(0xFFFF8A00),
            Color(0xFFFFD166),
            Color(0xFF2EE57D),
            Color(0xFF00E5FF),
            Color(0xFF2B7CFF),
            Color(0xFFA855F7),
            Color(0xFFD71921)
        )
    }

    Canvas(modifier = modifier) {
        val insetPx = insetPadding.toPx()
        val strokePx = config.edgeStrokeWidthDp.dp.toPx().coerceAtLeast(1.5f)
        val blurPx = config.edgeGlowBlurDp.dp.toPx().coerceAtLeast(0.5f)

        val left = insetPx
        val top = insetPx
        val right = (size.width - insetPx).coerceAtLeast(left + 2f)
        val bottom = (size.height - insetPx).coerceAtLeast(top + 2f)
        val w = right - left
        val h = bottom - top
        val r = min(cornerRadius.toPx(), min(w, h) / 2f)

        rectF.set(left, top, right, bottom)
        fullPath.reset()
        fullPath.addRoundRect(rectF, r, r, Path.Direction.CW)
        pathMeasure.setPath(fullPath, true)
        val totalLen = pathMeasure.length
        if (totalLen <= 0f) return@Canvas

        glowPaint.strokeWidth = strokePx * 1.9f
        glowPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        corePaint.strokeWidth = strokePx
        corePaint.maskFilter = null

        val trailLengthFraction = when (config.edgeLightMode) {
            EdgeLightMode.RAINBOW -> 1.0f
            else -> 0.42f
        }
        val sliceCount = 24
        val trailLen = totalLen * trailLengthFraction
        val headDist = phase * totalLen

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas

            // Subtle ambient rim when previewing or glowing
            if (config.edgeLightMode == EdgeLightMode.RAINBOW) {
                for (i in 0 until sliceCount) {
                    val f0 = i.toFloat() / sliceCount
                    val f1 = (i + 1).toFloat() / sliceCount
                    val colorPhase = ((f0 + phase) % 1f) * (rainbowStops.size - 1)
                    val idx = colorPhase.toInt().coerceIn(0, rainbowStops.size - 2)
                    val localT = colorPhase - idx
                    val c = lerp(rainbowStops[idx], rainbowStops[idx + 1], localT)
                        .copy(alpha = alphaFactor)
                    extractWrappedSegment(pathMeasure, totalLen, f0 * totalLen, f1 * totalLen, segmentPath)
                    glowPaint.color = c.copy(alpha = alphaFactor * 0.65f).toArgb()
                    corePaint.color = c.toArgb()
                    native.drawPath(segmentPath, glowPaint)
                    native.drawPath(segmentPath, corePaint)
                }
            } else {
                // Dual symmetric comet trails orbiting the pill edge for balanced Nothing aesthetics
                val cometOffsets = listOf(0f, totalLen * 0.5f)
                for (offset in cometOffsets) {
                    for (i in 0 until sliceCount) {
                        val t0 = i.toFloat() / sliceCount
                        val t1 = (i + 1).toFloat() / sliceCount
                        val segColor = when (config.edgeLightMode) {
                            EdgeLightMode.GRADIENT -> lerp(secondaryColor, primaryColor, t1)
                            else -> primaryColor
                        }
                        val segAlpha = (t1 * t1) * alphaFactor
                        val dStart = headDist + offset - trailLen * (1f - t0)
                        val dEnd = headDist + offset - trailLen * (1f - t1)

                        extractWrappedSegment(pathMeasure, totalLen, dStart, dEnd, segmentPath)
                        glowPaint.color = segColor.copy(alpha = segAlpha * 0.85f).toArgb()
                        corePaint.color = lerp(segColor, Color.White, (t1 * 0.35f))
                            .copy(alpha = segAlpha)
                            .toArgb()
                        native.drawPath(segmentPath, glowPaint)
                        native.drawPath(segmentPath, corePaint)
                    }
                }
            }
        }
    }
}

private fun extractWrappedSegment(
    measure: PathMeasure,
    totalLen: Float,
    rawStart: Float,
    rawEnd: Float,
    out: Path
) {
    out.reset()
    val start = ((rawStart % totalLen) + totalLen) % totalLen
    val end = ((rawEnd % totalLen) + totalLen) % totalLen
    if (start <= end) {
        measure.getSegment(start, end, out, true)
    } else {
        measure.getSegment(start, totalLen, out, true)
        measure.getSegment(0f, end, out, true)
    }
}
