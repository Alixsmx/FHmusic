package com.music.bitchord.ui.tv

import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.bitchord.data.settings.TvPrefs

/** What a colour key can do, as Settings names it. */
enum class TvKeyAction(val id: String, val title: String) {
    NONE("none", "Nic"),
    PLAY("play", "Odtwórz lub pauza"),
    NEXT("next", "Następny utwór"),
    PREVIOUS("previous", "Poprzedni utwór"),
    LIKE("like", "Ulubione"),
    SHUFFLE("shuffle", "Losowo"),
    REPEAT("repeat", "Powtarzanie"),
    PLAYER("player", "Teraz odtwarzane"),
    LYRICS("lyrics", "Pokaż lub ukryj tekst"),
    HOME("home", "Główna"),
    SEARCH("search", "Szukaj"),
    LIBRARY("library", "Biblioteka"),
    SETTINGS("settings", "Ustawienia"),
    SLEEP("sleep", "Wyłącznik czasowy 30 min"),
    AMBIENT("ambient", "Wygaszacz"),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/** The remote as the activity hears it, ahead of any page: when it was last used, and its spare keys. */
object TvRemote {
    /** `elapsedRealtime` of the last key; the resting screen counts from it. */
    var lastKeyAt by mutableLongStateOf(0L)

    /** The resting screen is up: the next key only puts it away. */
    var ambient by mutableStateOf(false)

    private var armed = false
    private val passing = setOf(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP,
        KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_MEDIA_REWIND,
    )

    /** Set by the app while it is on screen. */
    var act: ((TvKeyAction) -> Boolean)? = null

    /** What [code] is set to do; null for a key that isn't one of the spare ones. */
    fun actionFor(code: Int): TvKeyAction? = when (code) {
        KeyEvent.KEYCODE_PROG_RED -> TvKeyAction.of(TvPrefs.redKey.value)
        KeyEvent.KEYCODE_PROG_GREEN -> TvKeyAction.of(TvPrefs.greenKey.value)
        KeyEvent.KEYCODE_PROG_YELLOW -> TvKeyAction.of(TvPrefs.yellowKey.value)
        KeyEvent.KEYCODE_PROG_BLUE -> TvKeyAction.of(TvPrefs.blueKey.value)
        KeyEvent.KEYCODE_CHANNEL_UP -> if (TvPrefs.channelKeys.value == "track") TvKeyAction.NEXT else null
        KeyEvent.KEYCODE_CHANNEL_DOWN -> if (TvPrefs.channelKeys.value == "track") TvKeyAction.PREVIOUS else null
        else -> null
    }

    /** Whether the key was used here, ahead of the page. */
    fun onKey(event: KeyEvent, now: Long): Boolean {
        lastKeyAt = now
        if (ambient) {
            // The music's own keys and the volume work on without waking the screen.
            if (event.keyCode in passing) return false
            // Any other press puts the screen away and is kept from the page, its release too —
            // but not the release of the key that brought the screen up.
            if (event.action == KeyEvent.ACTION_DOWN) armed = true else if (armed) {
                armed = false
                ambient = false
            }
            return true
        }
        val action = actionFor(event.keyCode) ?: return false
        if (action == TvKeyAction.NONE) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) return act?.invoke(action) ?: false
        return true
    }
}
