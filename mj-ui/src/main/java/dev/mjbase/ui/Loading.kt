package dev.mjbase.ui

import android.animation.ValueAnimator
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val LocalSkeletonPulse = staticCompositionLocalOf<State<Float>?> { null }

/** Replaces a placeholder with the actual content in place and smooths the change in size. */
@Composable
fun MjLoadingLayout(
    loading: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val resize = if (ValueAnimator.areAnimatorsEnabled()) {
        Modifier.animateContentSize(tween(240, easing = FastOutSlowInEasing))
    } else Modifier
    Box(modifier.fillMaxWidth().then(resize)) {
        if (loading) placeholder() else content()
    }
}

/** Announces a single indeterminate progress state and shares one pulse with all blocks. */
@Composable
fun MjSkeleton(
    label: String,
    modifier: Modifier = Modifier,
    gap: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pulse = if (ValueAnimator.areAnimatorsEnabled()) {
        rememberInfiniteTransition(label = "Content loading").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = EaseInOutSine), RepeatMode.Reverse),
            label = "Placeholder pulse",
        )
    } else null

    CompositionLocalProvider(LocalSkeletonPulse provides pulse) {
        Column(
            modifier.fillMaxWidth().clearAndSetSemantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
            verticalArrangement = Arrangement.spacedBy(gap),
            content = content,
        )
    }
}

/** A decorative placeholder. The caller supplies its size and the shape of the eventual content. */
@Composable
fun MjSkeletonBlock(modifier: Modifier, shape: Shape = MaterialTheme.shapes.small) {
    val pulse = LocalSkeletonPulse.current
    val colors = MaterialTheme.colorScheme
    Box(modifier.clip(shape).drawBehind {
        drawRect(colors.surfaceContainerHighest)
        val intensity = pulse?.value ?: 0f
        if (intensity > 0f) drawRect(colors.onSurface, alpha = .08f * intensity)
    })
}
