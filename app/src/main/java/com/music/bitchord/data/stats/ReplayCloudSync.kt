package com.music.bitchord.data.stats

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.music.bitchord.auth.GoogleAccountSession
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.Json
import java.security.MessageDigest

/**
 * Keeps [ReplayCloud] in step for whoever is signed in, and decides which
 * account's folder [ListeningStats] is on.
 *
 * What was played before the first sign-in belongs to the first account to sign
 * in; every later account starts a folder of its own, and so does a guest once
 * there has been an account.
 */
object ReplayCloudSync {
    private const val TAG = "ReplayCloud"
    private const val PREFS = "bitchord_listening_accounts"
    private const val CURRENT = "current"
    private const val GUEST = "listening-guest"
    private const val ACCOUNT = "account:"
    private const val STATE = "state:"

    /** While music plays. The count is worth a request every ten minutes, not every flush. */
    private const val SETTLE_MS = 500L
    private const val EVERY_MS = 10 * 60_000L

    sealed interface Status {
        data object Off : Status
        data object Working : Status
        data class Done(val devices: Int, val at: Long) : Status
        data object Failed : Status
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var prefs: SharedPreferences
    @Volatile private var lastAt = 0L
    @Volatile private var owner: GoogleAccountSession? = null

    /** [status] in words, for the row that switches this. */
    fun describe(status: Status): String = when (status) {
        Status.Off -> "Po zalogowaniu pokazuje minuty z telefonu, telewizora i komputera"
        Status.Working -> "Łączę minuty z Twoich urządzeń…"
        is Status.Done -> if (status.devices > 1) "Połączone urządzenia: ${status.devices}" else "Zapisane na koncie. Zaloguj się tym samym kontem na innym urządzeniu"
        Status.Failed -> "Nie udało się połączyć z kontem. Spróbuję ponownie za kilka minut"
    }

    private val _status = MutableStateFlow<Status>(Status.Off)
    val status: StateFlow<Status> = _status.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    /** The folder in use when the app was last open. */
    fun folder(): String = prefs.getString(CURRENT, null) ?: ListeningStats.DIRECTORY

    /** [session] is now the one in use, or nobody is. */
    fun onAccount(session: GoogleAccountSession?) {
        if (!this::prefs.isInitialized) return
        owner = session
        val folder = folderFor(session?.let(::namesOf))
        val changed = folder != ListeningStats.folder
        prefs.edit().putString(CURRENT, folder).apply()
        ListeningStats.account(folder)
        if (session == null) _status.value = Status.Off else if (changed || lastAt == 0L) now()
        ListeningNowSync.onAccount(folder)
    }

    /**
     * Everything the account is known by here. The id it gets on signing in is
     * made from a cookie and its e-mail can arrive later, so any one of them
     * finds the folder. A brand channel is a YouTube account of its own.
     */
    internal fun namesOf(session: GoogleAccountSession): List<String> {
        val profile = session.profiles.firstOrNull { it.profileId == session.activeProfileId } ?: session.profiles.firstOrNull()
        profile?.pageId?.takeIf { it.isNotBlank() }?.let { return listOf("page:$it") }
        return listOfNotNull(
            session.email.trim().lowercase().takeIf { it.isNotEmpty() }?.let { "mail:$it" },
            "id:${session.accountId}",
            profile?.dataSyncId?.takeIf { it.isNotBlank() }?.let { "sync:$it" },
        )
    }

    private fun folderFor(names: List<String>?): String {
        val claimed = prefs.all.keys.any { it.startsWith(ACCOUNT) }
        if (names == null) return if (claimed) GUEST else ListeningStats.DIRECTORY
        // Hashed: this file goes into Android's backup, and an address needn't.
        val keys = names.map { ACCOUNT + hash(it) }
        val folder = keys.firstNotNullOfOrNull { prefs.getString(it, null) }
            ?: if (claimed) "listening-${hash(names.first()).take(12)}" else ListeningStats.DIRECTORY
        prefs.edit().apply { keys.forEach { if (!prefs.contains(it)) putString(it, folder) } }.apply()
        return folder
    }

