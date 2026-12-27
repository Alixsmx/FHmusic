package com.music.bitchord

import com.music.bitchord.data.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateVersionTest {
    @Test
    fun `a tag that names no version falls back to the file's`() {
        val files = listOf("opis.txt", "FHMusic-v1.2.0_arm64-v8a.apk")
        assertEquals("1.2.0", AppUpdateChecker.versionOf("Music", files, "FHMusic-"))
        assertEquals("1.1.1", AppUpdateChecker.versionOf("v1.1.1", files, "FHMusic-"))
        assertNull(AppUpdateChecker.versionOf("Music", listOf("inny.apk"), "FHMusic-"))
    }
}
