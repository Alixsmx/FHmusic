package com.music.bitchord.ui.tv.personalization

import java.text.BreakIterator

enum class AppThemeOption(
    val id: String,
    val title: String,
    val description: String,
) {
    DYNAMIC_ARTWORK(
        id = "dynamic_artwork",
        title = "Okładka",
        description = "Ciemno, z lekkim kolorem okładki.",
    ),
    MIDNIGHT(
        id = "midnight",
        title = "Północ",
        description = "Głęboki granat w tle.",
    ),
    PURE_BLACK(
        id = "pure_black",
        title = "Czysta czerń",
        description = "Prawdziwa czerń na ekrany OLED.",
    ),
    SAPPHIRE(
        id = "sapphire",
        title = "Szafir",
        description = "Ciemny błękit.",
    ),
    VIOLET(
        id = "violet",
        title = "Fiolet",
        description = "Głęboki fiolet.",
    ),
    WINE(
        id = "wine",
        title = "Wino",
        description = "Ciemna czerwień.",
    ),
    SUNSET(
        id = "sunset",
        title = "Zachód słońca",
        description = "Od rdzy po noc.",
    ),
    COFFEE(
        id = "coffee",
        title = "Kawa",
        description = "Ciepły brąz.",
    ),
    STEEL(
        id = "steel",
        title = "Stal",
        description = "Chłodna szarość.",
    ),
    GRAPHITE(
        id = "graphite",
        title = "Grafit",
        description = "Szarość bez koloru okładki.",
    ),
    ;

    companion object {
        fun fromId(id: String?): AppThemeOption = when (id?.lowercase()) {
            "midnight" -> MIDNIGHT
            "pure_black", "oled" -> PURE_BLACK
            else -> entries.firstOrNull { it.id == id?.lowercase() } ?: DYNAMIC_ARTWORK
        }
    }
}

sealed class NicknameValidationResult {
    data object Valid : NicknameValidationResult()
    data class Invalid(val reason: String) : NicknameValidationResult()
}

object NicknamePolicy {
    const val MIN_GRAPHEMES = 1
    const val MAX_GRAPHEMES = 24
    const val DEFAULT_NICKNAME = "Słuchacz"

    fun validate(raw: String): NicknameValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return NicknameValidationResult.Invalid("Nazwa nie może być pusta")
        }
        if (trimmed.contains('\n') || trimmed.contains('\r') || trimmed.contains('\t')) {
            return NicknameValidationResult.Invalid("Nazwa musi być w jednej linii")
        }
        val count = getGraphemeCount(trimmed)
        if (count > MAX_GRAPHEMES) {
            return NicknameValidationResult.Invalid("Najwyżej 24 znaki ($count/$MAX_GRAPHEMES)")
        }
        return NicknameValidationResult.Valid
    }

    fun getGraphemeCount(text: String): Int {
        if (text.isEmpty()) return 0
        val it = BreakIterator.getCharacterInstance()
        it.setText(text)
        var count = 0
        while (it.next() != BreakIterator.DONE) {
            count++
        }
        return count
    }

    /**
     * Unicode-safe backspace that deletes exactly one grapheme cluster before cursor without splitting emoji.
     */
    fun deletePreviousGrapheme(text: String, cursorIndex: Int): Pair<String, Int> {
        if (text.isEmpty() || cursorIndex <= 0) return Pair(text, cursorIndex)
        val it = BreakIterator.getCharacterInstance()
        it.setText(text)
        val prevBoundary = it.preceding(cursorIndex)
        if (prevBoundary == BreakIterator.DONE) return Pair(text, cursorIndex)
        val newText = text.substring(0, prevBoundary) + text.substring(cursorIndex)
        return Pair(newText, prevBoundary)
    }

    /**
     * Unicode-safe cursor movement to the left by one grapheme cluster.
     */
    fun moveCursorLeft(text: String, cursorIndex: Int): Int {
        if (text.isEmpty() || cursorIndex <= 0) return 0
        val it = BreakIterator.getCharacterInstance()
        it.setText(text)
        val prev = it.preceding(cursorIndex)
        return if (prev != BreakIterator.DONE) prev else 0
    }

    /**
     * Unicode-safe cursor movement to the right by one grapheme cluster.
     */
    fun moveCursorRight(text: String, cursorIndex: Int): Int {
        if (text.isEmpty() || cursorIndex >= text.length) return text.length
        val it = BreakIterator.getCharacterInstance()
        it.setText(text)
        val next = it.following(cursorIndex)
        return if (next != BreakIterator.DONE) next else text.length
    }
}
