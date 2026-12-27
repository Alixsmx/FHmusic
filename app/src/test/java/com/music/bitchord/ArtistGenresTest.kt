package com.music.bitchord

import com.music.bitchord.data.stats.ArtistFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Genres for the Replay, read from a MusicBrainz artist search. */
class ArtistGenresTest {

    private fun artist(name: String, vararg tags: Pair<String, Int>, aliases: List<String> = emptyList()) =
        """{"name":"$name","sort-name":"$name",""" +
            """"aliases":[${aliases.joinToString(",") { """{"name":"$it"}""" }}],""" +
            """"tags":[${tags.joinToString(",") { (tag, count) -> """{"name":"$tag","count":$count}""" }}]}"""

    private fun search(vararg artists: String) = """{"artists":[${artists.joinToString(",")}]}"""

    @Test
    fun `most voted genres first, non-genres dropped`() {
        val body = search(
            artist("Radiohead", "british" to 40, "rock" to 10, "alternative rock" to 30, "seen live" to 50),
        )
        assertEquals(listOf("Alternative Rock", "Rock"), ArtistFacts.genresFromMusicBrainz(body, "radiohead"))
    }

    @Test
    fun `somebody else with a similar name is not used`() {
        val body = search(artist("Radiohead Tribute Band", "rock" to 5))
        assertTrue(ArtistFacts.genresFromMusicBrainz(body, "Radiohead").isEmpty())
    }

    @Test
    fun `an alias is the same artist`() {
        val body = search(artist("Ye", "hip hop" to 9, aliases = listOf("Kanye West")))
        assertEquals(listOf("Hip-Hop"), ArtistFacts.genresFromMusicBrainz(body, "Kanye West"))
    }

    @Test
    fun `nothing usable in the response gives nothing`() {
        assertTrue(ArtistFacts.genresFromMusicBrainz("""{"artists":[]}""", "x").isEmpty())
        assertTrue(ArtistFacts.genresFromMusicBrainz("not json", "x").isEmpty())
    }

    @Test
    fun `quotes in a name can't break out of the phrase`() {
        assertEquals("""artist:"The \"Band\""""", ArtistFacts.musicBrainzQuery(""" The "Band" """))
    }

    // ── The two shops, and the titles ───────────────────────────────────────

    private fun song(artist: String, genre: String) = """{"wrapperType":"track","kind":"song","artistName":"$artist","trackName":"x","primaryGenreName":"$genre"}"""

    @Test
    fun `Apple's commonest shelf for the artist's own songs`() {
        val body = """{"resultCount":4,"results":[${listOf(
            song("SVM!R", "Hip-Hop/Rap"), song("SVM!R & Jonatan", "Hip-Hop/Rap"), song("SVM!R", "Dance"), song("Samir Band", "Country"),
        ).joinToString(",")}]}"""
        assertEquals("Hip-Hop", ArtistFacts.genresFromApple(body, "SVM!R").first())
        assertEquals("Hip-Hop", ArtistFacts.genresFromApple(body, "Jonatan").first())
        assertTrue(ArtistFacts.genresFromApple(body, "Samir").isEmpty())
        assertTrue(ArtistFacts.genresFromApple("""{"resultCount":0,"results":[]}""", "x").isEmpty())
        assertTrue(ArtistFacts.genresFromApple("<html>", "x").isEmpty())
    }

    @Test
    fun `Deezer's own albums and their genres`() {
        val search = """{"data":[{"id":11,"title":"A","artist":{"id":1,"name":"Kizo"}},{"id":12,"title":"B","artist":{"id":2,"name":"Kizomba Hits"}}],"total":2}"""
        assertEquals(listOf(11L), ArtistFacts.albumsFromDeezer(search, "kizo"))
        assertEquals(listOf("Hip-Hop"), ArtistFacts.genresFromDeezer("""{"id":11,"genres":{"data":[{"id":116,"name":"Rap/Hip Hop"}]}}"""))
        assertTrue(ArtistFacts.genresFromDeezer("""{"error":{"code":800}}""").isEmpty())
        assertTrue(ArtistFacts.albumsFromDeezer("""{"error":{}}""", "x").isEmpty())
    }

    @Test
    fun `sets off YouTube say what they are`() {
        assertEquals("Klubowa", ArtistFacts.genreFromTitles("DJ KAMSU", listOf("🚜⛔OPOROWY SECIK ⛔🚜SKŁADANKA VOL.84")))
        assertEquals("Świąteczna", ArtistFacts.genreFromTitles("Mała Armia Janosika", listOf("Wśród nocnej ciszy - kolęda")))
        assertEquals("Disco polo", ArtistFacts.genreFromTitles("Ktoś", listOf("Największe hity disco polo 2026 mix")))
        assertEquals(null, ArtistFacts.genreFromTitles("Gibbs", listOf("Piękny świat", "Setki dni", "Mixtura")))
    }

    @Test
    fun `rap and hip-hop are one row, and Polish names are used`() {
        assertEquals(setOf("Hip-Hop"), listOf("Rap", "Hip-Hop", "Boom Bap").map(ArtistFacts::displayed).toSet())
        assertEquals("Elektroniczna", ArtistFacts.displayed("Electronic"))
        assertEquals("Indie Pop", ArtistFacts.displayed("Indie Pop"))
    }
}
