package dev.mjbase.sample

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.mjbase.ui.*
import dev.mjbase.ui.updates.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val coldWindow = mjColdStartupWindow(savedInstanceState != null)
        setContent {
            Sample(
                coldWindow,
                onBarsChanged = { dark ->
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                },
            )
        }
    }
}

private val sampleArtwork = MjStartupArtwork(
    R.drawable.startup_rear, R.drawable.startup_front, R.drawable.startup_brand,
    background = Color(0xFF1E222D), rearAccent = Color(0xFF13A9BB), frontAccent = Color(0xFF31F5C8),
)

@Composable
private fun Sample(coldWindow: State<Boolean>?, onBarsChanged: (Boolean) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(MjThemeMode.System) }
    var showSplash by remember { mutableStateOf(coldWindow != null) }
    var startupDark by remember { mutableStateOf(showSplash) }
    val systemDark = isSystemInDarkTheme()
    val dark = startupDark || mode == MjThemeMode.Dark || (mode == MjThemeMode.System && systemDark)
    SideEffect { onBarsChanged(dark) }
    MjTheme(mode) {
        Box(Modifier.fillMaxSize()) {
            Gallery(mode, onModeChanged = { mode = it }, onReplay = { showSplash = true })
            if (showSplash) {
                MjStartupBanner(
                    sampleArtwork, waiting = false, windowReady = coldWindow?.value ?: true,
                    onDarkBackdropChanged = { startupDark = it },
                    onFinished = { showSplash = false; startupDark = false },
                )
            }
        }
    }
}

