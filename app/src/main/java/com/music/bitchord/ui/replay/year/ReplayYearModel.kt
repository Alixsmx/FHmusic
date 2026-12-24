package com.music.bitchord.ui.replay.year

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.stats.ArtistFacts
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.RankedSong
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.data.stats.ReplaySummary
import com.music.bitchord.data.stats.ReplayYearData
import com.music.bitchord.ui.replay.ReplayStoryPage
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.MonthDay
import java.util.Locale
import kotlin.random.Random

/** The pages of the story, in the order they are scrolled past. */
enum class YearSlide {
    OPENER, MINUTES, PLAYS, DISTANCE, BUSIEST_DAY, WAVE, STREAK, WEEKDAYS, CLOCK, SKY, GENRES, AURA,
    ARTIST_REVEAL, TOP_ARTISTS, BUBBLES, GUESS, SONG_REVEAL, TOP_SONGS, SCRATCH, DUEL, ALBUMS, MEMORY,
    MONTHS, DISCOVERY, TYPE, ORACLE, SUMMARY;

    /**
     * How far into the page its big moment lands, in ms. The clip is started
     * early by this much, so the reveal and the chorus arrive together.
     */
    val revealAtMs: Long
        get() = when (this) {
            ARTIST_REVEAL -> 2_600L
            BUSIEST_DAY -> 1_500L
            else -> 900L
        }

    companion object {
        /** The page a card of the ordinary Replay opens the story on. */
        fun of(page: ReplayStoryPage): YearSlide = when (page) {
            ReplayStoryPage.INTRO -> OPENER
            ReplayStoryPage.MINUTES -> MINUTES
            ReplayStoryPage.ARTISTS -> ARTIST_REVEAL
            ReplayStoryPage.SONGS -> SONG_REVEAL
            ReplayStoryPage.ALBUMS -> ALBUMS
            ReplayStoryPage.GENRES -> GENRES
            ReplayStoryPage.HABITS -> CLOCK
            ReplayStoryPage.SUMMARY -> SUMMARY
        }
    }
}

/** How someone listens, for the collector card. */
enum class ListenerType { LOOPER, LOYAL, EXPLORER, COLLECTOR, MIXER }

/** The longest run of days in a row with music on each of them. */
data class Streak(val days: Int, val from: LocalDate, val to: LocalDate)

/** What the clock dial says about when someone listens. */
enum class ListeningPersonality { NIGHT_OWL, EARLY_BIRD, GOLDEN_HOUR, DAYTIME, ALL_DAY }

/**
 * Everything the year story draws, worked out once when it opens.
 *
 * Each card's song is chosen here rather than by the card so the whole run can
 * be planned together: the number-one song is kept back for its own reveal,
 * and the cards on either side of each other aren't scored by the same track.
 */
class ReplayYear(val data: ReplayYearData) {
    val year: Int get() = data.year
    private val summary get() = data.summary

    /** A calendar year, rather than a week, a month or everything. */
    val isYear: Boolean = summary.label.length == 4 && summary.label.all(Char::isDigit)

    /** What the opening page spells out: `20` / `26`, or `TEN` / `TYDZIEŃ`. */
    val words: List<String> =
        if (isYear) summary.label.chunked(2) else summary.label.uppercase(Locale("pl")).split(' ')

    val streak: Streak? = streakOf(data.dayMs)

    /** Milliseconds per day of the week, Monday first. */
    val weekdays: List<Long> = LongArray(7).also { sum ->
        data.dayMs.forEach { (day, ms) ->
            runCatching { LocalDate.parse(day) }.getOrNull()?.let { sum[it.dayOfWeek.value - 1] += ms }
        }
    }.toList()

    /** How far a walk as long as the listening would reach, at 5 km/h. */
    val km: Long = summary.minutes * 5 / 60

    /** The top song among two runners-up, shuffled the same way every time. */
    val quiz: List<RankedSong> = summary.songs.take(3).takeIf { it.size == 3 }
        ?.shuffled(Random(data.year * 31 + summary.songs.first().song.videoId.hashCode())).orEmpty()

    /** Milliseconds per week of the year, for the wave. */
    val weeks: List<Long> = LongArray(53).also { sum ->
        data.dayMs.forEach { (day, ms) ->
            runCatching { LocalDate.parse(day) }.getOrNull()?.let { sum[(it.dayOfYear - 1) / 7] += ms }
        }
    }.toList().dropLastWhile { it == 0L }

