package com.music.bitchord.data.stats

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.SystemClock
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.listentogether.ListenTogether
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Tells the account what plays here, and hears from it what played elsewhere — see [ListeningNow]. */
object ListeningNowSync {
    private const val TAG = "ListeningNow"
    private const val EVERY_MS = 60_000L
    private const val LIST_MS = 5 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = Mutex()
    private lateinit var prefs: SharedPreferences
    private lateinit var device: ListeningNow.Device
    private lateinit var deviceId: String
    @Volatile private var folder = ""

    private var lastId = ""
    private var lastSent = 0L
    private var lastPlaying = false
    private var listedAt = 0L

    /** What another device was playing, for as long as it is worth offering. */
    data class Offer(val entry: ListeningNow.Entry, val song: Song)

    private val _offer = MutableStateFlow<Offer?>(null)
    val offer: StateFlow<Offer?> = _offer.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("fh_listening_now", Context.MODE_PRIVATE)
        deviceId = prefs.getString("device", null) ?: ReplayCloud.newId().also { prefs.edit().putString("device", it).apply() }
        device = if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)) ListeningNow.Device.TV else ListeningNow.Device.PHONE
    }

    internal fun onAccount(folder: String) {
        if (folder == this.folder) return
        this.folder = folder
        _offer.value = null
        lastId = ""
        listedAt = 0L
    }

    /**
     * Called every few seconds of playing and at each pause. Written down when a song has settled in, when
     * it stops, and once a minute in between.
     */
    fun played(song: Song, positionMs: Long, durationMs: Long, playing: Boolean) {
        if (!this::prefs.isInitialized || !ListeningNow.canShare(song.videoId)) return
        val stopped = lastPlaying && !playing
        if (!playing && !stopped) return
        // A moment into the next song is not yet listening to it; the last one's place still stands.
        if (positionMs < 8_000 && song.videoId != lastId) return
        lastPlaying = playing
        val at = SystemClock.elapsedRealtime()
        if (!stopped && song.videoId == lastId && at - lastSent < EVERY_MS) return
        val still = ReplayCloudSync.guard() ?: return
        if (ListenTogether.state.value.inParty) return
        lastId = song.videoId
        lastSent = at
        val now = System.currentTimeMillis() / 1000
        val entry = ListeningNow.Entry(song.videoId, song.title, song.artist, positionMs / 1000, durationMs.coerceAtLeast(0) / 1000, now, deviceId, device)
        // Playing something here is an answer to whatever was on offer.
        seen(now)
        scope.launch { quietly { write(entry, still) } }
    }

    /** Looks for something to go on with. */
    fun look() {
        val still = (if (this::prefs.isInitialized) ReplayCloudSync.guard() else null) ?: return
        scope.launch {
            quietly {
                val entry = read(still) ?: return@quietly
                fun news() = still() && ListeningNow.isNews(entry, deviceId, prefs.getLong(seenKey(), 0), System.currentTimeMillis() / 1000)
                if (!news() || _offer.value?.entry == entry) return@quietly
                // The name says what it is; the cover and the rest come with the song's own station.
                val song = _offer.value?.song?.takeIf { it.videoId == entry.videoId }
                    ?: YtMusicRepository.radio(entry.videoId).getOrNull()?.firstOrNull { it.videoId == entry.videoId }
                    ?: Song(entry.videoId, entry.title, entry.artist, "https://i.ytimg.com/vi/${entry.videoId}/mqdefault.jpg")
                if (news()) _offer.value = Offer(entry, song)
            }
        }
    }

    /** The offer was taken, or waved away. */
    fun answered() {
        _offer.value?.let { seen(it.entry.at) }
    }

    private fun seen(at: Long) {
        prefs.edit().putLong(seenKey(), at).apply()
        _offer.value = null
    }

    private suspend fun read(still: () -> Boolean): ListeningNow.Entry? {
        val known = prefs.getString(playlistKey(), null)
        val title = known?.let { YtMusicRepository.playlistInfo("VL$it").getOrNull()?.title }
        title?.let(ListeningNow::parse)?.let { return it }
        return find(still)
    }

    /** The newest one on the account, going through all its playlists; its own page is asked from then on. */
    private suspend fun find(still: () -> Boolean): ListeningNow.Entry? {
        val at = SystemClock.elapsedRealtime()
        if (listedAt != 0L && at - listedAt < LIST_MS) return null
        listedAt = at
        val found = YtMusicRepository.replayCloudPlaylists().getOrThrow()
            .mapNotNull { list -> ListeningNow.parse(list.title)?.let { list.playlistId to it } }
        check(still()) { "account changed" }
        // Two devices can each have made one: all of them settle on the same.
        found.minOfOrNull { it.first }?.let { prefs.edit().putString(playlistKey(), it).apply() }
        return found.maxByOrNull { it.second.at }?.second
    }

    private suspend fun write(entry: ListeningNow.Entry, still: () -> Boolean) {
        check(still()) { "account changed" }
        if (prefs.getString(playlistKey(), null) == null) {
            listedAt = 0L
            find(still)
        }
        val title = ListeningNow.title(entry)
        val known = prefs.getString(playlistKey(), null)
        if (known != null && YtMusicRepository.renamePlaylist(known, title).isSuccess) return
        check(still()) { "account changed" }
        if (known != null) {
            // Deleted, or only out of reach: looked up again next time, before another is made.
            prefs.edit().remove(playlistKey()).apply()
            return
        }
        val made = YtMusicRepository.createPlaylist(title, PlaylistPrivacy.PRIVATE, listOf(entry.videoId)).getOrThrow()
        prefs.edit().putString(playlistKey(), made).apply()
    }

    private suspend fun quietly(work: suspend () -> Unit) {
        try {
            running.withLock { work() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "not synced: ${e.message}")
        }
    }

    private fun playlistKey() = "playlist:$folder"
    private fun seenKey() = "seen:$folder"
}
