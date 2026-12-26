package com.music.bitchord.ui.tv.player

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftCoverTest {
    private val n = 16

    @Test
    fun `one colour stays that colour`() {
        val flat = IntArray(n * n) { 0xFF336699.toInt() }
        assertArrayEquals(flat, averaged(flat, n, 5))
    }

    @Test
    fun `two passes leave the picture upright and an edge soft`() {
        // White above, black below.
        val halves = IntArray(n * n) { if (it / n < n / 2) -1 else 0xFF000000.toInt() }
        val soft = averaged(averaged(halves, n, 3), n, 3)
        fun red(x: Int, y: Int) = soft[y * n + x] shr 16 and 255
        assertEquals(255, red(3, 0))
        assertEquals(0, red(3, n - 1))
        assertTrue(red(3, n / 2) in 60..200)
        assertEquals(red(0, 7), red(n - 1, 7))
    }
}