    /** The most played song outside the top five, under the scratch card. */
    val pearl: RankedSong? = summary.songs.drop(5).takeIf { it.size >= 2 }?.maxByOrNull { it.plays }

    /** Three pairs of songs from the middle of the chart, each in a shuffled order. */
    val duels: List<Pair<RankedSong, RankedSong>> = summary.songs.takeIf { it.size >= 11 }?.let { songs ->
        val random = Random(data.year)
        listOf(5 to 8, 6 to 9, 7 to 10).map { (a, b) -> if (random.nextBoolean()) songs[a] to songs[b] else songs[b] to songs[a] }
    }.orEmpty()

    /** Three covers twice over, dealt face down. */
    val tiles: List<String> = (summary.albums.mapNotNull { it.artworkUrl } + summary.songs.mapNotNull { it.song.thumbnailUrl })
        .distinct().take(3).takeIf { it.size == 3 }?.let { (it + it).shuffled(Random(data.year * 7)) }.orEmpty()

    val type: ListenerType = typeOf(summary)

    /** Which of the summary poster's colours is picked, shared with the picture that is sent. */
    var poster by mutableIntStateOf(0)

    // Before [slides]: whether the clock card is told depends on it.
    val personality: ListeningPersonality? = personalityOf(summary.hourOfDay)

    val slides: List<YearSlide> = YearSlide.entries.filter(::eligible)

    /** Each card's song, or null for one with nothing fitting to play. */
    val clips: Map<YearSlide, Song?> = planClips()

    private fun eligible(slide: YearSlide): Boolean = when (slide) {
        YearSlide.DISTANCE -> km > 0
        YearSlide.BUSIEST_DAY -> summary.busiestDay != null && summary.busiestDayMs > 0 && data.dayMs.isNotEmpty()
        YearSlide.STREAK -> (streak?.days ?: 0) >= 3
        YearSlide.WEEKDAYS -> data.dayMs.size >= 7
        YearSlide.GUESS -> quiz.isNotEmpty()
        YearSlide.PLAYS -> summary.totalPlays >= 20
        YearSlide.WAVE -> weeks.count { it > 0 } >= 3
        YearSlide.SKY -> summary.hourOfDay.count { it > 0 } >= 3
        YearSlide.AURA -> summary.genres.size >= 2
        YearSlide.BUBBLES -> summary.artists.size >= 4
        YearSlide.SCRATCH -> pearl != null
        YearSlide.DUEL -> duels.isNotEmpty()
        YearSlide.MEMORY -> tiles.isNotEmpty()
        YearSlide.TYPE -> summary.totalPlays >= 20
        YearSlide.CLOCK -> personality != null
        YearSlide.GENRES -> summary.genres.isNotEmpty()
        YearSlide.ARTIST_REVEAL -> summary.artists.isNotEmpty()
        YearSlide.TOP_ARTISTS -> summary.artists.size >= 3
        YearSlide.TOP_SONGS -> summary.songs.size >= 3
        YearSlide.ALBUMS -> summary.albums.size >= 3
        YearSlide.MONTHS -> data.monthTops.size >= 2
        else -> true
    }

