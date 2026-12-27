package com.music.bitchord.data.innertube

import com.music.bitchord.data.model.PlaylistPrivacy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.Json

class PlaylistInfoTest {
    @Test
    fun `an owner's page says what can be changed`() {
        val page = """{"header":{"musicEditablePlaylistDetailHeaderRenderer":{"editHeader":{"musicPlaylistEditHeaderRenderer":{
            "title":{"runs":[{"text":"Impreza"}]},"description":{"runs":[{"text":"Na sobotę"}]},"privacy":"UNLISTED"}}}}}"""
        val info = InnertubeParser.parsePlaylistInfo(Json.parseToJsonElement(page))!!
        assertEquals("Impreza", info.title)
        assertEquals("Na sobotę", info.description)
        assertEquals(PlaylistPrivacy.UNLISTED, info.privacy)
    }

    @Test
    fun `somebody else's page offers nothing to change`() {
        assertNull(InnertubeParser.parsePlaylistInfo(Json.parseToJsonElement("""{"header":{}}""")))
    }
}
