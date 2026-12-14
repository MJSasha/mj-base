package dev.mjbase.ui.updates

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal const val MAX_APK_BYTES = 150L * 1024 * 1024

class MjUpdateFileProvider : FileProvider()

/** One immutable release asset for the installed application. */
data class MjRelease(val name: String, val code: Long, val bytes: Long)

internal data class UpdateConfig(
    val repository: String,
    val asset: String,
    val channel: String,
    val preferencesName: String = "mj-base-updates",
    val notificationChannel: String = MjBackgroundUpdateJob.CHANNEL,
    val jobId: Int = 0x4D4A2026,
) {
    init {
        require(repository.matches(Regex("[A-Za-z0-9][A-Za-z0-9-]*/[A-Za-z0-9_-][A-Za-z0-9_.-]*")))
        require(asset.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]*\\.apk")))
        require(channel.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]*")))
        require(preferencesName.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]*")))
        require(notificationChannel.isNotBlank() && jobId >= 0)
    }

    val releases = "https://github.com/$repository/releases"
}

@Suppress("DEPRECATION")
internal fun Context.updateConfig(): UpdateConfig {
    val meta = requireNotNull(packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA).metaData) {
        "Add MJ update metadata to the application manifest"
    }
    return UpdateConfig(
        requireNotNull(meta.getString("dev.mjbase.updates.REPOSITORY")),
        requireNotNull(meta.getString("dev.mjbase.updates.ASSET")),
        meta.getString("dev.mjbase.updates.CHANNEL") ?: "stable",
        preferencesName = meta.getString("dev.mjbase.updates.PREFERENCES_NAME") ?: "mj-base-updates",
        notificationChannel = meta.getString("dev.mjbase.updates.NOTIFICATION_CHANNEL") ?: MjBackgroundUpdateJob.CHANNEL,
        jobId = meta.getInt("dev.mjbase.updates.JOB_ID", 0x4D4A2026),
    )
}

internal data class UpdateManifest(
    val release: MjRelease,
    val apkUrl: String,
    val sha256: String,
    val json: String,
    val channel: String,
) {
    fun isNewerThan(installedCode: Long, installedName: String): Boolean =
        release.code > installedCode && (channel != "stable" || newerStableVersion(release.name, installedName))
}

private val stableVersion = Regex("(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})")

internal fun newerStableVersion(candidate: String, installed: String): Boolean {
    if (!stableVersion.matches(candidate) || !stableVersion.matches(installed)) return false
    val pairs = candidate.split('.').map(String::toInt).zip(installed.split('.').map(String::toInt))
    val difference = pairs.firstOrNull { (left, right) -> left != right } ?: return false
    return difference.first > difference.second
}

internal fun parseManifest(raw: String, config: UpdateConfig, packageName: String): UpdateManifest {
    val manifest = JSONObject(raw)
    require(manifest.getInt("schemaVersion") == 1 && manifest.getString("channel") == config.channel)
    val releaseUrl = manifest.getString("releaseUrl")
    val tag = releaseUrl.substringAfterLast('/')
    require(tag.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]*")) && releaseUrl == "${config.releases}/tag/$tag")
    val apk = manifest.getJSONObject("packages").getJSONObject("mobile")
    val url = "${config.releases}/download/$tag/${config.asset}"
    require(apk.getString("packageName") == packageName && apk.getString("url") == url)
    val name = manifest.getString("versionName")
    val code = manifest.getLong("versionCode")
    val bytes = apk.getLong("size")
    val hash = apk.getString("sha256")
    require(name.isNotBlank() && name.length <= 80 && name.none { it.isISOControl() })
    require(code in 1..Int.MAX_VALUE.toLong() && bytes in 1..MAX_APK_BYTES)
    require(hash.matches(Regex("[0-9a-f]{64}")))
    if (config.channel == "stable") require(stableVersion.matches(name) && tag == "v$name")
    return UpdateManifest(MjRelease(name, code, bytes), url, hash, raw, config.channel)
}

/** Independent client with no app credentials. Each redirect gets checked before opening. */
internal class GitHubUpdateSource(client: OkHttpClient = OkHttpClient()) {
    private val http = client.newBuilder()
        .followRedirects(false).followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

    suspend fun latest(config: UpdateConfig, packageName: String): UpdateManifest? {
        val bytes = fetch("${config.releases}/latest/download/update.json", 65_536, allowMissing = true)
            ?: return null
        return parseManifest(bytes.toString(Charsets.UTF_8), config, packageName)
    }

    suspend fun download(manifest: UpdateManifest, file: File, progress: (Long) -> Unit) {
        fetch(manifest.apkUrl, manifest.release.bytes, file, progress)
    }

