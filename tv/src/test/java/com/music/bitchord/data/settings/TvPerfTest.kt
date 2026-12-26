package com.music.bitchord.data.settings

import com.music.bitchord.data.settings.TvPerf.Tier
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvPerfTest {
    @After
    fun back() {
        TvPrefs.performance.set("auto")
        TvPrefs.shadows.set("auto")
        TvPrefs.hiddenRows.set("")
    }

    @Test
    fun `a stick is light, a box in between, a console full`() {
        assertEquals(Tier.LITE, TvPerf.guessFor(memoryMb = 1_350, lowRam = false, cores = 4)) // a 1.5 GB stick
        assertEquals(Tier.LITE, TvPerf.guessFor(memoryMb = 3_800, lowRam = true, cores = 8))
        assertEquals(Tier.BALANCED, TvPerf.guessFor(memoryMb = 1_860, lowRam = false, cores = 4)) // 2 GB
        assertEquals(Tier.FULL, TvPerf.guessFor(memoryMb = 2_950, lowRam = false, cores = 4)) // 3 GB
    }

    @Test
    fun `a mode sets what isn't insisted on`() {
        TvPrefs.performance.set("lite")
        assertFalse(TvPerf.shadows)
        assertEquals(288, TvPerf.coverPx)
        TvPrefs.shadows.set("on")
        assertTrue(TvPerf.shadows)
        TvPrefs.performance.set("full")
        assertEquals(544, TvPerf.coverPx)
        assertEquals(1080, TvPerf.largeCoverPx)
    }

    @Test
    fun `rows are hidden by their titles and come back`() {
        TvPrefs.setRowHidden("Miksy dla Ciebie", true)
        TvPrefs.setRowHidden("Nowości", true)
        TvPrefs.setRowHidden("Nowości", true)
        assertTrue(TvPrefs.rowHidden("Nowości"))
        assertFalse(TvPrefs.rowHidden("Nowo"))
        TvPrefs.setRowHidden("Nowości", false)
        assertEquals("Miksy dla Ciebie", TvPrefs.hiddenRows.value)
    }
}
