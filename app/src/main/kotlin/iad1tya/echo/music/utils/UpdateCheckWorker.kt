package iad1tya.echo.music.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.MainActivity
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.CheckForUpdatesKey
import java.util.concurrent.TimeUnit

/**
 * Periodically checks GitHub Releases in the background so users receive
 * update notifications even when the app is not open.
 * (Android enforces a 15-minute minimum interval for PeriodicWorkRequest.)
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val enabled = applicationContext.dataStore.get(CheckForUpdatesKey, true)
        if (!enabled) return Result.success()

        val release = UpdateManager.fetchLatestRelease().getOrElse {
            return Result.retry()
        }

        if (!UpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, release.versionName)) {
            return Result.success()
        }

        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastNotifiedVersion = prefs.getString(KEY_LAST_NOTIFIED_VERSION, null)
        if (lastNotifiedVersion == release.versionName) {
            return Result.success()
        }

        showNotification(applicationContext, release.versionName)
        prefs.edit().putString(KEY_LAST_NOTIFIED_VERSION, release.versionName).apply()
        return Result.success()
    }

    private fun showNotification(context: Context, version: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Notifications when a new Wavyn Music update is available"
            }
            manager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            version.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val largeIcon = runCatching {
            android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.wavyn_logo_new)
        }.getOrNull()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.small_icon)
            .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
            .setContentTitle("Wavyn Music v$version available")
            .setContentText("Tap to open Wavyn and install the latest update")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val WORK_NAME = "wavyn_background_update_check"
        private const val CHANNEL_ID = "wavyn_app_updates"
        private const val NOTIFICATION_ID = 46001
        private const val PREFS_NAME = "update_notifications"
        private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
