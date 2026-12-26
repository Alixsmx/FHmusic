package com.music.bitchord.data

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
import com.music.bitchord.BuildConfig
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.playback.LinkRequest
import com.music.bitchord.ui.replay.year.ReplayYear
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * When the app looks for a new version of itself besides at launch: every minute
 * while it is open, and as often as Android lets it (a quarter of an hour)
 * in the background, where a new version is told of in a notification, as is
 * the start of each Replay season.
 */
object AppUpdateWork {
    private const val WORK = "app_update"
    private const val CHANNEL = "app_updates"
    private const val NOTIFICATION = 7_104
    private const val PREFS = "app_update"
    private const val KEY_TOLD = "told"
    private const val KEY_REPLAY = "replay"
    private const val CHANNEL_REPLAY = "replay_open"
    private const val EVERY_MINUTES = 15L
    private const val OPEN_EVERY_MS = 60_000L

    fun install(app: Application) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            private var looking: Job? = null

            override fun onStart(owner: LifecycleOwner) {
                looking?.cancel()
                looking = scope.launch {
                    // The first look is the launch's own, in MainViewModel.
                    if (AppUpdateChecker.checkState.value == AppUpdateChecker.CheckState.NONE) delay(OPEN_EVERY_MS)
                    while (true) {
                        AppUpdateChecker.checkQuietly()
                        delay(OPEN_EVERY_MS)
                    }
                }
            }

            override fun onStop(owner: LifecycleOwner) {
                looking?.cancel()
            }
        })
        scope.launch {
            WorkManager.getInstance(app).enqueueUniquePeriodicWork(
                WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<Look>(EVERY_MINUTES, TimeUnit.MINUTES)
                    .setInitialDelay(EVERY_MINUTES, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build(),
            )
        }
    }

    class Look(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            // Not over the app, which says all of this itself.
            if (ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return Result.success()
            val context = applicationContext
            AppUpdateChecker.checkQuietly()
            AppUpdateChecker.available.value?.version?.let { version ->
                once(KEY_TOLD, version) {
                    tell(context, NOTIFICATION, R.string.update_channel, context.getString(R.string.update_notification_title, version), context.getString(R.string.update_notification_text))
                }
            }
            val today = LocalDate.now()
            val end = ReplayYear.seasonEnd(today)
            if (end != null && BuildConfig.UPDATE_APK_PREFIX == "FHMusic-" && ListeningStats.allMonths().any { it.year == today.year }) {
                once(KEY_REPLAY, end.toString()) {
                    tell(
                        context, NOTIFICATION + 1, R.string.replay_channel,
                        context.getString(R.string.replay_notification_title, "%02d".format(Locale.ROOT, today.year % 100)),
                        context.getString(R.string.replay_notification_text, DateTimeFormatter.ofPattern("d MMMM", Locale("pl")).format(end)),
                        LinkRequest.Place.REPLAY.action,
                    )
                }
            }
            return Result.success()
        }

        /** Says [what] a single time, and remembers it only if it could be said. */
        private fun once(key: String, what: String, say: () -> Boolean) {
            val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getString(key, null) != what && say()) prefs.edit().putString(key, what).apply()
        }
    }

    private fun tell(context: Context, id: Int, channel: Int, title: String, text: String, action: String? = null): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        val channelId = if (id == NOTIFICATION) CHANNEL else CHANNEL_REPLAY
        manager.createNotificationChannel(NotificationChannel(channelId, context.getString(channel), NotificationManager.IMPORTANCE_DEFAULT))
        val open = (if (action == null) context.packageManager.getLaunchIntentForPackage(context.packageName) else Intent(action).setClass(context, MainActivity::class.java))
            ?: return false
        manager.notify(
            id,
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_notification_logo)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true)
                .build(),
        )
        return true
    }
}
