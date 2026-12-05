package dev.hextane.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.hextane.app.HextaneApp
import dev.hextane.app.MainActivity
import dev.hextane.app.R
import java.util.concurrent.TimeUnit

/** Checks every tracked app in the background and posts one "updates available" notification. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as HextaneApp
        if (app.store.apps.value.isEmpty()) return Result.success()
        app.store.checkAll()
        var updates = app.store.updatesNow()
        // Automatic updates: apps Hextane installed itself update without Android asking (12+).
        if (app.settings.value.autoInstall && Build.VERSION.SDK_INT >= 31 && applicationContext.packageManager.canRequestPackageInstalls()) {
            val auto = updates.filter { it.installedTag != null && it.latest != null && it.latestAsset != null }
            auto.forEach { a -> app.installer.install(app.appScope, a.id, a.latest!!, a.latestAsset!!)?.join() }
            if (auto.isNotEmpty()) {
                // Give Android a moment to report back, then notify only about what's still pending.
                kotlinx.coroutines.delay(5_000)
                app.store.reloadInstalled()
                updates = app.store.updatesNow()
            }
        }
        if (updates.isNotEmpty() && app.settings.value.notify) notifyUpdates(applicationContext, updates.map { it.name })
        return Result.success()
    }

    companion object {
        private const val WORK = "update-check"
        private const val CHANNEL = "updates"

        /** (Re)schedules the periodic check from the settings; 0 hours cancels it. */
        fun schedule(context: Context, hours: Int, wifiOnly: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (hours <= 0) { wm.cancelUniqueWork(WORK); return }
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(hours.toLong(), TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build(),
                )
                .setInitialDelay(hours.toLong(), TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        private fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        /** Android needs a tap to install while Hextane is in the background: hand it over. */
        fun notifyConfirm(context: Context, appId: String, label: String, confirm: Intent) {
            if (!canNotify(context)) return
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
            val pi = PendingIntent.getActivity(
                context, appId.hashCode(), confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ms_install_mobile)
                .setContentTitle("Tap to finish installing $label")
                .setContentText("Android needs your OK for this one")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(appId.hashCode(), n) }
        }

        fun notifyUpdates(context: Context, names: List<String>) {
            if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "updates")
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val title = if (names.size == 1) "${names[0]} has an update" else "${names.size} updates available"
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ms_update)
                .setContentTitle(title)
                .setContentText(names.joinToString(", "))
                .setStyle(NotificationCompat.BigTextStyle().bigText(names.joinToString(", ")))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(1, n) }
        }
    }
}
