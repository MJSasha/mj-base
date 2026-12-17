package dev.mjbase.ui.updates

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mjbase.ui.MjAction
import dev.mjbase.ui.MjBoundedPane
import dev.mjbase.ui.MjPreferenceLink
import dev.mjbase.ui.MjSettingsGroup
import dev.mjbase.ui.MjSettingsRow
import dev.mjbase.ui.MjToggle
import dev.mjbase.ui.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class SettingsDownload(
    val session: MjUpdateSession,
    val releaseCode: Long?,
    val onStart: (Long) -> Unit,
)

private val LocalSettingsDownload = compositionLocalOf<SettingsDownload?> { null }

@Composable
fun MjUpdatesRow(session: MjUpdateSession, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    MjSettingsGroup(modifier) {
        MjSettingsRow(stringResource(R.string.mj_updates), onOpen, description = updateRowDetail(session),
            icon = Icons.Outlined.SystemUpdate)
    }
}

/** An updates link for use inside a Reader-style settings card. */
@Composable
fun MjUpdatesPreferenceLink(session: MjUpdateSession, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    MjPreferenceLink(stringResource(R.string.mj_updates), updateRowDetail(session), Icons.Outlined.SystemUpdate,
        onOpen, modifier)
}

@Composable
private fun updateRowDetail(session: MjUpdateSession): String {
    val state by session.state.collectAsStateWithLifecycle()
    return state.release?.let { stringResource(R.string.mj_update_version_available, it.name, it.code) }
        ?: stringResource(R.string.mj_update_build, session.installedVersion, session.installedCode)
}

/** Mobile Watch layout. The host app still owns navigation and system Back. */
@Composable
fun MjUpdatesPage(
    session: MjUpdateSession,
    onBack: () -> Unit,
    backLabel: String,
    modifier: Modifier = Modifier,
) {
    UpdatesPageLayout(onBack, backLabel, modifier) { MjUpdatesScreen(session, it) }
}

/** Values displayed by the shared page when the app already owns its update engine. */
data class MjUpdatesOverview(
    val installedVersion: String,
    val installedCode: Long,
    val release: MjRelease?,
    val automatic: Boolean,
    val backgroundEnabled: Boolean,
    val releasesUrl: String?,
)

@Composable
fun MjUpdatesPage(
    overview: MjUpdatesOverview,
    onBack: () -> Unit,
    backLabel: String,
    onAutomaticChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    notificationAction: @Composable (Modifier) -> Unit = {},
    actions: @Composable ColumnScope.(Modifier) -> Unit,
) {
    UpdatesPageLayout(onBack, backLabel, modifier) {
        UpdatesOverview(overview, onAutomaticChange, it, notificationAction, actions)
    }
}

@Composable
private fun UpdatesPageLayout(
    onBack: () -> Unit,
    backLabel: String,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconButton(onBack, Modifier.background(colors.surface, CircleShape)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, backLabel)
            }
            Text(
                stringResource(R.string.mj_updates),
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        MjBoundedPane(Modifier.weight(1f).padding(horizontal = 20.dp)) {
            content(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp))
        }
    }
}