    /**
     * The top five songs belong to the cards about them: the number one to its
     * own reveal and the closing summary, the two artist cards to those
     * artists' best songs, and the top-songs card to the rest of the five.
     * Every other card plays something from further down the year, each a
     * different song, so the run doesn't keep coming back to the same few.
     */
    private fun planClips(): Map<YearSlide, Song?> {
        val songs = summary.songs
        val first = songs.firstOrNull()?.song
        val top = songs.take(TOP_RESERVED).map { it.song.videoId }.toSet()
        val used = mutableSetOf<String>().apply { first?.let { add(it.videoId) } }
        fun claim(song: Song?): Song? = song?.also { used += it.videoId }
        // An artist whose only song is already taken still gets it, rather than silence.
        fun by(artist: String?): Song? = artist?.let { topSongBy(songs, it, used) ?: topSongBy(songs, it, emptySet()) }

        // The cards about the top songs and artists, which may use the top five.
        val artistReveal = claim(by(summary.artists.firstOrNull()?.title))
        val topArtists = claim(by(summary.artists.getOrNull(1)?.title))
        val topSongs = claim(songs.drop(1).take(TOP_RESERVED - 1).firstOrNull { it.song.videoId !in used }?.song)

        // Everyone else: below the top five, a different song each. A short
        // year with nothing down there falls back to the lower end of the five
        // rather than a silent card.
        val rest = songs.drop(TOP_RESERVED).map { it.song } + songs.drop(1).take(TOP_RESERVED - 1).reversed().map { it.song }
        fun free(song: Song?): Song? = song?.takeIf { it.videoId !in used && it.videoId !in top }
        fun next(): Song? = claim(rest.firstOrNull { it.videoId !in used })
        fun prefer(song: Song?): Song? = claim(free(song)) ?: next()

        val genreArtist = summary.genres.firstOrNull()?.title?.let { genre ->
            summary.artists.firstOrNull { genre in ArtistFacts.genresFor(it.title) }?.title
        }
        val topAlbum = summary.albums.firstOrNull()?.title
        fun byOutsideTop(artist: String?): Song? =
            artist?.let { topSongBy(songs, it, used + top) }

        val planned = HashMap<YearSlide, Song?>()
        planned[YearSlide.SONG_REVEAL] = first
        planned[YearSlide.SUMMARY] = first
        planned[YearSlide.ARTIST_REVEAL] = artistReveal
        planned[YearSlide.TOP_ARTISTS] = topArtists
        planned[YearSlide.TOP_SONGS] = topSongs
        // The cards with a song of their own to hand take it first, if it is
        // outside the top five; then the rest in the order they are told.
        if (YearSlide.BUSIEST_DAY in slides) planned[YearSlide.BUSIEST_DAY] = prefer(data.busiestDaySong)
        if (YearSlide.GENRES in slides) planned[YearSlide.GENRES] = prefer(byOutsideTop(genreArtist))
        if (YearSlide.ALBUMS in slides) {
            planned[YearSlide.ALBUMS] = prefer(songs.firstOrNull { it.song.albumName == topAlbum && free(it.song) != null }?.song)
        }
        if (YearSlide.MONTHS in slides) {
            planned[YearSlide.MONTHS] = prefer(data.monthTops.asReversed().firstOrNull { free(it.song.song) != null }?.song?.song)
        }
        slides.filter { it !in planned && it !in EXTRAS }.forEach { planned[it] = next() }
        // These go last and never dip into the top five: with nothing left to
        // give them, what is playing carries on over them.
        slides.filter { it in EXTRAS }.forEach { slide ->
            planned[slide] = claim(songs.drop(TOP_RESERVED).firstOrNull { it.song.videoId !in used }?.song)
        }

        return LinkedHashMap<YearSlide, Song?>().apply { slides.forEach { put(it, planned[it]) } }
    }

