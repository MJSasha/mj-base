package dev.mjbase.ui.updates

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import dev.mjbase.ui.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Dns
import okhttp3.OkHttpClient

/** Opt in from the app manifest to prepare verified updates over unmetered internet. */
class MjBackgroundUpdateJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var worker: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        worker = scope.launch {
            try {
                withContext(Dispatchers.IO) { prepareUpdate(params) }
            } catch (_: TimeoutCancellationException) {
                Log.w("MjUpdates", "Background check timed out")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Log.w("MjUpdates", "Background check or download failed")
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        worker?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    // The optional service checks ACCESS_NETWORK_STATE in the host app before querying the network.
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private suspend fun prepareUpdate(params: JobParameters) = updateWork.withLock {
        val config = updateConfig()
        val prefs = updatePreferences(config)
        if (!prefs.getBoolean("automatic", true)) return@withLock
        if (checkSelfPermission(Manifest.permission.ACCESS_NETWORK_STATE) != PackageManager.PERMISSION_GRANTED) return@withLock
        val connectivity = getSystemService(ConnectivityManager::class.java)
        val network = (if (Build.VERSION.SDK_INT >= 28) params.network else connectivity.activeNetwork)
            ?: return@withLock
        if (connectivity.getNetworkCapabilities(network)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true) return@withLock
        val client = OkHttpClient.Builder().socketFactory(network.socketFactory).dns(object : Dns {
            override fun lookup(hostname: String) = network.getAllByName(hostname).toList()
        }).build()
        val source = GitHubUpdateSource(client)
        val installed = packageManager.getPackageInfo(packageName, 0)
        val update = withTimeout(60_000) { source.latest(config, packageName) }
            ?.takeIf { it.isNewerThan(installed.code(), installed.versionName.orEmpty()) }
        prefs.edit().putString("manifest", update?.json).apply()
        val notifications = getSystemService(NotificationManager::class.java)
        if (update == null) {
            notifications.cancel(config.jobId)
            return@withLock
        }
        val cached = cachedUpdate(update)
        if (cached == null || runCatching { verifyUpdate(cached, update) }.isFailure) {
            withTimeout(300_000) { downloadUpdate(source, update) }
        }
        withContext(Dispatchers.Main) {
            if (prefs.getBoolean("automatic", true) && prefs.getLong("notifiedVersion", prefs.getLong("notifiedCode", 0)) != update.release.code &&
                notifyReady(notifications, update.release, config)
            ) prefs.edit().putLong("notifiedVersion", update.release.code).apply()
        }
    }

    private fun notifyReady(notifications: NotificationManager, release: MjRelease, config: UpdateConfig): Boolean {
        if (!notifications.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        notifications.createNotificationChannel(NotificationChannel(config.notificationChannel, getString(R.string.mj_updates), NotificationManager.IMPORTANCE_DEFAULT))
        if (notifications.getNotificationChannel(config.notificationChannel)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launch.setAction(OPEN_UPDATES).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(this, config.jobId, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        notifications.notify(config.jobId, Notification.Builder(this, config.notificationChannel)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(getString(R.string.mj_update_ready))
            .setContentText(getString(R.string.mj_update_ready_body, release.name))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build())
        return true
    }

    companion object {
        const val OPEN_UPDATES = "dev.mjbase.action.OPEN_UPDATES"
        internal const val CHANNEL = "mj-app-updates"

        private fun service(context: Context) = ComponentName(context, MjBackgroundUpdateJob::class.java)

        @Suppress("DEPRECATION")
        internal fun isRegistered(context: Context): Boolean = runCatching {
            context.packageManager.getServiceInfo(service(context), 0).enabled
        }.getOrDefault(false)

        /** Call from an app receiver after package replacement or boot if it already handles those events. */
        fun reschedule(context: Context) {
            if (!isRegistered(context)) return
            val config = context.updateConfig()
            schedule(context, config, context.updatePreferences(config).getBoolean("automatic", true))
        }

        internal fun schedule(context: Context, config: UpdateConfig, enabled: Boolean) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (!enabled) {
                scheduler.cancel(config.jobId)
                context.getSystemService(NotificationManager::class.java).cancel(config.jobId)
            } else if (scheduler.getPendingJob(config.jobId)?.service != service(context)) {
                val job = JobInfo.Builder(config.jobId, service(context))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                    .setRequiresStorageNotLow(true)
                    .setPeriodic(60 * 60_000L)
                    .persistWhenAllowed(context)
                    .build()
                if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) {
                    Log.w("MjUpdates", "Update job was not scheduled")
                }
            }
        }

        // The host app can opt in to boot persistence with its own manifest.
        @SuppressLint("MissingPermission")
        private fun JobInfo.Builder.persistWhenAllowed(context: Context) = apply {
            if (context.checkSelfPermission(Manifest.permission.RECEIVE_BOOT_COMPLETED) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                setPersisted(true)
            }
        }
    }
}
