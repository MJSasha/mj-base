package dev.mjbase.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp

/**
 * A phone and tablet shell for an edge-to-edge Activity. The app owns routes, Back and saved state.
 * Set [navigationVisible] to false on nested screens, and [swipeEnabled] to false behind dialogs.
 * [content] receives the full shell width before subtracting the rail and system insets.
 */
@Composable
fun MjAppScaffold(
    destinations: List<MjDestination>,
    active: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    navigationVisible: Boolean = true,
    swipeEnabled: Boolean = false,
    content: @Composable (windowWidth: Dp) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val windowWidth = maxWidth
        val compact = windowWidth < MjDefaults.compactWidth
        val showNavigation = navigationVisible && destinations.isNotEmpty()
        val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val canSwipe = compact && showNavigation && !imeVisible && swipeEnabled
        val motion = rememberMjNavigationMotion(active, canSwipe, onSelect)
        val swipe = if (canSwipe) {
            Modifier.mjDestinationSwipe(
                destinations.map { it.id }, active, LocalLayoutDirection.current,
                WindowInsets.systemGestures, motion.onSwipe,
            )
        } else Modifier
        val background = MaterialTheme.colorScheme.background

        Scaffold(
            containerColor = background,
            bottomBar = {
                if (compact) {
                    MjBottomNavigation(
                        destinations, active, motion.onSelect, swipeTarget = motion.swipeTarget,
                        visible = showNavigation && !imeVisible,
                    )
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
                if (!compact && showNavigation) {
                    NavigationRail(
                        Modifier.testTag("tablet-navigation"),
                        containerColor = background,
                        windowInsets = WindowInsets(0),
                    ) {
                        destinations.forEach { destination ->
                            NavigationRailItem(
                                selected = destination.id == active,
                                onClick = { motion.onSelect(destination.id) },
                                icon = { Icon(destination.icon, destination.label) },
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxSize().clipToBounds().then(swipe)) {
                    Box(Modifier.fillMaxSize().then(motion.contentModifier)) {
                        content(windowWidth)
                    }
                }
            }
        }
    }
}