    companion object {
        /** A story of any other stretch, which has no days or months of its own to tell. */
        fun of(summary: ReplaySummary): ReplayYear =
            ReplayYear(ReplayYearData(LocalDate.now().year, summary, emptyMap(), emptyList(), null))

        fun streakOf(dayMs: Map<String, Long>): Streak? {
            val days = dayMs.filterValues { it > 0 }.keys
                .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()
            var best: Streak? = null
            var from = days.firstOrNull() ?: return null
            days.forEachIndexed { i, day ->
                if (i > 0 && days[i - 1].plusDays(1) != day) from = day
                val run = (day.toEpochDay() - from.toEpochDay()).toInt() + 1
                if (run > (best?.days ?: 0)) best = Streak(run, from, day)
            }
            return best
        }

        fun typeOf(summary: ReplaySummary): ListenerType {
            val repeats = summary.totalPlays.toFloat() / summary.distinctSongs.coerceAtLeast(1)
            val loyalty = (summary.artists.firstOrNull()?.ms ?: 0L).toFloat() / summary.totalMs.coerceAtLeast(1)
            return when {
                loyalty >= 0.25f -> ListenerType.LOYAL
                repeats >= 8f -> ListenerType.LOOPER
                summary.distinctArtists >= 20 && summary.distinctArtists >= summary.distinctSongs * 0.5f -> ListenerType.EXPLORER
                summary.distinctAlbums >= 60 -> ListenerType.COLLECTOR
                else -> ListenerType.MIXER
            }
        }

        /**
         * Which year's story the button opens on [today], or null when it isn't
         * up. Three times a year: the last weeks of it, the start of summer and
         * the end of the holidays.
         */
        fun yearShown(today: LocalDate): Int? = today.year.takeIf { seasonEnd(today) != null }

        /** The last day of the season [today] is in, or null between seasons. */
        fun seasonEnd(today: LocalDate): LocalDate? =
            SEASONS.firstOrNull { (from, to) -> MonthDay.from(today) in from..to }?.second?.atYear(today.year)

        private val SEASONS = listOf(
            MonthDay.of(6, 20) to MonthDay.of(6, 30),
            MonthDay.of(9, 1) to MonthDay.of(9, 5),
            MonthDay.of(11, 20) to MonthDay.of(12, 31),
        )

        /**
         * The song most played by [artist], other than any in [avoid].
         *
         * Matched on the lead name of each song's credit, the same way the
         * artist chart counts, so a feature counts for the lead and not for
         * the guest.
         */
        fun topSongBy(songs: List<RankedSong>, artist: String, avoid: Set<String>): Song? {
            val want = artist.trim().lowercase(Locale.ROOT)
            return songs.firstOrNull { ranked ->
                ranked.song.videoId !in avoid &&
                    (ListeningStats.primaryArtist(ranked.song.artist) ?: ranked.song.artist)
                        .trim().lowercase(Locale.ROOT) == want
            }?.song
        }

        /**
         * What a day's listening says about someone, from milliseconds per hour.
         *
         * A label only when a stretch of the day clearly leads: a third of the
         * listening after ten at night, or before ten in the morning, and so
         * on. Anything more even than that is all day. Null with nothing heard.
         */
        fun personalityOf(hours: List<Long>): ListeningPersonality? {
            val total = hours.sum().toDouble()
            if (total <= 0) return null
            fun share(range: IntRange) = range.sumOf { hours.getOrElse(it) { 0L } } / total
            val night = share(22..23) + share(0..3)
            val morning = share(5..9)
            val evening = share(17..21)
            val daytime = share(10..16)
            return when {
                night >= 0.30 -> ListeningPersonality.NIGHT_OWL
                morning >= 0.30 -> ListeningPersonality.EARLY_BIRD
                evening >= 0.40 -> ListeningPersonality.GOLDEN_HOUR
                daytime >= 0.50 -> ListeningPersonality.DAYTIME
                else -> ListeningPersonality.ALL_DAY
            }
        }
    }
}

/**
 * The year the button on Home offers, or null while there is none.
 *
 * Read a moment after Home appears rather than with it: Home's first frame is
 * the app opening, and a dozen month files are not worth a dropped frame of it.
 * Re-read whenever [active] comes back, so a year that grew while the app was
 * in the background is the year that opens.
 */
@Composable
fun rememberReplayYear(active: Boolean): ReplayYear? {
    var year by remember { mutableStateOf<ReplayYear?>(null) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val shown = ReplayYear.yearShown(LocalDate.now()) ?: run { year = null; return@LaunchedEffect }
        delay(HOME_SETTLE_MS)
        val data = ListeningStats.year(shown)
        year = if (data.summary.isEmpty) null else ReplayYear(data)
    }
    return year
}

/** The story of the period open on the Replay page; a year brings its days and months with it. */
@Composable
fun rememberStory(summary: ReplaySummary): ReplayYear? {
    var story by remember(summary) { mutableStateOf(if (summary.period == ReplayPeriod.THIS_YEAR) null else ReplayYear.of(summary)) }
    LaunchedEffect(summary) {
        if (story == null) story = ReplayYear(ListeningStats.year(LocalDate.now().year))
    }
    return story
}

private const val HOME_SETTLE_MS = 900L

/** Pages with no song of their own to ask for. */
internal val EXTRAS = setOf(
    YearSlide.DISTANCE, YearSlide.STREAK, YearSlide.WEEKDAYS, YearSlide.GUESS, YearSlide.TYPE, YearSlide.PLAYS,
    YearSlide.WAVE, YearSlide.SKY, YearSlide.AURA, YearSlide.BUBBLES, YearSlide.SCRATCH, YearSlide.DUEL, YearSlide.MEMORY, YearSlide.ORACLE,
)

/** How far down the chart counts as a top song, kept for the cards about them. */
private const val TOP_RESERVED = 5
