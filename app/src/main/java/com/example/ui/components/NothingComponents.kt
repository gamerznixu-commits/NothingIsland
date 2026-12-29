package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedInk
import com.example.ui.theme.NothingRed
import com.example.ui.theme.SecondaryInk
import com.example.ui.theme.SignalWhite
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigh
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

@Composable
fun NothingSectionHeader(title: String, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(6.dp).clip(CircleShape).background(NothingRed)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = SecondaryInk
            )
        }
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MutedInk
            )
        }
    }
}

@Composable
fun NothingCard(
    modifier: Modifier = Modifier,
    borderColor: Color = HairlineBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun NothingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    accentColor: Color = NothingRed,
    steps: Int = 0,
    testTag: String = ""
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = SignalWhite)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = SignalWhite,
                activeTrackColor = accentColor,
                inactiveTrackColor = HairlineBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
        )
    }
}

@Composable
fun NothingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = SignalWhite)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SignalWhite,
                checkedTrackColor = NothingRed,
                uncheckedThumbColor = SecondaryInk,
                uncheckedTrackColor = SurfaceHigh,
                uncheckedBorderColor = HairlineBorder
            ),
            modifier = if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
fun StatusDot(granted: Boolean, size: Dp = 10.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (granted) StatusGreen else NothingRed)
    )
}

/**
 * Interactive HSV Color Wheel built natively with Compose Canvas + sweep/radial gradients.
 */
@Composable
fun HsvColorWheel(
    selectedColorArgb: Long,
    onColorChanged: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialHsv = remember(selectedColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(selectedColorArgb.toInt(), it) }
    }
    var hue by remember(selectedColorArgb) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(selectedColorArgb) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(selectedColorArgb) { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.4f)) }

    val wheelColors = remember {
        listOf(
            Color.Red,
            Color.Yellow,
            Color.Green,
            Color.Cyan,
            Color.Blue,
            Color.Magenta,
            Color.Red
        )
    }

    fun pickFromOffset(offset: Offset, width: Float, height: Float) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(cx, cy) - 6f
        val dx = offset.x - cx
        val dy = offset.y - cy
        val dist = hypot(dx, dy).coerceAtMost(radius)
        var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (angleDeg < 0f) angleDeg += 360f
        hue = angleDeg
        sat = (dist / radius).coerceIn(0f, 1f)
        val newArgb = AndroidColor.HSVToColor(255, floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
        onColorChanged(newArgb)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(188.dp)
                .pointerInput(value) {
                    detectTapGestures { offset ->
                        pickFromOffset(offset, size.width.toFloat(), size.height.toFloat())
                    }
                }
                .pointerInput(value) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        pickFromOffset(change.position, size.width.toFloat(), size.height.toFloat())
                    }
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val r = min(size.width, size.height) / 2f - 6f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.sweepGradient(wheelColors, center = center),
                    radius = r,
                    center = center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color.Transparent),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
                if (value < 0.99f) {
                    drawCircle(
                        color = Color.Black.copy(alpha = 1f - value),
                        radius = r,
                        center = center
                    )
                }
                drawCircle(
                    color = HairlineBorder,
                    radius = r,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                // Selector thumb
                val rad = hue * (PI / 180.0)
                val thumbX = center.x + (cos(rad) * sat * r).toFloat()
                val thumbY = center.y + (sin(rad) * sat * r).toFloat()
                drawCircle(
                    color = Color(selectedColorArgb),
                    radius = 10.dp.toPx(),
                    center = Offset(thumbX, thumbY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 10.dp.toPx(),
                    center = Offset(thumbX, thumbY),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        NothingSliderRow(
            label = "Brightness",
            valueText = "${(value * 100).toInt()}%",
            value = value,
            valueRange = 0.25f..1.0f,
            onValueChange = { v ->
                value = v
                val newArgb = AndroidColor.HSVToColor(255, floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
                onColorChanged(newArgb)
            },
            accentColor = Color(selectedColorArgb)
        )
    }
}

@Composable
fun ColorSwatchCircle(
    colorArgb: Long,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (selected) 34.dp else 28.dp)
                .clip(CircleShape)
                .background(Color(colorArgb))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) SignalWhite else HairlineBorder,
                    shape = CircleShape
                )
        )
    }
}
