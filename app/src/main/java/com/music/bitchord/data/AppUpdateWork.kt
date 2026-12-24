package com.music.bitchord.data

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.bitchord.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * When the app looks for a new version of itself besides at launch: on coming
 * back to the front, as it often lives in memory for days, and every few hours
 * in the background, where a new version is told of in a notification.
 */
object AppUpdateWork {
    private const val WORK = "app_update"
    private const val CHANNEL = "app_updates"
    private const val NOTIFICATION = 7_104
    private const val PREFS = "app_update"
    private const val KEY_TOLD = "told"
    private const val EVERY_HOURS = 6L
    private const val AGAIN_AFTER_MS = 15 * 60_000L

    fun install(app: Application) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                // The first look is the launch's own, in MainViewModel.
                val last = AppUpdateChecker.lastCheckAt
                val failed = AppUpdateChecker.checkState.value == AppUpdateChecker.CheckState.FAILED
                if (failed || (last > 0 && System.currentTimeMillis() - last > AGAIN_AFTER_MS)) scope.launch { AppUpdateChecker.check() }
            }
        })
        scope.launch {
            WorkManager.getInstance(app).enqueueUniquePeriodicWork(
                WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<Look>(EVERY_HOURS, TimeUnit.HOURS)
                    .setInitialDelay(EVERY_HOURS, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build(),
            )
        }
    }

    class Look(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            AppUpdateChecker.check()
            val version = AppUpdateChecker.available.value?.version ?: return Result.success()
            val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            // Once per version, and not over the app, which shows its own window.
            val inFront = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (!inFront && prefs.getString(KEY_TOLD, null) != version && tell(applicationContext, version)) {
                prefs.edit().putString(KEY_TOLD, version).apply()
            }
            return Result.success()
        }
    }

    private fun tell(context: Context, version: String): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return false
        manager.notify(
            NOTIFICATION,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification_logo)
                .setContentTitle(context.getString(R.string.update_notification_title, version))
                .setContentText(context.getString(R.string.update_notification_text))
                .setContentIntent(PendingIntent.getActivity(context, NOTIFICATION, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true)
                .build(),
        )
        return true
    }
}
