package dev.mjbase.ui.updates

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.annotation.MainThread
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

enum class MjUpdateMessage { Current, Cancelled, CheckFailed, DownloadFailed, VerifyFailed }

data class MjUpdateState(
    val automatic: Boolean,
    val checking: Boolean = false,
    val release: MjRelease? = null,
    val downloading: Boolean = false,
    val downloaded: Long = 0,
    val ready: Boolean = false,
    val promptInstall: Boolean = false,
    val message: MjUpdateMessage? = null,
)

/** UI contract also used by the offline catalog and host app tests. Call controls on the main thread. */
interface MjUpdateSession {
    val state: StateFlow<MjUpdateState>
    val installedVersion: String
    val installedCode: Long
    val releasesUrl: String?
    val backgroundEnabled: Boolean
    val notificationChannel: String get() = MjBackgroundUpdateJob.CHANNEL
    val installationEnabled: Boolean get() = true
    fun onResume()
    fun check()
    fun setAutomatic(enabled: Boolean)
    fun claimOffer(code: Long): Boolean
    fun download()
    fun cancelDownload()
    fun dismissInstall()
    suspend fun installerIntent(): Intent?
}

internal val updateWork = Mutex()
internal fun Context.updatePreferences(config: UpdateConfig) = getSharedPreferences(config.preferencesName, Context.MODE_PRIVATE)

internal fun Context.readUpdate(config: UpdateConfig, installedCode: Long, installedName: String): UpdateManifest? = runCatching {
    updatePreferences(config).getString("manifest", null)?.let {
        parseManifest(it, config, packageName).takeIf { update -> update.isNewerThan(installedCode, installedName) }
    }
}.getOrNull()

/** Keep one instance in a ViewModel or other app-owned, main-thread scope. */
class MjUpdateManager(context: Context, private val scope: CoroutineScope) : MjUpdateSession {
    private val app = context.applicationContext
    private val config = app.updateConfig()
    private val source = GitHubUpdateSource()
    private val prefs = app.updatePreferences(config)
    @Suppress("DEPRECATION")
    private val installed = app.packageManager.getPackageInfo(app.packageName, 0)

    override val installedCode = installed.code()
    override val installedVersion = installed.versionName ?: installedCode.toString()
    override val releasesUrl = config.releases
    override val notificationChannel = config.notificationChannel
    override val backgroundEnabled = MjBackgroundUpdateJob.isRegistered(app)

    private val mutable = MutableStateFlow(MjUpdateState(prefs.getBoolean("automatic", true)))
    override val state = mutable.asStateFlow()
    private var work: Job? = null

    init { refreshCache() }

    private fun refreshCache() {
        val update = app.readUpdate(config, installedCode, installedVersion)
        val ready = update?.let { app.cachedUpdate(it) } != null
        mutable.update {
            it.copy(release = update?.release, ready = ready, promptInstall = it.promptInstall && ready && it.release == update.release)
        }
    }

    @MainThread
    override fun onResume() {
        if (!busy()) refreshCache()
        if (backgroundEnabled) MjBackgroundUpdateJob.schedule(app, config, state.value.automatic)
        if (state.value.automatic && !updateWork.isLocked &&
            System.currentTimeMillis() - prefs.getLong("lastAttempt", prefs.getLong("lastCheck", 0)) >= 15 * 60_000L
        ) check()
    }

    @MainThread
    override fun setAutomatic(enabled: Boolean) {
        prefs.edit().putBoolean("automatic", enabled).apply()
        mutable.update { it.copy(automatic = enabled) }
        if (backgroundEnabled) MjBackgroundUpdateJob.schedule(app, config, enabled)
    }

    @MainThread
    override fun claimOffer(code: Long): Boolean {
        if (!state.value.automatic || state.value.release?.code != code || busy()) return false
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("lastOffer", 0) < 24 * 60 * 60_000L) return false
        prefs.edit().putLong("lastOffer", now).apply()
        return true
    }

    @MainThread
    override fun check() {
        if (busy()) return
        mutable.update { it.copy(checking = true, message = null) }
        prefs.edit().putLong("lastAttempt", System.currentTimeMillis()).apply()
        work = scope.launch {
            try {
                updateWork.withLock {
                    val update = withTimeout(60_000) { source.latest(config, app.packageName) }
                        ?.takeIf { it.isNewerThan(installedCode, installedVersion) }
                    prefs.edit().putString("manifest", update?.json).apply()
                    refreshCache()
                    if (update == null) mutable.update { it.copy(message = MjUpdateMessage.Current) }
                }
            } catch (_: TimeoutCancellationException) {
                mutable.update { it.copy(message = MjUpdateMessage.CheckFailed) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.update { it.copy(message = MjUpdateMessage.CheckFailed) }
            } finally {
                mutable.update { it.copy(checking = false) }
            }
        }
    }

    @MainThread
    override fun download() {
        if (busy() || state.value.release == null) return
        mutable.update { it.copy(downloading = true, downloaded = 0, ready = false, promptInstall = false, message = null) }
        work = scope.launch {
            try {
                updateWork.withLock {
                    val update = requireNotNull(app.readUpdate(config, installedCode, installedVersion))
                    mutable.update { it.copy(release = update.release) }
                    val cached = app.cachedUpdate(update)
                    val valid = cached != null && withContext(Dispatchers.IO) {
                        runCatching { app.verifyUpdate(cached, update) }.isSuccess
                    }
                    if (!valid) withTimeout(300_000) {
                        app.downloadUpdate(source, update) { bytes -> mutable.update { it.copy(downloaded = bytes) } }
                    }
                    mutable.update { it.copy(ready = true, promptInstall = true, downloaded = update.release.bytes) }
                }
            } catch (_: TimeoutCancellationException) {
                mutable.update { it.copy(message = MjUpdateMessage.DownloadFailed) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.update { it.copy(message = MjUpdateMessage.DownloadFailed) }
            } finally {
                mutable.update { it.copy(downloading = false) }
            }
        }
    }

    @MainThread
    override fun cancelDownload() {
        if (!state.value.downloading) return
        work?.cancel()
        mutable.update { it.copy(message = MjUpdateMessage.Cancelled) }
    }

    @MainThread
    override fun dismissInstall() {
        mutable.update { it.copy(promptInstall = false) }
    }

    override suspend fun installerIntent(): Intent? = updateWork.withLock {
        val intent = withContext(Dispatchers.IO) {
            runCatching {
                val update = requireNotNull(app.readUpdate(config, installedCode, installedVersion))
                require(update.release == state.value.release && state.value.ready)
                val apk = requireNotNull(app.cachedUpdate(update))
                app.verifyUpdate(apk, update)
                val uri = FileProvider.getUriForFile(app, "${app.packageName}.mj-updates", apk)
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .apply { clipData = ClipData.newRawUri(null, uri) }
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.getOrNull()
        }
        if (intent == null) mutable.update { it.copy(ready = false, promptInstall = false, message = MjUpdateMessage.VerifyFailed) }
        intent
    }

    private fun busy() = state.value.checking || state.value.downloading
}
