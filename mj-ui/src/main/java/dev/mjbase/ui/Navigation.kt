package dev.mjbase.ui

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.mjbase.foundation.MjDimensions
import kotlin.math.abs
import kotlin.math.roundToInt

data class MjDestination(val id: String, val label: String, val icon: ImageVector)

data class MjDestinationSwipe(val destination: String, val direction: Int)

/**
 * Opt in on a compact root screen. Omit from detail screens, modals and while IME is open.
 * System Back edges and scrollable children have priority.
 */
@Composable
fun Modifier.mjDestinationSwipe(
    destinationIds: List<String>,
    activeDestination: String,
    direction: LayoutDirection,
    systemGestures: WindowInsets,
    onSwipe: (MjDestinationSwipe) -> Unit,
): Modifier {
    val handleSwipe by rememberUpdatedState(onSwipe)
    return pointerInput(destinationIds, activeDestination, direction, systemGestures) {
        val index = destinationIds.indexOf(activeDestination)
        if (index < 0) return@pointerInput
        val forward = if (direction == LayoutDirection.Ltr) -1 else 1
        val minDistance = maxOf(56.dp.toPx(), viewConfiguration.touchSlop)
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.type != PointerType.Touch || down.position.x < systemGestures.getLeft(this@pointerInput, direction) ||
                down.position.x >= size.width - systemGestures.getRight(this@pointerInput, direction)
            ) return@awaitEachGesture

            var step = 0
            while (true) {
                // At the Main pass, scrollable children have already seen the move.
                val change = awaitPointerEvent().changes.singleOrNull() ?: break
                if (change.id != down.id || change.isConsumed) break
                val displacement = change.position - down.position
                if (!change.pressed) {
                    if (step != 0 && displacement.x * step * forward >= minDistance) {
                        handleSwipe(MjDestinationSwipe(destinationIds[index + step], step * forward))
                    }
                    break
                }
                if (step == 0) {
                    if (displacement.getDistance() < viewConfiguration.touchSlop) continue
                    if (abs(displacement.y) >= abs(displacement.x)) break
                    step = if (displacement.x * forward > 0) 1 else -1
                    if (index + step !in destinationIds.indices) break
                }
                change.consume()
            }
        }
    }
}

/** The route is owned by the app. Connect the three handlers to one active destination. */
class MjNavigationMotion internal constructor(
    val swipeTarget: String?,
    val contentModifier: Modifier,
    val onSwipe: (MjDestinationSwipe) -> Unit,
    val onSelect: (String) -> Unit,
)

@Composable
fun rememberMjNavigationMotion(
    active: String,
    swipeEnabled: Boolean,
    onSelect: (String) -> Unit,
): MjNavigationMotion {
    val select by rememberUpdatedState(onSelect)
    var pending by remember(active, swipeEnabled) { mutableStateOf<MjDestinationSwipe?>(null) }
    var arrival by remember { mutableStateOf<MjDestinationSwipe?>(null) }
    val entry = remember(active) { arrival?.takeIf { it.destination == active } }
    val offset = remember(active) { Animatable(-(entry?.direction ?: 0) * .26f) }
    LaunchedEffect(offset, pending) {
        val swipe = pending
        arrival = null
        if (swipe == null) {
            if (offset.value != 0f) offset.animateTo(0f, tween(180, easing = LinearOutSlowInEasing))
        } else {
            offset.animateTo(swipe.direction * .18f, tween(90, easing = FastOutLinearInEasing))
            arrival = swipe
            select(swipe.destination)
        }
    }
    val motion = if (entry != null || pending != null) Modifier.graphicsLayer {
        translationX = offset.value * size.width
        alpha = 1f - abs(offset.value)
    } else Modifier.mjScreenEntrance(active)

    return MjNavigationMotion(
        swipeTarget = pending?.destination,
        contentModifier = motion,
        onSwipe = { swipe ->
            if (swipeEnabled) {
                if (ValueAnimator.areAnimatorsEnabled()) pending = swipe else select(swipe.destination)
            }
        },
        onSelect = { destination ->
            pending = null
            arrival = null
            select(destination)
        },
    )
}

