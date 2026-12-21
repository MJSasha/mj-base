package dev.mjbase.ui

import android.animation.ValueAnimator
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import dev.mjbase.foundation.MjSkeletonMotion

private val LocalSkeletonPulse = staticCompositionLocalOf<State<Float>?> { null }

@Composable
private fun rememberSkeletonPulse(): State<Float> =
    rememberInfiniteTransition(label = "Content loading").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(MjSkeletonMotion.PERIOD_MS, easing = LinearEasing)),
        label = "Placeholder pulse",
    )

/** Uses one animation for all placeholder shapes in the loading region. */
@Composable
fun MjSkeletonScope(content: @Composable () -> Unit) {
    val pulse = if (ValueAnimator.areAnimatorsEnabled()) rememberSkeletonPulse() else null
    CompositionLocalProvider(LocalSkeletonPulse provides pulse, content = content)
}

/** Draws a non-interactive placeholder using the current Material theme. */
@Composable
fun MjSkeletonBlock(
    modifier: Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    highlight: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val pulse = LocalSkeletonPulse.current
    val base = if (highlight) colors.onSurface.copy(alpha = .13f) else colors.surfaceContainerHighest
    val strength = if (highlight) MjSkeletonMotion.HIGHLIGHT_ALPHA else MjSkeletonMotion.STANDARD_ALPHA
    Box(modifier.clip(shape).drawBehind {
        drawRect(base)
        val intensity = MjSkeletonMotion.intensity(pulse?.value ?: 0f)
        if (intensity > 0f) drawRect(colors.onSurface, alpha = strength * intensity)
    })
}
