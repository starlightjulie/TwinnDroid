package com.twinndroid

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.twinndroid.data.Settings
import com.twinndroid.data.UpdateChecker
import com.twinndroid.data.UpdateNotice
import com.twinndroid.install.ShizukuInstaller
import java.util.concurrent.TimeUnit

/**
 * Every few hours: find clones whose original app was updated. With auto-update + Shizuku they are
 * rebuilt and reinstalled silently; otherwise a notification offers a one-tap update in the app.
 * It also pings once about a new TwinnDroid version (see [UpdateNotice]).
 */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val settings = Settings(ctx)
        checkAppUpdate(ctx, settings)

        val outdated = CloneOperations.outdated(ctx)
        if (outdated.isEmpty()) return Result.success()

        val remaining = if (settings.autoUpdate && settings.useShizuku && ShizukuInstaller.hasPermission()) {
            outdated.filterNot { c ->
                runCatching { CloneOperations.buildAndInstall(ctx, c, allowPrompt = false) {}.success }.getOrDefault(false)
            }
        } else {
            outdated
        }
        if (remaining.isNotEmpty()) notify(ctx, remaining.map { it.label })
        return Result.success()
    }

    private suspend fun checkAppUpdate(ctx: Context, settings: Settings) {
        if (!settings.checkUpdates || settings.installUpdatesInApp) return
        val latest = UpdateChecker.check(BuildConfig.VERSION_NAME)?.version
        if (!UpdateNotice.shouldNotify(settings.checkUpdates, settings.installUpdatesInApp, latest, settings.notifiedUpdate)) return
        // Only remembered once it's actually shown, so turning notifications on later still gets the ping
        if (latest != null && notifyAppUpdate(ctx, latest)) settings.notifiedUpdate = latest
    }

    companion object {
        private const val CHANNEL = "updates"
        private const val APP_CHANNEL = "app_updates"
        private const val WORK = "clone-update-check"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun createChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_DEFAULT),
            )
            nm.createNotificationChannel(
                NotificationChannel(APP_CHANNEL, context.getString(R.string.channel_app_updates), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }

        private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /** Opening the app from it shows the usual update pop-up. False when notifications aren't allowed. */
        private fun notifyAppUpdate(context: Context, version: String): Boolean {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
            val n = NotificationCompat.Builder(context, APP_CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(context.getString(R.string.update_notice_title, version))
                .setContentText(context.getString(R.string.update_notice_text))
                .setContentIntent(openApp(context))
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(2, n)
            return true
        }

        private fun notify(context: Context, labels: List<String>) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(
                    if (labels.size == 1) context.getString(R.string.clone_update_one)
                    else context.getString(R.string.clone_update_many, labels.size),
                )
                .setContentText(labels.joinToString())
                .setContentIntent(openApp(context))
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(1, n)
        }
    }
}
