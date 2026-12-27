package com.music.bitchord.data.settings

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * One saved choice of the TV app. It is snapshot state: whatever composable or
 * draw pass reads [value] follows a change by itself, with no flow to collect.
 */
class TvPref<T : Any> internal constructor(val key: String, val default: T) {
    var value: T by mutableStateOf(default)
        private set

    fun set(next: T) {
        value = next
        TvPrefs.store?.edit()?.apply {
            when (next) {
                is Boolean -> putBoolean(key, next)
                is Int -> putInt(key, next)
                is Float -> putFloat(key, next)
                else -> putString(key, next.toString())
            }
        }?.apply()
    }

    @Suppress("UNCHECKED_CAST")
    internal fun load(from: SharedPreferences) {
        // A key left by another type of an older build falls back to the default.
        value = runCatching {
            when (default) {
                is Boolean -> from.getBoolean(key, default)
                is Int -> from.getInt(key, default)
                is Float -> from.getFloat(key, default)
                else -> from.getString(key, default.toString())
            } as T
        }.getOrDefault(default)
    }
}

/**
 * The TV app's look, speed and remote settings, beside the older ones in
 * [TvSettings] and in the same file, under `tvx_` keys.
 */
object TvPrefs {
    internal var store: SharedPreferences? = null
    private val all = mutableListOf<TvPref<*>>()

    private fun <T : Any> pref(key: String, default: T) = TvPref("tvx_$key", default).also { all += it }

    // ── Speed ──
    /** "auto", "lite", "balanced" or "full"; see [TvPerf]. */
    val performance = pref("performance", "auto")
    /** For each: "auto" follows [TvPerf], "on" and "off" insist. */
    val shadows = pref("shadows", "auto")
    val lyricsBlur = pref("lyrics_blur", "auto")
    val canvas = pref("canvas", "auto")
    val artwork = pref("artwork", "auto")
    /** Percent of the app's memory for covers; 0 follows [TvPerf]. */
    val coverMemory = pref("cover_memory", 0)

    // ── Look ──
    val accent = pref("accent", "white")
    val font = pref("font", "sf_pro")
    val corners = pref("corners", 10)
    val cardSize = pref("card_size", 1f)
    val cardGap = pref("card_gap", 16)
    val captions = pref("captions", "full")
    val focusStyle = pref("focus_style", "lift")
    val focusGrowth = pref("focus_growth", 1f)
    val tint = pref("tint", 55)
    val glass = pref("glass", 1f)
    /** The light along the top edge of a button, 0..2. */
    val rim = pref("rim", 1f)
    /** A name under the player's round buttons, icons on the bar. */
    val buttonNames = pref("button_names", true)
    val barIcons = pref("bar_icons", true)

    // ── Motion and background ──
    val intro = pref("intro", "split")
    val introTime = pref("intro_time", 0.9f)
    val pageTurn = pref("page_turn", "fade")
    val sky = pref("sky", "off")
    val skyPower = pref("sky_power", 60)

    // ── Bar and pages ──
    val startPage = pref("start_page", "HOME")
    val clock = pref("clock", "off")
    val barAlways = pref("bar_always", false)
    val showExplore = pref("show_explore", true)
    val showLibrary = pref("show_library", true)
    val showNowPlaying = pref("show_now_playing", true)
    val switchOnFocus = pref("switch_on_focus", true)

    // ── Home ──
    val bigFirstRow = pref("big_first_row", true)
    val recentFirst = pref("recent_first", false)
    /** Titles of Home's rows that are hidden, one a line. */
    val hiddenRows = pref("hidden_rows", "")

    // ── Player ──
    val controlsTimeout = pref("controls_timeout", 5)
    val coverScale = pref("cover_scale", 1f)
    val coverShape = pref("cover_shape", "rounded")
    val coverSide = pref("cover_side", "left")
    val dim = pref("player_dim", 22)
    val playerClock = pref("player_clock", false)
    val remaining = pref("remaining", true)
    val lyricSize = pref("lyric_size", 1f)
    val lyricsOpen = pref("lyrics_open", true)
    val titleUnderCover = pref("title_under_cover", true)

    // ── Remote ──
    val scrubStep = pref("scrub_step", 10)
    val stageArrows = pref("stage_arrows", "track")
    val redKey = pref("key_red", "like")
    val greenKey = pref("key_green", "shuffle")
    val yellowKey = pref("key_yellow", "player")
    val blueKey = pref("key_blue", "search")
    val channelKeys = pref("key_channel", "track")
    val digits = pref("key_digits", true)

