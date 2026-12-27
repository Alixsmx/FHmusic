package com.music.bitchord.data.stats

import kotlinx.serialization.Serializable

/**
 * One listening count per account, on every device signed in to it.
 *
 * It lives on the account itself, as the name of a private playlist: the one
 * thing the phone's and the TV's web session and the computer's device-code
 * session can all both list and rename. There is no server of the app's, and
 * whoever isn't signed in to the account can't see it.
 *
 * Each device owns one [Entry] and rewrites only that one, so the account's
 * count is their sum and a sync can run any number of times. The computer's
 * copy of this is komputer/chmura.js; the format has to stay the same in both.
 */
object ReplayCloud {
    private const val NAME = "FH Music Replay"
    private const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"
    private val TITLE = Regex("^FH Music Replay \\d+ min ~([0-9A-Za-z_-]*)$")
    const val ID_LENGTH = 3
    private const val ENTRY_LENGTH = 15

    /** YouTube takes 150 characters; the readable part needs up to 31. */
    const val MAX_ENTRIES = 7

    /** Minutes one device has played: ever, in [month]'s year and in [month] (counted from January 2020). */
    @Serializable
    data class Entry(val id: String, val month: Int, val all: Long, val inYear: Long, val inMonth: Long)

    /** What a device remembers between syncs, for one account. */
    @Serializable
    data class State(
        val id: String,
        /** On the account under [id] but no longer here: history this device has since dropped. */
        val lost: Entry? = null,
        val playlistId: String? = null,
        val others: List<Entry> = emptyList(),
        val syncedAt: Long = 0L,
    )

    data class Playlist(val playlistId: String, val title: String)

    /** The account's playlists, as far as this needs them. */
    interface Account {
        suspend fun playlists(): List<Playlist>
        suspend fun rename(playlistId: String, title: String)
        suspend fun create(title: String): String
    }

    fun month(year: Int, month: Int): Int = (year - 2020) * 12 + month - 1

    /** Whether a playlist is the app's own notebook, of either kind, and so nothing to show in a library. */
    fun isCloud(title: String): Boolean = isCount(title) || ListeningNow.isNow(title)

    private fun isCount(title: String): Boolean = TITLE.matches(title)

    fun newId(): String = (1..ID_LENGTH).map { DIGITS.random() }.joinToString("")

    fun title(entries: List<Entry>): String =
        "$NAME ${entries.sumOf { it.all }} min ~" + entries.joinToString("") {
            it.id + code(it.month.toLong(), 2) + code(it.all, 4) + code(it.inYear, 3) + code(it.inMonth, 3)
        }

    fun parse(title: String): List<Entry> {
        val data = TITLE.matchEntire(title)?.groupValues?.get(1) ?: return emptyList()
        return data.chunked(ENTRY_LENGTH).filter { it.length == ENTRY_LENGTH }.map {
            Entry(it.take(3), number(it, 3, 5).toInt(), number(it, 5, 9), number(it, 9, 12), number(it, 12, 15))
        }
    }

    /** [entry]'s minutes in the year and month of [now]; an older entry has none there yet. */
    fun inYear(entry: Entry, now: Int): Long = if (entry.month / 12 == now / 12) entry.inYear else 0L
    fun inMonth(entry: Entry, now: Int): Long = if (entry.month == now) entry.inMonth else 0L

    /** What this device has to say: what is [here] and what it [State.lost]. */
    fun own(state: State, here: Entry): Entry {
        val lost = state.lost ?: return here.copy(id = state.id)
        return Entry(
            state.id, here.month,
            here.all + lost.all, here.inYear + inYear(lost, here.month), here.inMonth + inMonth(lost, here.month),
        )
    }

    /** One sync: this device's entry goes up if it has changed, everybody else's come down. */
    suspend fun sync(account: Account, before: State, here: Entry, at: Long): State {
        val found = account.playlists().filter { isCount(it.title) }
            .associate { it.playlistId to parse(it.title) }
        // A list answered from before the last edit must not turn a count back.
        val known = before.others.associateBy { it.id }
        fun newest(e: Entry): Entry = known[e.id]?.takeIf { it.all > e.all } ?: e

        val stored = found.values.flatten().filter { it.id == before.id }.maxByOrNull { it.all }
        var state = before
        val now = own(state, here)
        if (stored != null && stored.all > now.all) {
            // A reinstall brought back an older history under the same id: keep what the account had.
            fun more(there: Long, mine: Long, old: Long) = (there - mine).coerceAtLeast(0L) + old
            state = state.copy(
                lost = Entry(
                    state.id, here.month,
                    more(stored.all, now.all, state.lost?.all ?: 0L),
                    more(inYear(stored, here.month), now.inYear, state.lost?.let { inYear(it, here.month) } ?: 0L),
                    more(inMonth(stored, here.month), now.inMonth, state.lost?.let { inMonth(it, here.month) } ?: 0L),
                ),
            )
        }
        val own = own(state, here)
        val target = found.entries.firstOrNull { (_, list) -> list.any { it.id == own.id } }?.key
            ?: before.playlistId?.takeIf { it in found && found.getValue(it).size < MAX_ENTRIES }
            ?: found.entries.filter { it.value.size < MAX_ENTRIES }.minByOrNull { it.key }?.key
            // Made here a moment ago and not listed yet.
            ?: before.playlistId?.takeIf { found.isEmpty() }
        var playlistId = target
        if (stored != own && own.all > 0) {
            val beside = (found[target] ?: if (target != null) before.others else emptyList())
                .filter { it.id != own.id }.map(::newest)
            val title = title(beside.take(MAX_ENTRIES - 1) + own)
            playlistId = if (target == null) account.create(title) else {
                val renamed = runCatching { account.rename(target, title) }
                // The user deleted it: forget it, and the next sync makes another.
                if (renamed.isFailure && target !in found) null else { renamed.getOrThrow(); target }
            }
        }
        val listed = found.values.flatten().filter { it.id != own.id }.map(::newest)
            .groupBy { it.id }.map { (_, same) -> same.maxBy { it.all } }
        return state.copy(
            playlistId = playlistId,
            others = if (found.isEmpty() && playlistId != null) before.others else listed,
            syncedAt = at,
        )
    }

    internal fun code(value: Long, length: Int): String {
        var left = value.coerceIn(0L, (1L shl 6 * length) - 1)
        return CharArray(length).also { for (i in length - 1 downTo 0) { it[i] = DIGITS[(left and 63).toInt()]; left = left shr 6 } }.concatToString()
    }

    internal fun number(text: String, from: Int, to: Int): Long =
        text.substring(from, to).fold(0L) { sum, c -> sum * 64 + DIGITS.indexOf(c) }
}
