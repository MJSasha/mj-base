package dev.mjbase.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/** Visual part of a switch. Its settings row owns the click target and switch semantics. */
@Composable
internal fun MjSwitchIndicator(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = SwitchDefaults.colors()
    val fraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "Settings switch",
    )
    Canvas(modifier.size(width = 52.dp, height = 32.dp)) {
        val progress = fraction
        val capRadius = size.height / 2
        drawRoundRect(
            color = lerp(colors.uncheckedTrackColor, colors.checkedTrackColor, progress),
            cornerRadius = CornerRadius(capRadius),
        )
        val borderWidth = 2.dp.toPx()
        val inset = borderWidth / 2
        drawRoundRect(
            color = lerp(colors.uncheckedBorderColor, colors.checkedBorderColor, progress),
            topLeft = Offset(inset, inset),
            size = Size(size.width - borderWidth, size.height - borderWidth),
            cornerRadius = CornerRadius(capRadius - inset),
            style = Stroke(borderWidth),
        )
        val position = if (layoutDirection == LayoutDirection.Ltr) progress else 1f - progress
        drawCircle(
            color = lerp(colors.uncheckedThumbColor, colors.checkedThumbColor, progress),
            radius = lerp(8.dp.toPx(), 12.dp.toPx(), progress),
            center = Offset(lerp(capRadius, size.width - capRadius, position), capRadius),
        )
    }
}
