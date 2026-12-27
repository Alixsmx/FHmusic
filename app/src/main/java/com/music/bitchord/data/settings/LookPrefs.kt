package com.music.bitchord.data.settings

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** One saved choice, read as state: whatever draws with it redraws as it changes. */
class LookPref<T : Any> internal constructor(private val key: String, val default: T) {
    var value: T by mutableStateOf(default)
        private set

    fun set(new: T) {
        if (new == value) return
        value = new
        LookPrefs.write(key, new)
    }

    @Suppress("UNCHECKED_CAST")
    internal fun read(prefs: SharedPreferences) {
        // A value of another type, from another build, is as good as none.
        value = runCatching {
            when (default) {
                is Boolean -> prefs.getBoolean(key, default) as T
                is Float -> prefs.getFloat(key, default) as T
                is Int -> prefs.getInt(key, default) as T
                else -> prefs.getString(key, null) as T? ?: default
            }
        }.getOrDefault(default)
    }
}

/** How the phone app looks and moves: the glass, the bar, the pages. */
object LookPrefs {
    private var prefs: SharedPreferences? = null
    private val all = mutableListOf<LookPref<*>>()
    private fun <T : Any> pref(key: String, default: T) = LookPref("look_$key", default).also { all += it }

    // ── Liquid Glass; the defaults are the glass as it always was ──
    /** How much of the glass's own colour covers what is behind it, 0..1. */
    val glassFill = pref("glass_fill", 0.4f)
    /** Blur radius, in dp. */
    val glassBlur = pref("glass_blur", 8f)
    /** How far the edge bends what is behind it, 0..1. */
    val glassBend = pref("glass_bend", 0.5f)
    /** How wide the bent edge is, 0..1. */
    val glassDepth = pref("glass_depth", 0.5f)
    /** Colour saturation of what shows through: 0 grey, 1 usual, 2 vivid. */
    val glassColor = pref("glass_color", 1f)
    /** The rim's brightness, 0..2. */
    val glassRim = pref("glass_rim", 1f)
    /** The rim's width, in dp. */
    val glassRimWidth = pref("glass_rim_width", 0.5f)
    /** Where the light comes from, in degrees. */
    val glassLight = pref("glass_light", 45f)
    /** "light": lit from one side, "even": the same all round, "none". */
    val glassRimStyle = pref("glass_rim_style", "light")
    /** Rainbow fringe on the bent edge. */
    val glassPrism = pref("glass_prism", true)
    /** 0..3 times the usual shadow. */
    val glassShadow = pref("glass_shadow", 1f)
    /** "auto", "black", "white", "red", "blue", "violet". */
    val glassTint = pref("glass_tint", "auto")

    val glass: List<LookPref<*>> = all.toList()

    // ── Layout and motion ──
    /** 0 Home, 1 Explore, 2 Radio, 3 Library, 4 Search. */
    val startTab = pref("start_tab", 0)
    val tabLabels = pref("tab_labels", true)
    val foldBar = pref("fold_bar", true)
    /** "smooth", "fast", "none". */
    val pages = pref("pages", "smooth")
    /** The curtain that falls with the logo as the app opens, and in how many seconds. */
    val intro = pref("intro", true)
    val introTime = pref("intro_time", 0.9f)
    /** Counts the times Settings asks to see it. */
    var introShown by mutableIntStateOf(0)
    /** "slim", "full", "none". */
    val replayPanel = pref("replay_panel", "slim")
    /** How much of the top song's colour washes the Replay page: "black", "soft", "full". */
    val replayColor = pref("replay_color", "soft")
    /** The year's Replay button beside the mark on Home, in its season. */
    val replayButton = pref("replay_button", true)
    /** The Santa cap on the mark on Home, over the holidays. */
    val santa = pref("santa", true)
    val scale = pref("scale", 1f)

    fun init(prefs: SharedPreferences) {
        this.prefs = prefs
        all.forEach { it.read(prefs) }
    }

    internal fun write(key: String, value: Any) {
        val edit = prefs?.edit() ?: return
        when (value) {
            is Boolean -> edit.putBoolean(key, value)
            is Float -> edit.putFloat(key, value)
            is Int -> edit.putInt(key, value)
            else -> edit.putString(key, value.toString())
        }
        edit.apply()
    }

    fun <T : Any> reset(pref: LookPref<T>) = pref.set(pref.default)

    /** Glass as a whole, by name. Every one of these sets every slider. */
    enum class Glass(val title: String, val fill: Float, val blur: Float, val bend: Float, val depth: Float, val color: Float, val rim: Float, val rimWidth: Float, val shadow: Float) {
        USUAL("Zwykłe", 0.4f, 8f, 0.5f, 0.5f, 1f, 1f, 0.5f, 1f),
        CLEAR("Przezroczyste", 0.08f, 2f, 0.65f, 0.5f, 1.2f, 1.2f, 0.6f, 0.6f),
        MILK("Mleczne", 0.55f, 22f, 0.2f, 0.3f, 0.8f, 0.7f, 0.5f, 1f),
        THICK("Grube", 0.25f, 5f, 1f, 1f, 1.3f, 1.6f, 1.2f, 1.8f),
        MINIMAL("Minimalne", 0.7f, 12f, 0f, 0f, 0.6f, 0.35f, 0.5f, 0.3f),
        ;

        fun apply() {
            glassFill.set(fill); glassBlur.set(blur); glassBend.set(bend); glassDepth.set(depth); glassColor.set(color)
            glassRim.set(rim); glassRimWidth.set(rimWidth); glassShadow.set(shadow)
        }

        val active: Boolean
            get() = glassFill.value == fill && glassBlur.value == blur && glassBend.value == bend && glassDepth.value == depth &&
                glassColor.value == color && glassRim.value == rim && glassRimWidth.value == rimWidth && glassShadow.value == shadow
    }

    fun resetGlass() = glass.forEach { reset(it) }
}