/** Updates content for an app that supplies its own settings page layout. */
@Composable
fun MjUpdatesScreen(session: MjUpdateSession, modifier: Modifier = Modifier) {
    val state by session.state.collectAsStateWithLifecycle()
    val release = state.release
    val settingsDownload = LocalSettingsDownload.current?.takeIf { it.session === session }
    val colors = MaterialTheme.colorScheme
    UpdatesOverview(
        MjUpdatesOverview(session.installedVersion, session.installedCode, release, state.automatic,
            session.backgroundEnabled, session.releasesUrl),
        session::setAutomatic,
        modifier,
        notificationAction = { NotificationPermission(session.notificationChannel, it) },
    ) { width ->
        when {
            state.checking -> MjAction(stringResource(R.string.mj_update_checking), {}, width, loading = true)
            release == null -> MjAction(stringResource(R.string.mj_update_check), session::check, width)
            state.downloading -> {
                UpdateProgress(release, state.downloaded)
                TextButton(session::cancelDownload, width) {
                    Text(stringResource(R.string.mj_update_cancel))
                }
            }
            state.ready -> {
                Text(
                    stringResource(R.string.mj_update_ready_body, release.name),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                )
                InstallAction(
                    session, width,
                    autoInstall = state.promptInstall && settingsDownload?.releaseCode == release.code,
                    onOpened = session::dismissInstall,
                )
            }
            else -> MjAction(
                stringResource(R.string.mj_update_action),
                {
                    settingsDownload?.onStart?.invoke(release.code)
                    session.download()
                },
                width,
            )
        }
        if (release != null && !state.checking && !state.downloading) {
            Text(
                stringResource(R.string.mj_update_android_confirmation),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            )
        }
        state.message?.let {
            Text(
                stringResource(it.textRes()), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpdatesOverview(
    overview: MjUpdatesOverview,
    onAutomaticChange: (Boolean) -> Unit,
    modifier: Modifier,
    notificationAction: @Composable (Modifier) -> Unit,
    actions: @Composable ColumnScope.(Modifier) -> Unit,
) {
    val context = LocalContext.current
    val release = overview.release
    var browserError by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MjSettingsGroup {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(
                        Modifier.size(56.dp).background(colors.primaryContainer, MaterialTheme.shapes.medium),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.SystemUpdate, null, Modifier.size(28.dp), tint = colors.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(if (release == null) R.string.mj_update_installed else R.string.mj_update_available),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (release != null) {
                            Text(
                                stringResource(R.string.mj_update_release_size, release.name, release.code, sizeMiB(release.bytes)),
                                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                            )
                        }
                        Text(
                            stringResource(
                                if (release == null) R.string.mj_update_build else R.string.mj_update_installed_build,
                                overview.installedVersion, overview.installedCode,
                            ),
                            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                        )
                    }
                }

                actions(Modifier.fillMaxWidth())
            }
        }
        MjSettingsGroup {
            MjToggle(
                stringResource(R.string.mj_update_automatic), overview.automatic, onAutomaticChange,
                description = stringResource(if (overview.backgroundEnabled) R.string.mj_update_background else R.string.mj_update_on_open),
            )
            if (overview.automatic && overview.backgroundEnabled) {
                notificationAction(Modifier.padding(horizontal = 16.dp).fillMaxWidth())
            }
        }
        overview.releasesUrl?.let { releases ->
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outline.copy(alpha = .18f))
            Surface(
                onClick = {
                    browserError = try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releases)))
                        false
                    } catch (_: ActivityNotFoundException) { true }
                },
                modifier = Modifier.fillMaxWidth(),
                color = Color.Transparent,
                contentColor = colors.onSurfaceVariant,
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.mj_update_releases), Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null)
                }
            }
        }
        if (browserError) Text(stringResource(R.string.mj_update_no_browser), color = colors.error)
    }
}

/**
 * Mount once above navigation. Apply the supplied modifier to the app's root.
 * safeHome is true only after startup, on a root screen without IME, playback or competing overlays.
 */