@Composable
private fun Gallery(mode: MjThemeMode, onModeChanged: (MjThemeMode) -> Unit, onReplay: () -> Unit) {
    val destinations = listOf(
        MjDestination("components", stringResource(R.string.components), Icons.Outlined.Widgets),
        MjDestination("layout", stringResource(R.string.layout), Icons.AutoMirrored.Outlined.ViewQuilt),
        MjDestination("appearance", stringResource(R.string.appearance), Icons.Outlined.Palette),
    )
    var active by rememberSaveable { mutableStateOf(destinations.first().id) }
    var modalOpen by rememberSaveable { mutableStateOf(false) }
    var updatesOpen by rememberSaveable { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()
    val updates = remember(updateScope) { SampleUpdates(updateScope) }
    BackHandler(updatesOpen) { updatesOpen = false }
    val screenState = rememberSaveableStateHolder()
    val layoutDirection = LocalLayoutDirection.current
    val gestures = WindowInsets.systemGestures
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    MjUpdateHost(updates, safeHome = false) { updateInput ->
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().then(updateInput)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val compact = maxWidth < MjDefaults.compactWidth
                val twoColumns = maxWidth >= MjDefaults.expandedWidth && LocalDensity.current.fontScale < 1.6f
                val swipeEnabled = compact && !modalOpen && !imeVisible && !updatesOpen
                val motion = rememberMjNavigationMotion(active, swipeEnabled) { active = it }
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (compact) MjBottomNavigation(
                            destinations, active, motion.onSelect, swipeTarget = motion.swipeTarget,
                            visible = !imeVisible && !updatesOpen,
                        )
                    },
                ) { padding ->
                    val swipe = if (swipeEnabled) {
                        Modifier.mjDestinationSwipe(destinations.map { it.id }, active, layoutDirection, gestures, motion.onSwipe)
                    } else Modifier
                    Row(
                        Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding().then(swipe),
                    ) {
                        if (!compact && !updatesOpen) {
                            NavigationRail(
                                Modifier.testTag("tablet-navigation"),
                                containerColor = MaterialTheme.colorScheme.background,
                                windowInsets = WindowInsets(0),
                            ) {
                                destinations.forEach { page ->
                                    NavigationRailItem(
                                        selected = page.id == active,
                                        onClick = { active = page.id },
                                        icon = { Icon(page.icon, page.label) },
                                    )
                                }
                            }
                        }
                        MjBoundedPane(
                            Modifier.weight(1f),
                            maxWidth = if (active == "components" && twoColumns) {
                                MjDefaults.expandedWidth
                            } else MjDefaults.screenWidth,
                        ) {
                            screenState.SaveableStateProvider(active) {
                                Column(
                                    Modifier.fillMaxWidth().then(motion.contentModifier)
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = if (compact) 20.dp else 32.dp)
                                        .padding(top = 16.dp, bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(24.dp),
                                ) {
                                    MjWordmark(" Base")
                                    if (updatesOpen) {
                                        TextButton({ updatesOpen = false }) { Text(stringResource(R.string.back_to_settings)) }
                                    }
                                    Text(
                                        if (updatesOpen) stringResource(dev.mjbase.ui.R.string.mj_updates)
                                        else destinations.first { it.id == active }.label,
                                        Modifier.semantics { heading() },
                                        style = MaterialTheme.typography.headlineLarge,
                                    )
                                    if (updatesOpen) MjUpdatesScreen(updates)
                                    else when (active) {
                                        "components" -> ComponentsScreen(twoColumns, { modalOpen = true }, { keyboard?.hide() })
                                        "layout" -> LayoutScreen()
                                        else -> AppearanceScreen(mode, onModeChanged, onReplay, updates) { updatesOpen = true }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (modalOpen) {
        AlertDialog(
            onDismissRequest = { modalOpen = false },
            title = { Text(stringResource(R.string.dialog_title)) },
            text = { Text(stringResource(R.string.dialog_body)) },
            confirmButton = { TextButton({ modalOpen = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun ComponentsScreen(twoColumns: Boolean, showDialog: () -> Unit, hideKeyboard: () -> Unit) {
    if (twoColumns) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            ActionExamples(showDialog, Modifier.weight(1f))
            FieldExamples(hideKeyboard, Modifier.weight(1f))
        }
    } else {
        ActionExamples(showDialog)
        FieldExamples(hideKeyboard)
    }
}

@Composable
private fun ActionExamples(showDialog: () -> Unit, modifier: Modifier = Modifier) {
    var actionState by rememberSaveable { mutableIntStateOf(R.string.ready) }
    LaunchedEffect(actionState) {
        if (actionState == R.string.running) {
            delay(950)
            actionState = R.string.completed
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MjSectionTitle(stringResource(R.string.controls))
        Text(stringResource(R.string.controls_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        MjBadge(
            stringResource(actionState),
            tone = if (actionState == R.string.completed) MjBadgeTone.Accent else MjBadgeTone.Neutral,
        )
        MjAction(
            stringResource(R.string.primary_action), { actionState = R.string.running },
            loading = actionState == R.string.running, icon = Icons.Outlined.PlayArrow,
        )
        MjAction(stringResource(R.string.secondary_action), showDialog, secondary = true)
    }
}

@Composable
private fun FieldExamples(hideKeyboard: () -> Unit, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var validated by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MjSectionTitle(stringResource(R.string.filters))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MjChip(stringResource(R.string.filter_all), !selected, { selected = false })
            MjChip(stringResource(R.string.filter_selected), selected, { selected = true })
        }
        MjField(
            name, { name = it }, stringResource(R.string.name), Modifier.fillMaxWidth(),
            error = if (validated && name.isBlank()) stringResource(R.string.name_error) else null,
        )
        MjAction(stringResource(R.string.validate), { validated = true; hideKeyboard() }, secondary = true)
    }
}

@Composable
private fun LayoutScreen() {
    var selected by rememberSaveable { mutableStateOf(false) }
    Text(stringResource(R.string.layouts_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MjSectionTitle(stringResource(R.string.task_pane))
        MjCard({ selected = !selected }, Modifier.fillMaxWidth(), selected) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null)
                Text(stringResource(if (selected) R.string.card_selected else R.string.select_card))
            }
        }
    }
}

@Composable
private fun AppearanceScreen(
    mode: MjThemeMode,
    onModeChanged: (MjThemeMode) -> Unit,
    onReplay: () -> Unit,
    updates: MjUpdateSession,
    onOpenUpdates: () -> Unit,
) {
    var notifications by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MjSectionTitle(stringResource(R.string.theme_mode))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                MjThemeMode.System to R.string.system,
                MjThemeMode.Light to R.string.light,
                MjThemeMode.Dark to R.string.dark,
            ).forEach { (choice, label) ->
                MjChip(stringResource(label), mode == choice, { onModeChanged(choice) })
            }
        }
        MjPreferenceCard(stringResource(R.string.appearance), Icons.Outlined.Palette) {
            MjPreferenceToggle(
                stringResource(R.string.notifications), notifications, { notifications = it },
                value = stringResource(R.string.notifications_hint), icon = Icons.Outlined.Notifications,
            )
            MjPreferenceDivider()
            MjPreferenceLink(
                stringResource(R.string.animation), stringResource(R.string.animation_hint),
                Icons.Outlined.PlayCircleOutline, onReplay,
            )
        }
        MjPreferenceCard(stringResource(R.string.application), Icons.Outlined.Info) {
            MjUpdatesPreferenceLink(updates, onOpenUpdates)
        }
        MjPreferenceCard(stringResource(R.string.loading_preview), Icons.Outlined.HourglassEmpty) {
            MjSkeletonScope {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MjSkeletonBlock(Modifier.fillMaxWidth(.68f).height(14.dp), highlight = true)
                    MjSkeletonBlock(Modifier.fillMaxWidth().height(56.dp))
                }
            }
        }
    }
}