    /** The account's minutes for [period] with [here] played on this device, or null where there is no count. */
    fun total(period: ReplayPeriod, here: ReplayCloud.Entry): Long? {
        val state = state(ListeningStats.folder)?.takeIf { AppSettings.cloudMinutes.value } ?: return null
        val all = state.others + ReplayCloud.own(state, here)
        return when (period) {
            ReplayPeriod.ALL_TIME -> all.sumOf { it.all }
            ReplayPeriod.THIS_YEAR -> all.sumOf { ReplayCloud.inYear(it, here.month) }
            ReplayPeriod.THIS_MONTH -> all.sumOf { ReplayCloud.inMonth(it, here.month) }
            ReplayPeriod.THIS_WEEK -> null
        }
    }

    /** How many devices the account's count is made of, this one included. */
    fun devices(): Int = 1 + (state(ListeningStats.folder)?.others?.count { it.all > 0 } ?: 0)

    /** Called whenever listening is written down; syncs when the last time was a while ago. */
    fun soon() {
        if (SystemClock.elapsedRealtime() - lastAt >= EVERY_MS) now()
    }

    /** On opening a page with the count on it. */
    fun refresh() {
        if (SystemClock.elapsedRealtime() - lastAt >= 60_000L) now()
    }

    /** Says whether the account in use now is still the one in use, or null where nobody is or it isn't wanted. */
    internal fun guard(): (() -> Boolean)? {
        val session = owner?.takeIf { AppSettings.cloudMinutes.value } ?: return null
        val folder = ListeningStats.folder
        return {
            Innertube.cookie == session.cookie && ListeningStats.folder == folder &&
                owner?.cookie == session.cookie && owner?.activeProfileId == session.activeProfileId
        }
    }

    /** Syncs straight away; also how the switch in Settings takes effect. */
    fun now() {
        val session = owner
        if (!this::prefs.isInitialized || session == null) return
        if (!AppSettings.cloudMinutes.value) {
            _status.value = Status.Off
            return
        }
        scope.launch {
            if (!running.tryLock()) return@launch
            lastAt = SystemClock.elapsedRealtime()
            val folder = ListeningStats.folder
            // An account switch sets the session's cookie and channel a moment
            // after it names the account. Nothing is asked under the wrong one.
            val still = guard() ?: { false }
            _status.value = Status.Working
            try {
                delay(SETTLE_MS)
                check(still()) { "account changed" }
                val here = ListeningStats.played()
                val before = state(folder) ?: ReplayCloud.State(ReplayCloud.newId())
                val account = YouTubeAccount(still)
                val after = ReplayCloud.sync(account, before, here, System.currentTimeMillis())
                prefs.edit().putString(STATE + folder, json.encodeToString(ReplayCloud.State.serializer(), after)).apply()
                if (ListeningStats.folder == folder) {
                    _status.value = Status.Done(devices(), after.syncedAt)
                    if (after.others != before.others || after.lost != before.lost) ListeningStats.peersChanged()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "count not synced: ${e.message}")
                _status.value = Status.Failed
            } finally {
                running.unlock()
            }
            // Another account came in meanwhile, and was turned away at the lock.
            if (ListeningStats.folder != folder) now()
        }
    }

    private fun state(folder: String): ReplayCloud.State? =
        prefs.getString(STATE + folder, null)?.let {
            runCatching { json.decodeFromString(ReplayCloud.State.serializer(), it) }.getOrNull()
        }

    /** The signed-in account's playlists. Nothing is written once [still] says it has changed hands. */
    private class YouTubeAccount(private val still: () -> Boolean) : ReplayCloud.Account {
        override suspend fun playlists(): List<ReplayCloud.Playlist> =
            YtMusicRepository.replayCloudPlaylists().getOrThrow().also { check(still()) { "account changed" } }

        override suspend fun rename(playlistId: String, title: String) {
            check(still()) { "account changed" }
            YtMusicRepository.renamePlaylist(playlistId, title).getOrThrow()
        }

        override suspend fun create(title: String): String {
            check(still()) { "account changed" }
            // With a song in it, so no list leaves it out for being empty.
            return YtMusicRepository.createPlaylist(title, PlaylistPrivacy.PRIVATE, listOfNotNull(ListeningStats.anySong())).getOrThrow()
        }
    }

    private fun hash(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
}
