package dev.mjbase.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp

private val LocalSkeletonSweep = staticCompositionLocalOf<State<Float>?> { null }

@Composable
private fun rememberSkeletonSweep(): State<Float> =
    rememberInfiniteTransition(label = "Content loading").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1550, easing = LinearEasing)),
        label = "Placeholder highlight",
    )

/** Uses one animation for all placeholder shapes in the loading region. */
@Composable
fun MjSkeletonScope(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSkeletonSweep provides rememberSkeletonSweep(), content = content)
}

/** Draws a non-interactive placeholder using the current Material theme. */
@Composable
fun MjSkeletonBlock(
    modifier: Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    highlight: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val sweep = LocalSkeletonSweep.current
    val base = if (highlight) colors.onSurface.copy(alpha = .13f) else colors.surfaceContainerHighest
    val sweepColor = colors.onSurface.copy(alpha = .23f)
    Box(modifier.clip(shape).drawWithCache {
        val bandWidth = (size.width * .72f).coerceAtLeast(1f)
        val brush = Brush.horizontalGradient(
            listOf(Color.Transparent, sweepColor, Color.Transparent),
            endX = bandWidth,
        )
        onDrawBehind {
            drawRect(base)
            if (sweep != null) clipRect {
                val x = (size.width + bandWidth) * sweep.value - bandWidth
                translate(left = x) { drawRect(brush, size = Size(bandWidth, size.height)) }
            }
        }
    })
}