    private fun safeUrl(url: HttpUrl): HttpUrl {
        require(url.isHttps && url.port == 443 && url.username.isEmpty() && url.password.isEmpty())
        require(url.fragment == null && url.host in hosts)
        return url
    }

    private suspend fun fetch(
        address: String,
        limit: Long,
        file: File? = null,
        progress: (Long) -> Unit = {},
        allowMissing: Boolean = false,
    ): ByteArray? {
        var url = safeUrl(address.toHttpUrl())
        repeat(5) {
            val result = suspendCancellableCoroutine<FetchResult> { continuation ->
                val call = http.newCall(Request.Builder().url(url).header("User-Agent", "MJ-Base-Updater/1").build())
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        try {
                            val received = response.use {
                                when {
                                    it.code in setOf(301, 302, 303, 307, 308) -> FetchResult(
                                        redirect = safeUrl(requireNotNull(url.resolve(requireNotNull(it.header("Location"))))),
                                    )
                                    allowMissing && it.code == 404 -> FetchResult()
                                    !it.isSuccessful -> throw IOException("Update HTTP ${it.code}")
                                    else -> {
                                        val body = requireNotNull(it.body)
                                        require(body.contentLength() <= limit)
                                        val bytes = ByteArrayOutputStream()
                                        (file?.outputStream() ?: bytes).use { output ->
                                            body.byteStream().use { input ->
                                                val buffer = ByteArray(32_768)
                                                var total = 0L
                                                while (continuation.isActive) {
                                                    val count = input.read(buffer)
                                                    if (count < 0) break
                                                    total += count
                                                    require(total <= limit)
                                                    output.write(buffer, 0, count)
                                                    if (file != null) progress(total)
                                                }
                                            }
                                        }
                                        FetchResult(bytes = bytes.toByteArray())
                                    }
                                }
                            }
                            if (continuation.isActive) continuation.resume(received)
                        } catch (e: Exception) {
                            if (continuation.isActive) continuation.resumeWithException(e)
                        } finally {
                            if (continuation.isCancelled) file?.delete()
                        }
                    }
                })
            }
            url = result.redirect ?: return result.bytes
        }
        throw IOException("Too many update redirects")
    }

    private data class FetchResult(val redirect: HttpUrl? = null, val bytes: ByteArray? = null)

    private companion object {
        val hosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")
    }
}

internal fun Context.updateDirectory() = File(cacheDir, "mj-updates")

internal fun Context.cachedUpdate(manifest: UpdateManifest): File? =
    updateFile(manifest).takeIf { it.isFile && it.length() == manifest.release.bytes }

private fun Context.updateFile(manifest: UpdateManifest) =
    File(updateDirectory(), "update-${manifest.release.code}-${manifest.sha256}.apk")

/** Both the foreground and background callers hold updateWork across this operation. */
internal suspend fun Context.downloadUpdate(
    source: GitHubUpdateSource,
    manifest: UpdateManifest,
    progress: (Long) -> Unit = {},
): File = withContext(Dispatchers.IO) {
    val directory = updateDirectory()
    check(directory.isDirectory || directory.mkdirs())
    directory.listFiles { file -> file.name.startsWith("download-") && file.extension == "part" }
        ?.forEach { it.delete() }
    val part = File.createTempFile("download-", ".part", directory)
    try {
        source.download(manifest, part, progress)
        verifyUpdate(part, manifest)
        ensureActive()
        val apk = updateFile(manifest)
        check(part.renameTo(apk))
        directory.listFiles { file -> file != apk && file.name.startsWith("update-") && file.extension == "apk" }
            ?.forEach { it.delete() }
        apk
    } finally {
        part.delete()
    }
}

@Suppress("DEPRECATION")
internal fun Context.verifyUpdate(file: File, manifest: UpdateManifest) {
    require(file.length() == manifest.release.bytes)
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(32_768)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    require(MessageDigest.isEqual(digest.digest().toHex().toByteArray(), manifest.sha256.toByteArray()))

    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    val installed = packageManager.getPackageInfo(packageName, flags)
    val candidate = requireNotNull(packageManager.getPackageArchiveInfo(file.absolutePath, flags))
    require(candidate.packageName == packageName && manifest.isNewerThan(installed.code(), installed.versionName.orEmpty()))
    require(candidate.code() == manifest.release.code && candidate.versionName == manifest.release.name)
    val signers = installed.signers()
    require(signers.isNotEmpty() && signers == candidate.signers())
}

@Suppress("DEPRECATION")
internal fun PackageInfo.code(): Long =
    if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()

@Suppress("DEPRECATION")
private fun PackageInfo.signers(): Set<String> {
    val certs = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
    return certs.orEmpty().map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHex() }.toSet()
}

private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