@Composable
fun MjBottomNavigation(
    destinations: List<MjDestination>,
    active: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    swipeTarget: String? = null,
    enabled: Boolean = true,
    visible: Boolean = true,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(180)) + expandVertically(tween(240)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(200)),
    ) {
        MjNavigationBar(destinations, active, onSelect, Modifier, swipeTarget, enabled && visible)
    }
}

@Composable
private fun MjNavigationBar(
    destinations: List<MjDestination>,
    active: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    swipeTarget: String? = null,
    enabled: Boolean = true,
) {
    if (destinations.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val target = destinations.indexOfFirst { it.id == (swipeTarget ?: active) }.coerceAtLeast(0).toFloat()
    val leading = animateFloatAsState(target, tween(230, easing = LinearOutSlowInEasing), label = "Navigation leading edge")
    val trailing = animateFloatAsState(target, tween(295, delayMillis = 24, easing = LinearOutSlowInEasing), label = "Navigation trailing edge")

    val shape = RoundedCornerShape(22.dp)
    val insets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
        .union(WindowInsets(bottom = 8.dp))
    BoxWithConstraints(
        modifier.fillMaxWidth().windowInsetsPadding(insets).padding(horizontal = 8.dp)
            .height(MjDimensions.BOTTOM_NAVIGATION_HEIGHT_DP.dp)
            .border(1.dp, colors.outline.copy(alpha = .35f), shape)
            .clip(shape).background(colors.surface).testTag("bottom-navigation"),
        contentAlignment = Alignment.CenterStart,
    ) {
        val slotWidth = maxWidth / destinations.size
        val pillWidth = minOf(60.dp, slotWidth)
        Box(
            Modifier.offset {
                val center = (leading.value + trailing.value) / 2f
                IntOffset((slotWidth.toPx() * (center + .5f) - pillWidth.toPx() / 2f).roundToInt(), 0)
            }.size(pillWidth, 32.dp).drawWithCache {
                val shape = Path()
                val radius = minOf(size.width, size.height) / 2f
                val stretchLimit = minOf(36.dp.toPx(), size.width * .6f)
                val slot = slotWidth.toPx()
                onDrawBehind {
                    val separation = (leading.value - trailing.value) * slot
                    val stretch = abs(separation).coerceAtMost(stretchLimit)
                    if (stretch < .5f) {
                        drawRoundRect(colors.primaryContainer, cornerRadius = CornerRadius(radius))
                    } else {
                        val deformation = stretch / stretchLimit
                        val tailRadius = radius * (1f - .36f * deformation)
                        val waistRadius = radius * (1f - .58f * deformation)
                        val tail = -stretch / 2f
                        val nose = size.width + stretch / 2f
                        val tailCenter = tail + tailRadius
                        val noseCenter = nose - radius
                        val waist = tailCenter + (noseCenter - tailCenter) * .45f
                        val y = center.y
                        shape.reset()
                        shape.arcTo(Rect(tail, y - tailRadius, tailCenter + tailRadius, y + tailRadius), 90f, 180f, true)
                        shape.cubicTo(waist, y - tailRadius, waist, y - waistRadius, noseCenter, y - radius)
                        shape.arcTo(Rect(noseCenter - radius, y - radius, nose, y + radius), -90f, 180f, false)
                        shape.cubicTo(waist, y + waistRadius, waist, y + tailRadius, tailCenter, y + tailRadius)
                        shape.close()
                        val towardsRight = (separation > 0f) == (layoutDirection == LayoutDirection.Ltr)
                        scale(if (towardsRight) 1f else -1f, 1f) {
                            drawPath(shape, colors.primaryContainer)
                        }
                    }
                }
            }.testTag("bottom-navigation-indicator"),
        )
        Row(Modifier.fillMaxSize().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            destinations.forEach { destination ->
                val selected = destination.id == active
                val tint by animateColorAsState(
                    if (selected) colors.primary else colors.onSurfaceVariant,
                    tween(150), label = "Navigation icon",
                )
                NavigationBarItem(
                    selected = selected, enabled = enabled, onClick = { onSelect(destination.id) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                    icon = { Icon(destination.icon, destination.label, Modifier.size(24.dp), tint = tint) },
                )
            }
        }
    }
}
