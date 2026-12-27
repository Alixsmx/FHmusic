package com.music.bitchord.data

import com.music.bitchord.data.stats.ReplayCloud
import com.music.bitchord.data.stats.ReplayCloud.Entry
import com.music.bitchord.data.stats.ReplayCloud.State
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReplayCloudTest {
    private val now = ReplayCloud.month(2026, 12)

    private class FakeAccount : ReplayCloud.Account {
        val lists = LinkedHashMap<String, String>().apply { put("PLx", "Moja playlista") }
        var writes = 0
        var hidden = false
        override suspend fun playlists() =
            if (hidden) emptyList() else lists.map { ReplayCloud.Playlist(it.key, it.value) }
        override suspend fun rename(playlistId: String, title: String) {
            check(playlistId in lists) { "nie ma" }
            writes++; lists[playlistId] = title
        }
        override suspend fun create(title: String): String {
            writes++
            return "PL${lists.size}".also { lists[it] = title }
        }
    }

    /** A device: what it has played and what it remembers. */
    private inner class Device(id: String, var minutes: Long = 0) {
        var state = State(id)
        fun here() = Entry("", now, minutes, minutes, minutes)
        fun sync(a: FakeAccount) = runBlocking { state = ReplayCloud.sync(a, state, here(), 1) }
        val shown get() = ReplayCloud.own(state, here()).all + state.others.sumOf { it.all }
    }

    @Test
    fun `the same text as the computer writes`() {
        val entries = listOf(Entry("aZ_", 83, 500, 321, 45), Entry("0-9", 82, 1_234_567, 200_000, 44_640))
        // The same line is in komputer/test/chmura.test.js.
        assertEquals("FH Music Replay 1235067 min ~aZ_1J007q05100j0-91I4jQ7mr0AvW", ReplayCloud.title(entries))
        assertEquals(entries, ReplayCloud.parse(ReplayCloud.title(entries)))
    }

    @Test
    fun `phone 200, then the computer to 500, then the TV shows 500`() {
        val account = FakeAccount()
        val phone = Device("pho", 200).apply { sync(account) }
        val pc = Device("com").apply { sync(account) }
        assertEquals(200, pc.shown)
        pc.minutes = 300
        pc.sync(account)
        assertEquals(500, pc.shown)
        val tv = Device("tvv").apply { sync(account) }
        assertEquals(500, tv.shown)
        phone.sync(account)
        assertEquals(500, phone.shown)
        assertEquals("Moja playlista", account.lists["PLx"])
        assertEquals(2, account.lists.size)
    }

    @Test
    fun `another account has its own count`() {
        val alex = FakeAccount()
        val ola = FakeAccount()
        Device("pho", 200).sync(alex)
        assertEquals(0, Device("com").apply { sync(ola) }.shown)
        assertEquals(1, ola.lists.size)
    }

    @Test
    fun `nothing new writes nothing`() {
        val account = FakeAccount()
        val phone = Device("pho", 200)
        repeat(5) { phone.sync(account) }
        assertEquals(1, account.writes)
    }

    @Test
    fun `a list that lags neither makes a second playlist nor turns a count back`() {
        val account = FakeAccount()
        val phone = Device("pho", 200).apply { sync(account) }
        account.hidden = true
        phone.minutes = 210
        phone.sync(account)
        account.hidden = false
        assertEquals(2, account.lists.size)
        val pc = Device("com", 5).apply { sync(account) }
        val old = LinkedHashMap(account.lists)
        phone.minutes = 260
        phone.sync(account)
        pc.sync(account)
        assertEquals(265, pc.shown)
        account.lists.putAll(old)
        pc.minutes = 6
        pc.sync(account)
        assertEquals(266, pc.shown)
    }

    @Test
    fun `an old history restored under the same id loses nothing`() {
        val account = FakeAccount()
        val phone = Device("pho", 200).apply { sync(account) }
        val restored = Device("pho", 150)
        restored.sync(account)
        assertEquals(200, restored.shown)
        restored.minutes = 160
        repeat(3) { restored.sync(account) }
        assertEquals(210, restored.shown)
        assertEquals(200, phone.shown)
    }

    @Test
    fun `an eighth device gets a second playlist and all still add up`() {
        val account = FakeAccount()
        val devices = List(9) { Device("d0$it", 100) }
        devices.forEach { it.sync(account) }
        devices.forEach { it.sync(account) }
        assertTrue(devices.all { it.shown == 900L }, devices.map { it.shown }.toString())
        assertEquals(3, account.lists.size)
        assertTrue(account.lists.values.all { it.length <= 150 })
    }

    @Test
    fun `a deleted playlist is made again`() {
        val account = FakeAccount()
        val phone = Device("pho", 200).apply { sync(account) }
        account.lists.keys.removeAll { it != "PLx" }
        repeat(2) { phone.sync(account) }
        assertEquals(200, phone.shown)
        assertEquals(2, account.lists.size)
    }

    @Test
    fun `last year's and last month's minutes stay out of this one`() {
        val e = Entry("abc", ReplayCloud.month(2025, 12), 100, 90, 10)
        assertEquals(0, ReplayCloud.inYear(e, ReplayCloud.month(2026, 1)))
        assertEquals(90, ReplayCloud.inYear(e, ReplayCloud.month(2025, 12)))
        assertEquals(0, ReplayCloud.inMonth(e, ReplayCloud.month(2026, 1)))
    }
}
