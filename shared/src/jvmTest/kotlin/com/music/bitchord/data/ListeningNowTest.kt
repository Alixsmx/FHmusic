package com.music.bitchord.data

import com.music.bitchord.data.stats.ListeningNow
import com.music.bitchord.data.stats.ReplayCloud
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListeningNowTest {
    private val entry = ListeningNow.Entry("aB3-_567890", "NIE MOGĘ SPAĆ", "SVM!R", 34, 120, 1798365727, "aZ_", ListeningNow.Device.PHONE)

    /** The same line is in komputer/test/chmura.test.js. */
    @Test
    fun `written the same on the computer`() {
        val title = "FH Music teraz: NIE MOGĘ SPAĆ • SVM!R ~aB3-_56789000Y01u1hCE8VaZ_T"
        assertEquals(title, ListeningNow.title(entry))
        assertEquals(entry, ListeningNow.parse(title))
    }

    @Test
    fun `any name fits and comes back`() {
        val title = ListeningNow.title(entry.copy(title = "a <b> • c ".repeat(30), artist = "Ktoś ".repeat(30)))
        assertTrue(title.length <= 150)
        assertEquals(34, ListeningNow.parse(title)?.positionSec)
        assertTrue(ListeningNow.parse(title)!!.artist.startsWith("Ktoś"))
    }

    @Test
    fun `neither notebook is taken for the other and both stay out of the library`() {
        val title = ListeningNow.title(entry)
        assertTrue(ReplayCloud.isCloud(title))
        assertTrue(ReplayCloud.parse(title).isEmpty())
        assertNull(ListeningNow.parse("FH Music teraz: moja lista"))
        assertFalse(ReplayCloud.isCloud("FH Music teraz: moja lista"))
    }

    @Test
    fun `offered only on another device and only once`() {
        val now = entry.at + 60
        assertTrue(ListeningNow.isNews(entry, "inn", 0, now))
        assertFalse(ListeningNow.isNews(entry, "aZ_", 0, now))
        assertFalse(ListeningNow.isNews(entry, "inn", entry.at, now))
        assertFalse(ListeningNow.isNews(entry, "inn", 0, now + 8 * 24 * 3600))
        assertEquals(34, entry.resumeSec)
        assertEquals(0, entry.copy(positionSec = 115).resumeSec)
    }
}