@Composable
fun MjUpdateHost(session: MjUpdateSession, safeHome: Boolean, content: @Composable (Modifier) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val stage by lifecycle.currentStateFlow.collectAsState()
    val state by session.state.collectAsStateWithLifecycle()
    val focused = LocalWindowInfo.current.isWindowFocused
    var offered by rememberSaveable { mutableStateOf<Long?>(null) }
    var downloadError by rememberSaveable { mutableStateOf(false) }
    var settingsReleaseCode by rememberSaveable(session) { mutableStateOf<Long?>(null) }
    var interacting by remember { mutableStateOf(false) }
    var keyDown by remember { mutableStateOf(false) }
    var lastInput by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycle, session) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) session.onResume() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val release = state.release
    val updateActive = release != null && (state.downloading || state.ready && state.promptInstall)
    val startedInSettings = release != null && settingsReleaseCode == release.code
    LaunchedEffect(state.message, startedInSettings) {
        downloadError = !startedInSettings && state.message == MjUpdateMessage.DownloadFailed
    }
    val eligible = safeHome && focused && stage == Lifecycle.State.RESUMED && state.automatic &&
        release != null && !state.checking && !updateActive && !interacting && !keyDown
    LaunchedEffect(focused, safeHome) {
        if (!focused || !safeHome) {
            interacting = false
            keyDown = false
        }
    }
    LaunchedEffect(safeHome, release?.code, state.automatic, updateActive) {
        if (!safeHome || offered != release?.code || !state.automatic || updateActive) offered = null
    }
    LaunchedEffect(eligible, lastInput, release?.code) {
        if (eligible && offered == null) {
            delay(3_000)
            if (session.claimOffer(release.code)) offered = release.code
        }
    }

    val input = if (safeHome && state.automatic) Modifier.onPreviewKeyEvent {
        keyDown = it.type == KeyEventType.KeyDown
        lastInput++
        false
    }.pointerInput(session) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.any { it.pressed }
                if (pressed || interacting || event.type == PointerEventType.Scroll) lastInput++
                interacting = pressed
            }
        }
    } else Modifier
    val settingsDownload = remember(session, settingsReleaseCode) {
        SettingsDownload(session, settingsReleaseCode) { code ->
            settingsReleaseCode = code
            offered = null
            downloadError = false
        }
    }
    CompositionLocalProvider(LocalSettingsDownload provides settingsDownload) { content(input) }
    if (release == null) return
    if (updateActive) {
        if (!startedInSettings) UpdateDialog(session, state, release)
    } else if (downloadError && !startedInSettings) {
        AlertDialog(
            onDismissRequest = { downloadError = false },
            title = { Text(stringResource(R.string.mj_update_failed_title)) },
            text = { Text(stringResource(R.string.mj_update_download_failed)) },
            confirmButton = { TextButton({ downloadError = false; session.download() }) { Text(stringResource(R.string.mj_update_retry)) } },
            dismissButton = { TextButton({ downloadError = false }) { Text(stringResource(R.string.mj_update_later)) } },
        )
    } else if (safeHome && offered == release.code) {
        AlertDialog(
            onDismissRequest = { offered = null },
            title = { Text(stringResource(R.string.mj_update_available)) },
            text = { Text(stringResource(R.string.mj_update_offer, release.name)) },
            confirmButton = {
                if (state.ready) InstallAction(session, onOpened = { offered = null })
                else MjAction(stringResource(R.string.mj_update_action), {
                    offered = null
                    settingsReleaseCode = null
                    session.download()
                })
            },
            dismissButton = { TextButton({ offered = null }) { Text(stringResource(R.string.mj_update_later)) } },
        )
    }
}

@Composable
private fun UpdateDialog(session: MjUpdateSession, state: MjUpdateState, release: MjRelease) {
    val ready = state.ready && !state.downloading
    AlertDialog(
        onDismissRequest = { if (ready) session.dismissInstall() },
        title = {
            Text(if (ready) stringResource(R.string.mj_update_ready) else stringResource(R.string.mj_update_downloading, release.name))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (ready) Text(stringResource(R.string.mj_update_ready_body, release.name))
                else UpdateProgress(release, state.downloaded)
            }
        },
        confirmButton = {
            if (ready) InstallAction(session, autoInstall = true, onOpened = session::dismissInstall)
            else TextButton(session::cancelDownload) { Text(stringResource(R.string.mj_update_cancel)) }
        },
        dismissButton = if (ready) {
            { TextButton(session::dismissInstall) { Text(stringResource(R.string.mj_update_later)) } }
        } else null,
    )
}

