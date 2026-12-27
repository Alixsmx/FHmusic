package com.music.bitchord.data.stats

import com.music.bitchord.auth.GoogleAccountSession
import com.music.bitchord.auth.YouTubeProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayCloudAccountTest {
    private fun session(id: String, email: String, pageId: String? = null, sync: String? = null) = GoogleAccountSession(
        accountId = id, cookie = "c$id", email = email,
        profiles = listOf(YouTubeProfile(profileId = "p", name = "Alex", pageId = pageId, dataSyncId = sync)), activeProfileId = "p",
    )

    @Test
    fun `signing in again is the same listener, another e-mail is not`() {
        val before = ReplayCloudSync.namesOf(session("cookie-1", "Alex@example.com"))
        val again = ReplayCloudSync.namesOf(session("cookie-2", "alex@example.com ", sync = "117"))
        assertTrue(before.any { it in again })
        assertTrue(before.none { it in ReplayCloudSync.namesOf(session("cookie-3", "ola@example.com")) })
    }

    @Test
    fun `an account known before its e-mail was still is`() {
        val before = ReplayCloudSync.namesOf(session("x", ""))
        assertTrue(before.any { it in ReplayCloudSync.namesOf(session("x", "alex@example.com")) })
    }

    @Test
    fun `a brand channel counts for itself`() {
        assertEquals(listOf("page:42"), ReplayCloudSync.namesOf(session("x", "alex@example.com", pageId = "42")))
    }
}
