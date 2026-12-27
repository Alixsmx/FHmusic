package com.music.bitchord.data.stats

/**
 * What the account was last listening to, and where in it, so that any other device can go on from there.
 *
 * Kept as [ReplayCloud] keeps its count: in the name of a private playlist on the account. The computer's
 * copy of this is komputer/ui/chmura.js; the format has to stay the same in both.
 */
object ListeningNow {
    private const val NAME = "FH Music teraz: "
    private const val LENGTH = 27
    private val TITLE = Regex("^FH Music teraz: (.*) ~([0-9A-Za-z_-]{$LENGTH})$")

    enum class Device(val code: Char, val where: String) {
        PHONE('T', "na telefonie"), TV('V', "na telewizorze"), COMPUTER('K', "na komputerze")
    }

    data class Entry(
        val videoId: String,
        val title: String,
        val artist: String,
        val positionSec: Long,
        val durationSec: Long,
        /** Seconds since 1970. */
        val at: Long,
        val deviceId: String,
        val device: Device,
    ) {
        /** Where to go on from: a song heard to its end starts over. */
        val resumeSec: Long get() = if (durationSec > 0 && positionSec >= durationSec - 10) 0 else positionSec
    }

    fun isNow(title: String): Boolean = TITLE.matches(title)

    /** Only what is on YouTube can go on elsewhere. */
    fun canShare(videoId: String): Boolean = videoId.length == 11 && videoId.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    fun title(entry: Entry): String = NAME + clean(entry.title, 60) + " • " + clean(entry.artist, 40) + " ~" + entry.videoId +
        ReplayCloud.code(entry.positionSec, 3) + ReplayCloud.code(entry.durationSec, 3) + ReplayCloud.code(entry.at, 6) +
        entry.deviceId + entry.device.code

    fun parse(title: String): Entry? {
        val (names, data) = TITLE.matchEntire(title)?.destructured ?: return null
        return Entry(
            videoId = data.take(11),
            title = names.substringBefore(" • "),
            artist = names.substringAfter(" • ", ""),
            positionSec = ReplayCloud.number(data, 11, 14),
            durationSec = ReplayCloud.number(data, 14, 17),
            at = ReplayCloud.number(data, 17, 23),
            deviceId = data.substring(23, 26),
            device = Device.entries.firstOrNull { it.code == data[26] } ?: return null,
        )
    }

    /** Whether [entry] is worth offering on [deviceId], which has seen everything up to [seen]. */
    fun isNews(entry: Entry, deviceId: String, seen: Long, now: Long): Boolean =
        entry.deviceId != deviceId && entry.at > seen && now - entry.at < 7 * 24 * 3600

    /** YouTube refuses angle brackets in a name, and the bullet is what parts the two names. */
    private fun clean(text: String, length: Int): String =
        text.map { if (it in "<>•" || it.isISOControl()) ' ' else it }.joinToString("").trim().let { if (it.length > length) it.take(length - 1).trimEnd() + "…" else it }
}