@Composable
private fun InstallAction(
    session: MjUpdateSession,
    modifier: Modifier = Modifier,
    label: String? = null,
    autoInstall: Boolean = false,
    onOpened: () -> Unit = {},
) {
    if (!session.installationEnabled) {
        MjAction(label ?: stringResource(R.string.mj_update_install), {}, modifier, enabled = false)
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stage by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    var opening by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val allowed = context.mayInstallUpdates()
    fun openInstaller() {
        if (opening) return
        opening = true
        error = false
        scope.launch {
            try {
                val intent = session.installerIntent()
                if (intent != null) {
                    context.startActivity(intent)
                    onOpened()
                } else error = true
            } catch (_: ActivityNotFoundException) {
                error = true
            } catch (_: SecurityException) {
                error = true
            } finally {
                opening = false
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        opening = false
        if (context.mayInstallUpdates()) openInstaller()
    }
    LaunchedEffect(autoInstall, stage, allowed) {
        if (autoInstall && !attempted && allowed && stage == Lifecycle.State.RESUMED) {
            attempted = true
            openInstaller()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MjAction(
            label ?: stringResource(if (allowed) R.string.mj_update_install else R.string.mj_update_allow_install),
            modifier = modifier, loading = opening,
            onClick = {
                if (context.mayInstallUpdates()) openInstaller()
                else {
                    try {
                        opening = true
                        permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                    } catch (_: ActivityNotFoundException) {
                        opening = false
                        error = true
                    } catch (_: SecurityException) {
                        opening = false
                        error = true
                    }
                }
            },
        )
        if (error) Text(stringResource(R.string.mj_update_installer_error), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun UpdateProgress(release: MjRelease, bytes: Long) {
    val fraction = (bytes.toFloat() / release.bytes.coerceAtLeast(1)).coerceIn(0f, 1f)
    val latest by rememberUpdatedState(bytes)
    val seconds by produceState<Long?>(null, release.code, release.bytes) {
        val estimate = DownloadEta()
        while (true) {
            value = estimate.secondsLeft(release.bytes, latest, SystemClock.elapsedRealtime())
            delay(1_000)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.mj_update_percent, (fraction * 100).toInt()), style = MaterialTheme.typography.headlineMedium)
        LinearProgressIndicator({ fraction }, Modifier.fillMaxWidth().height(8.dp).testTag("update-download-progress"))
        Text(stringResource(R.string.mj_update_progress_size, sizeMiB(bytes), sizeMiB(release.bytes)))
        if (bytes < release.bytes) seconds?.let { Text(stringResource(R.string.mj_update_eta, it / 60, it % 60)) }
        Text(stringResource(if (bytes >= release.bytes) R.string.mj_update_verifying else R.string.mj_update_will_verify))
    }
}

@Composable
private fun NotificationPermission(channelId: String, modifier: Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val stage by lifecycle.currentStateFlow.collectAsState()
    val notifications = context.getSystemService(NotificationManager::class.java)
    var requested by rememberSaveable { mutableStateOf(false) }
    fun enabled() = notifications.areNotificationsEnabled() &&
        notifications.getNotificationChannel(channelId)?.importance != NotificationManager.IMPORTANCE_NONE
    var allowed by remember(stage) { mutableStateOf(enabled()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = enabled() }
    if (!allowed) MjAction(stringResource(R.string.mj_update_notifications), modifier = modifier, secondary = true, onClick = {
        if (Build.VERSION.SDK_INT >= 33 && !requested &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requested = true
            request.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val channel = notifications.getNotificationChannel(channelId)
            val settings = if (channel?.importance == NotificationManager.IMPORTANCE_NONE) {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID, channel.id)
            } else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            try {
                context.startActivity(settings.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            } catch (_: ActivityNotFoundException) { }
        }
    })
}

private fun sizeMiB(bytes: Long) = bytes.toDouble() / (1024 * 1024)

private fun MjUpdateMessage.textRes() = when (this) {
    MjUpdateMessage.Current -> R.string.mj_update_current
    MjUpdateMessage.Cancelled -> R.string.mj_update_cancelled
    MjUpdateMessage.CheckFailed -> R.string.mj_update_check_failed
    MjUpdateMessage.DownloadFailed -> R.string.mj_update_download_failed
    MjUpdateMessage.VerifyFailed -> R.string.mj_update_verify_failed
}

private fun Context.mayInstallUpdates(): Boolean = try {
    packageManager.canRequestPackageInstalls()
} catch (_: SecurityException) {
    false
}
