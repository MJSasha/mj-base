package dev.mjbase.ui

import android.animation.ValueAnimator
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Smooths changes in size for a loading region while respecting the system animation setting. */
fun Modifier.mjLoadingResize(): Modifier = if (ValueAnimator.areAnimatorsEnabled()) {
    animateContentSize(tween(240, easing = FastOutSlowInEasing))
} else this

/** Replaces a placeholder with the actual content in place and smooths the change in size. */
@Composable
fun MjLoadingLayout(
    loading: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxWidth().mjLoadingResize()) {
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
    MjSkeletonScope {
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
