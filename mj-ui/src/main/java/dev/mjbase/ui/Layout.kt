package dev.mjbase.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Limit a task pane inside its parent. Use the whole window for layout decisions independently. */
@Composable
fun MjBoundedPane(
    modifier: Modifier = Modifier,
    maxWidth: Dp = MjDefaults.screenWidth,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth()) { content() }
    }
}

@Composable
fun Modifier.mjScreenEntrance(contentKey: Any?, offset: Dp = 8.dp): Modifier {
    if (!ValueAnimator.areAnimatorsEnabled()) return this
    val progress = remember(contentKey) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(220, easing = LinearOutSlowInEasing)) }
    return graphicsLayer {
        alpha = .82f + .18f * progress.value
        translationY = offset.toPx() * (1f - progress.value)
    }
}
