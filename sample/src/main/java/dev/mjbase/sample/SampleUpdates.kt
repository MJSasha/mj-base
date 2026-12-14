package dev.mjbase.sample

import android.content.Intent
import dev.mjbase.ui.updates.MjRelease
import dev.mjbase.ui.updates.MjUpdateMessage
import dev.mjbase.ui.updates.MjUpdateSession
import dev.mjbase.ui.updates.MjUpdateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Deterministic illustration: the gallery never contacts a release server or installs an APK. */
internal class SampleUpdates(private val scope: CoroutineScope) : MjUpdateSession {
    private val latest = MjRelease("0.2.0", 2, 24 * 1024 * 1024L)
    private val mutable = MutableStateFlow(MjUpdateState(automatic = false))
    override val state = mutable.asStateFlow()
    override val installedVersion = "0.1.0"
    override val installedCode = 1L
    override val releasesUrl = null
    override val backgroundEnabled = false
    override val installationEnabled = false
    private var job: Job? = null

    override fun onResume() = Unit
    override fun claimOffer(code: Long) = false
    override fun setAutomatic(enabled: Boolean) { mutable.update { it.copy(automatic = enabled) } }

    override fun check() {
        if (job?.isActive == true) return
        mutable.update { it.copy(checking = true, message = null) }
        job = scope.launch {
            delay(350)
            mutable.update { it.copy(checking = false, release = latest) }
        }
    }

    override fun download() {
        if (job?.isActive == true) return
        mutable.update { it.copy(downloading = true, downloaded = 0, message = null) }
        job = scope.launch {
            repeat(12) { part ->
                delay(350)
                mutable.update { it.copy(downloaded = (part + 1) * latest.bytes / 12) }
            }
            delay(350)
            mutable.update { it.copy(downloading = false, ready = true, promptInstall = true) }
        }
    }

    override fun cancelDownload() {
        job?.cancel()
        mutable.update { it.copy(downloading = false, message = MjUpdateMessage.Cancelled) }
    }

    override fun dismissInstall() { mutable.update { it.copy(promptInstall = false) } }
    override suspend fun installerIntent(): Intent? = null
}