    // ── Starting, leaving and resting ──
    val resume = pref("resume", false)
    val confirmExit = pref("confirm_exit", false)
    val playAfterExit = pref("play_after_exit", false)
    val ambientAfter = pref("ambient_after", 0)
    val ambientStyle = pref("ambient_style", "cover")
    val keepAwake = pref("keep_awake", false)

    fun init(context: Context) = init(context.getSharedPreferences("bitchord_settings", Context.MODE_PRIVATE))

    fun init(preferences: SharedPreferences) {
        store = preferences
        all.forEach { it.load(preferences) }
    }

    /** Every setting here back to how it came. */
    fun reset() {
        val prefs = store ?: return
        prefs.edit().apply { all.forEach { remove(it.key) } }.apply()
        all.forEach { it.load(prefs) }
    }

    fun rowHidden(title: String): Boolean = title in hiddenRows.value.split('\n')

    fun setRowHidden(title: String, hidden: Boolean) {
        val now = hiddenRows.value.split('\n').filter { it.isNotBlank() && it != title }
        hiddenRows.set((if (hidden) now + title else now).joinToString("\n"))
    }
}

/**
 * How much this TV can carry. Most TVs and sticks have four slow cores and 1 to
 * 2 GB of memory, a few boxes have far more, so what is heavy — shadows, blur,
 * looping covers, large pictures — follows what the device is rather than one
 * setting for all. [TvPrefs.performance] overrules the guess.
 */
object TvPerf {
    enum class Tier { LITE, BALANCED, FULL }

    private var guess by mutableStateOf(Tier.BALANCED)

    fun init(context: Context) {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val info = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        guess = guessFor(info.totalMem / (1024 * 1024), manager.isLowRamDevice, Runtime.getRuntime().availableProcessors())
    }

    /** [memoryMb] is what Android reports: some 10 to 15% less than on the box. */
    internal fun guessFor(memoryMb: Long, lowRam: Boolean, cores: Int): Tier = when {
        lowRam || memoryMb < 1_750 || cores < 4 -> Tier.LITE
        memoryMb < 2_900 -> Tier.BALANCED
        else -> Tier.FULL
    }

    val tier: Tier
        get() = when (TvPrefs.performance.value) {
            "lite" -> Tier.LITE
            "balanced" -> Tier.BALANCED
            "full" -> Tier.FULL
            else -> guess
        }

    /** Springs, fades and growth; without them focus still shows, at once. */
    val lively: Boolean get() = tier != Tier.LITE && !AppSettings.reduceAnimation.value

    val shadows: Boolean get() = wanted(TvPrefs.shadows, tier == Tier.FULL)
    val lyricsBlur: Boolean get() = wanted(TvPrefs.lyricsBlur, tier == Tier.FULL)
    val canvas: Boolean get() = wanted(TvPrefs.canvas, tier != Tier.LITE)

    /** Looping covers, in frames a second. */
    val canvasFrames: Int get() = if (tier == Tier.FULL) 30 else if (tier == Tier.BALANCED) 24 else 15

    /** The background's drift, in frames a second. */
    val skyFrames: Int get() = if (tier == Tier.FULL) 30 else if (tier == Tier.BALANCED) 20 else 12

    /** A card's cover, in pixels: a 131 dp card is 262 across on a 1080p TV. */
    val coverPx: Int
        get() = when (TvPrefs.artwork.value) {
            "small" -> 226
            "medium" -> 360
            "large" -> 544
            else -> if (tier == Tier.FULL) 544 else if (tier == Tier.BALANCED) 360 else 288
        }

    /** The player's large cover. */
    val largeCoverPx: Int get() = if (coverPx >= 544) 1080 else if (coverPx >= 360) 720 else 544

    /** Percent of the app's memory for covers. */
    val coverMemory: Int
        get() = TvPrefs.coverMemory.value.takeIf { it > 0 } ?: if (tier == Tier.LITE) 12 else if (tier == Tier.BALANCED) 18 else 25

    private fun wanted(pref: TvPref<String>, auto: Boolean) = when (pref.value) {
        "on" -> true
        "off" -> false
        else -> auto
    }
}
