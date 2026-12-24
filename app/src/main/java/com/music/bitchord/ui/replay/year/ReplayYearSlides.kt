package com.music.bitchord.ui.replay.year

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.replay.Cover
import com.music.bitchord.ui.replay.HeadlineRun
import com.music.bitchord.ui.replay.ReplayRow
import com.music.bitchord.ui.replay.artistRows
import com.music.bitchord.ui.replay.formatDay
import com.music.bitchord.ui.replay.grouped
import com.music.bitchord.ui.replay.songRows
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ── Colour ──────────────────────────────────────────────────────────────────

private val Ink = Color(0xFFF6F4FB)

private fun look(paper: Long, pop: Long, warm: Long, cool: Long) = Look(Color(paper), Ink, Color(pop), Color(warm), Color(cool))

private val Ember = look(0xFF110907, 0xFFFF5530, 0xFFA3280F, 0xFFFFB199)
private val Sea = look(0xFF060C12, 0xFF45B8F5, 0xFF12557F, 0xFFB4E3FF)
private val Moss = look(0xFF070D0A, 0xFF5BD98A, 0xFF1C6B40, 0xFFC2F5D3)
private val Dusk = look(0xFF100811, 0xFFFF7DB8, 0xFF8A2A5C, 0xFFFFCDE3)
private val Gold = look(0xFF0F0B05, 0xFFFFBE2E, 0xFF8A6010, 0xFFFFE3A3)
private val Night = look(0xFF08080D, 0xFF8C95FF, 0xFF3A41A6, 0xFFD3D6FF)

/** What the summary poster can be made in. */
internal val PosterLooks = listOf(Night, Ember, Sea, Gold, Dusk, Moss)

private val Looks = mapOf(
    YearSlide.OPENER to Night, YearSlide.MINUTES to Ember, YearSlide.PLAYS to Sea, YearSlide.DISTANCE to Moss,
    YearSlide.BUSIEST_DAY to Night, YearSlide.WAVE to Dusk, YearSlide.STREAK to Gold, YearSlide.WEEKDAYS to Sea,
    YearSlide.CLOCK to Ember, YearSlide.SKY to Night, YearSlide.GENRES to Dusk, YearSlide.AURA to Night,
    YearSlide.ARTIST_REVEAL to Gold, YearSlide.TOP_ARTISTS to Sea, YearSlide.BUBBLES to Moss, YearSlide.GUESS to Dusk,
    YearSlide.SONG_REVEAL to Ember, YearSlide.TOP_SONGS to Night, YearSlide.SCRATCH to Gold, YearSlide.DUEL to Ember,
    YearSlide.ALBUMS to Moss, YearSlide.MEMORY to Sea, YearSlide.MONTHS to Dusk, YearSlide.DISCOVERY to Night,
    YearSlide.TYPE to Ember, YearSlide.ORACLE to Dusk,
)

internal fun YearSlide.look(year: ReplayYear): Look = Looks[this] ?: PosterLooks[year.poster % PosterLooks.size]

private val Polish = Locale("pl")

/** `48213` as `48 213`. */
private fun spaced(value: Long) = grouped(value)

// ── The page ────────────────────────────────────────────────────────────────

@Composable
fun YearSlideContent(slide: YearSlide, year: ReplayYear) {
    val look = slide.look(year)
    Box(Modifier.fillMaxSize().background(look.paper)) {
        when (slide) {
            YearSlide.OPENER -> Opener(year, look)
            YearSlide.MINUTES -> Minutes(year, look)
            YearSlide.DISTANCE -> Distance(year, look)
            YearSlide.BUSIEST_DAY -> BusiestDay(year, look)
            YearSlide.STREAK -> StreakPage(year, look)
            YearSlide.WEEKDAYS -> Weekdays(year, look)
            YearSlide.CLOCK -> Clock(year, look)
            YearSlide.GENRES -> Genres(year, look)
            YearSlide.ARTIST_REVEAL -> ArtistReveal(year, look)
            YearSlide.TOP_ARTISTS -> Race(stringResource(R.string.replay_year_top_artists), year.data.summary.artistRows(5), look)
            YearSlide.GUESS -> Guess(year, look)
            YearSlide.SONG_REVEAL -> SongReveal(year, look)
            YearSlide.TOP_SONGS -> Ranks(stringResource(R.string.replay_year_top_songs), year.data.summary.songRows(5).drop(1), look)
            YearSlide.ALBUMS -> Crate(year, look)
            YearSlide.MONTHS -> Months(year, look)
            YearSlide.DISCOVERY -> Discovery(year, look)
            YearSlide.TYPE -> TypeCard(year, look)
            YearSlide.PLAYS -> Plays(year, look)
            YearSlide.WAVE -> Wave(year, look)
            YearSlide.SKY -> Sky(year, look)
            YearSlide.AURA -> Aura(year, look)
            YearSlide.BUBBLES -> Bubbles(year, look)
            YearSlide.SCRATCH -> Scratch(year, look)
            YearSlide.DUEL -> Duel(year, look)
            YearSlide.MEMORY -> Memory(year, look)
            YearSlide.ORACLE -> Oracle(look)
            YearSlide.SUMMARY -> Summary(year, look)
        }
    }
}

/** The page's column, clear of the bars and the buttons. */
@Composable
internal fun Page(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().padding(LocalStoryInsets.current), content = content)

/** The line that sets a page up. `*word*` is the part said loudest. */
@Composable
internal fun LeadLine(text: String, look: Look, start: Long = 80) = KineticText(
    text.split('*').mapIndexed { i, part -> HeadlineRun(part, bold = i % 2 == 1) },
    start = start,
    style = Lead,
    color = look.ink,
)

@Composable
internal fun NoteLine(text: String, look: Look, start: Long, modifier: Modifier = Modifier) {
    val clock = LocalSlideClock.current
    Text(text, style = Note, color = look.ink, modifier = modifier.enter(clock, start, fromY = 22.dp))
}

/** Something drawn behind a page, edge to edge. */
@Composable
internal fun Backdrop(draw: DrawScope.(t: Float, scroll: Float) -> Unit) {
    val clock = LocalSlideClock.current
    val offset = LocalPageOffset.current
    Spacer(Modifier.fillMaxSize().drawBehind { draw(if (clock.reduceMotion) STILL_AT_MS else clock.elapsed(), if (clock.reduceMotion) 0f else offset()) })
}

// ── Pages ───────────────────────────────────────────────────────────────────

@Composable
private fun Opener(year: ReplayYear, look: Look) {
    val reveal = YearSlide.OPENER.revealAtMs
    val top = year.words.take(1)
    val bottom = year.words.drop(1)
    Page {
        PosterText({ top }, 200, { look.ink }, Modifier.fillMaxWidth().weight(1f), gravity = 1f, haptic = Haptic.Slam)
        // The three strokes of the mark, sounding between the two halves.
        val clock = LocalSlideClock.current
        Spacer(
            Modifier.fillMaxWidth().height(148.dp).padding(vertical = 14.dp).drawBehind {
                val t = if (clock.reduceMotion) STILL_AT_MS else clock.elapsed()
                for (i in 0 until 3) {
                    val drawn = easeOutCubic(window(t, 420L + i * 130L, 800))
                    if (drawn <= 0f) continue
                    val half = size.width / 2f * (1f - i * 0.17f) - 8.dp.toPx()
                    val y = size.height * (0.24f + i * 0.33f)
                    val path = Path()
                    val points = 48
                    for (k in 0..points) {
                        val u = k / points.toFloat() * 2f - 1f
                        val sound = if (clock.reduceMotion) 0f else sin(t / 190f + u * 7f + i) * 5.dp.toPx() * (1f - u * u)
                        val x = center.x + u * half
                        val py = y - (1f - u * u) * 26.dp.toPx() + 13.dp.toPx() + sound
                        if (k == 0) path.moveTo(x, py) else path.lineTo(x, py)
                    }
                    val part = Path()
                    PathMeasure().apply { setPath(path, false) }.let { it.getSegment(0f, it.length * drawn, part) }
                    drawPath(part, look.pop, style = Stroke((15 - i * 2).dp.toPx(), cap = StrokeCap.Round))
                }
            },
        )
        if (bottom.isNotEmpty()) {
            PosterText({ bottom }, 480, { look.ink }, Modifier.fillMaxWidth().weight(1f), haptic = Haptic.Slam)
        }
        Spacer(Modifier.height(18.dp))
        LeadLine(stringResource(if (year.isYear) R.string.replay_opener_year else R.string.replay_opener_other), look, reveal + 200)
    }
}

@Composable
private fun Minutes(year: ReplayYear, look: Look) {
    val summary = year.data.summary
    val reveal = YearSlide.MINUTES.revealAtMs
    val landed = reveal + COUNT_MS
    // A record too big for the page, turning behind the figure.
    Backdrop { t, scroll ->
        val middle = Offset(size.width * 0.86f, size.height * (0.8f + scroll * 0.25f))
        val grown = easeOutCubic(window(t, 0, 1_100))
        for (i in 1..13) {
            drawCircle(look.ink.copy(alpha = 0.13f), size.width * (0.1f + i * 0.085f) * grown, middle, style = Stroke(2.dp.toPx()))
        }
        rotate(t * 0.05f, middle) {
            for (i in 0..5) {
                val r = size.width * (0.35f + i * 0.13f) * grown
                drawArc(
                    look.pop.copy(alpha = 0.85f), i * 61f, 26f + i * 7f, false,
                    Offset(middle.x - r, middle.y - r), Size(r * 2, r * 2), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
    val figure = rememberCounter(summary.minutes, reveal, COUNT_MS)
    val clock = LocalSlideClock.current
    Page {
        LeadLine(stringResource(R.string.replay_minutes_lead), look)
        Spacer(Modifier.height(22.dp))
        PosterText(
            figure, reveal - 200, { look.ink }, Modifier.fillMaxWidth().weight(1f).shake(clock, landed),
            haptic = null, said = spaced(summary.minutes),
        )
        Spacer(Modifier.height(10.dp))
        PosterText(
            { listOf(MINUTES_WORD) }, reveal + 300, { look.pop }, Modifier.fillMaxWidth().height(76.dp), haptic = null,
            said = pluralStringResource(R.plurals.replay_year_minutes_word, summary.minutes.toInt()),
        )
        Spacer(Modifier.height(22.dp))
        val days = summary.minutes / 1_440.0
        LeadLine(
            if (days >= 1) stringResource(R.string.replay_minutes_days, String.format(Polish, "%.1f", days))
            else stringResource(R.string.replay_minutes_hours, String.format(Polish, "%.1f", summary.minutes / 60.0)),
            look, landed + 250,
        )
    }
}

/** The listening as a walk, with the cities it would have passed. */
@Composable
private fun Distance(year: ReplayYear, look: Look) {
    val names = stringArrayResource(R.array.replay_cities)
    val km = year.km
    val passed = remember(year) {
        val all = CITY_KM.indices.filter { CITY_KM[it] * 1.04 <= km }
        // The furthest first, then any with room for its name on the road.
        val kept = ArrayList<Int>()
        all.reversed().forEach { c -> if (kept.size < 5 && kept.none { kotlin.math.abs(CITY_KM[it] - CITY_KM[c]) < km * 0.14 }) kept += c }
        kept.toList()
    }
    val clock = LocalSlideClock.current
    val measurer = rememberTextMeasurer()
    val figure = rememberCounter(km, 700, ROAD_MS)
    passed.forEach { clock.beat(700 + (ROAD_MS * CITY_KM[it] / km), Haptic.Tap) }
    Page {
        LeadLine(stringResource(R.string.replay_distance_lead), look)
        Spacer(Modifier.height(16.dp))
        PosterText({ listOf(figure().joinToString("")) }, 500, { look.pop }, Modifier.fillMaxWidth().height(150.dp), haptic = null, said = "$km km")
        Text("km", style = Lead.copy(fontSize = 40.sp, fontWeight = FontWeight.W900), color = look.pop, modifier = Modifier.padding(top = 8.dp).enter(clock, 900))
        Spacer(
            Modifier.fillMaxWidth().weight(1f).padding(vertical = 14.dp).drawBehind {
                val t = if (clock.reduceMotion) STILL_AT_MS else clock.elapsed()
                val road = Path()
                val turns = 60
                fun at(p: Float) = Offset(size.width * (0.24f + 0.16f * sin(p * 9f)), size.height * (0.04f + 0.92f * p))
                for (k in 0..turns) at(k / turns.toFloat()).let { if (k == 0) road.moveTo(it.x, it.y) else road.lineTo(it.x, it.y) }
                drawPath(road, look.ink.copy(alpha = 0.28f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 12.dp.toPx()))))
                val p = easeOutCubic(window(t, 700, ROAD_MS))
                val walked = Path()
                for (k in 0..turns) at(p * k / turns).let { if (k == 0) walked.moveTo(it.x, it.y) else walked.lineTo(it.x, it.y) }
                drawPath(walked, look.pop, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
                passed.forEach { c ->
                    val where = CITY_KM[c] / km.toFloat()
                    if (p < where) return@forEach
                    val spot = at(where)
                    val seen = window(t, 700L + (ROAD_MS * (1f - Math.cbrt(1.0 - where)).toFloat()).toLong(), 380)
                    drawCircle(look.ink, 9.dp.toPx() * easeOutBack(seen), spot)
                    drawCircle(look.paper, 4.dp.toPx() * seen, spot)
                    val label = measurer.measure(names[c], Note.copy(color = look.ink.copy(alpha = seen)))
                    drawText(label, topLeft = Offset(spot.x + 20.dp.toPx() + (1f - easeOutCubic(seen)) * 30.dp.toPx(), spot.y - label.size.height / 2f))
                }
                val head = at(p)
                val hop = if (clock.reduceMotion || p >= 1f) 0f else kotlin.math.abs(sin(t / 90f)) * 8.dp.toPx()
                drawCircle(look.pop, 13.dp.toPx(), Offset(head.x, head.y - hop))
                drawCircle(look.paper, 5.dp.toPx(), Offset(head.x, head.y - hop))
            },
        )
        passed.firstOrNull()?.let { far ->
            LeadLine(stringResource(R.string.replay_distance_far, stringArrayResource(R.array.replay_cities_to)[far]), look, 700 + ROAD_MS)
        }
    }
}

/** Every day of the year as a dot of ink as big as its listening; then the loudest one blooms. */
@Composable
private fun BusiestDay(year: ReplayYear, look: Look) {
    val summary = year.data.summary
    val busiest = summary.busiestDay ?: return
    val date = remember(busiest) { runCatching { LocalDate.parse(busiest) }.getOrNull() } ?: return
    val reveal = YearSlide.BUSIEST_DAY.revealAtMs
    val clock = LocalSlideClock.current
    val cells = remember(year) {
        val max = (year.data.dayMs.values.maxOrNull() ?: 1L).coerceAtLeast(1L)
        Array(12) { m ->
            FloatArray(31) { d ->
                if (d >= YearMonth.of(year.year, m + 1).lengthOfMonth()) -1f
                else (year.data.dayMs["%04d-%02d-%02d".format(Locale.ROOT, year.year, m + 1, d + 1)] ?: 0L).toFloat() / max
            }
        }
    }
    clock.beat(reveal, Haptic.Slam)
    Page {
        LeadLine(stringResource(R.string.replay_busiest_lead), look)
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Spacer(
                Modifier.fillMaxSize().drawBehind {
                    val t = if (clock.reduceMotion) STILL_AT_MS else clock.elapsed()
                    val w = size.width / 12f
                    val h = size.height / 31f
                    val most = minOf(w, h) * 0.62f
                    for (m in 0 until 12) for (d in 0 until 31) {
                        val v = cells[m][d]
                        if (v < 0f) continue
                        val pop = easeOutBack(window(t, 150L + (m + d) * 24L, 420))
                        val r = (most * 0.16f + most * 0.84f * kotlin.math.sqrt(v)) * pop
                        drawCircle(look.ink.copy(alpha = if (v > 0f) 1f else 0.35f), r, Offset((m + 0.5f) * w, (d + 0.5f) * h))
                    }
                },
            )
            val side = minOf(maxWidth * 0.86f, maxHeight * 0.86f)
            val fromX = maxWidth * ((date.monthValue - 0.5f) / 12f - 0.5f)
            val fromY = maxHeight * ((date.dayOfMonth - 0.5f) / 31f - 0.5f)
            Box(
                Modifier.size(side).graphicsLayer {
                    val p = window(clock.elapsed(), reveal, 760)
                    val e = if (clock.reduceMotion) 1f else easeOutBack(p, 1.1f)
                    alpha = if (p > 0f) 1f else 0f
                    scaleX = 0.03f + 0.97f * e
                    scaleY = scaleX
                    translationX = fromX.toPx() * (1f - e)
                    translationY = fromY.toPx() * (1f - e)
                }.background(look.pop, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Column(Modifier.fillMaxWidth(0.66f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val (day, month) = remember(date) { posterDay(date) }
                    PosterText({ listOf(day, month) }, reveal + 260, { look.paper }, Modifier.fillMaxWidth().height(side * 0.6f), shares = listOf(1f, 0.42f), gravity = 0.5f)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        LeadLine(stringResource(R.string.replay_busiest_minutes, spaced(summary.busiestDayMs / 60_000)), look, reveal + 700)
        year.data.busiestDaySong?.let { NoteLine(stringResource(R.string.replay_year_busiest_song, it.title), look, reveal + 1_000, Modifier.padding(top = 6.dp)) }
    }
}

private fun posterDay(date: LocalDate): Pair<String, String> =
    date.dayOfMonth.toString() to java.time.format.DateTimeFormatter.ofPattern("d MMMM", Polish).format(date).substringAfter(' ').uppercase(Polish)

@Composable
private fun StreakPage(year: ReplayYear, look: Look) {
    val streak = year.streak ?: return
    val clock = LocalSlideClock.current
    val beads = streak.days.coerceAtMost(MAX_BEADS)
    val each = (1_900L / beads).coerceIn(12L, 160L)
    for (i in 0 until beads step (beads / 24).coerceAtLeast(1)) clock.beat(700 + i * each, Haptic.Tick)
    // One bead a day, threaded down the page and swaying.
    Backdrop { t, scroll ->
        fun at(i: Int): Offset {
            val p = i / (beads - 1).coerceAtLeast(1).toFloat()
            return Offset(
                size.width * (0.5f + 0.4f * sin(p * 11f + t / 1_500f + scroll * 2f)),
                size.height * (0.4f + 0.42f * p),
            )
        }
        val r = (size.height * 0.42f / beads * 2.6f).coerceIn(9.dp.toPx(), 26.dp.toPx())
        for (i in 0 until beads) {
            val pop = easeOutBack(window(t, 700 + i * each, 360))
            if (pop <= 0f) continue
            if (i > 0) drawLine(look.ink, at(i - 1), at(i), 3.dp.toPx())
        }
        for (i in 0 until beads) {
            val pop = easeOutBack(window(t, 700 + i * each, 360))
            if (pop > 0f) drawCircle(if (i % 2 == 0) look.pop else look.ink, r * pop, at(i))
        }
    }
    val figure = rememberCounter(streak.days.toLong(), 500, 2_100)
    val context = LocalContext.current
    Page {
        LeadLine(stringResource(R.string.replay_streak_lead), look)
        Spacer(Modifier.height(16.dp))
        PosterText({ listOf(figure().joinToString("")) }, 300, { look.ink }, Modifier.fillMaxWidth().weight(0.34f), haptic = null)
        Spacer(Modifier.weight(0.66f))
        LeadLine(pluralStringResource(R.plurals.replay_streak_days, streak.days), look, 2_300)
        NoteLine(
            stringResource(R.string.replay_streak_range, formatDay(context, streak.from.toString()), formatDay(context, streak.to.toString())),
            look, 2_600, Modifier.padding(top = 6.dp),
        )
    }
}

/** The week as seven words, each as wide as the listening on it. */
@Composable
private fun Weekdays(year: ReplayYear, look: Look) {
    val names = stringArrayResource(R.array.replay_weekdays)
    val said = stringArrayResource(R.array.replay_weekdays_on)
    val max = year.weekdays.max().coerceAtLeast(1L)
    val best = year.weekdays.indexOf(max)
    val share = (max * 100 / year.weekdays.sum().coerceAtLeast(1L)).toInt()
    val clock = LocalSlideClock.current
    val face = rememberStretchFace()
    for (i in 0 until 7) clock.beat(500L + i * 110L, Haptic.Tap)
    Page {
        LeadLine(stringResource(R.string.replay_weekdays_lead, said[best]), look)
        Spacer(Modifier.height(20.dp))
        Spacer(
            Modifier.fillMaxWidth().weight(1f).drawBehind {
                val t = if (clock.reduceMotion) STILL_AT_MS else clock.elapsed()
                val slot = size.height / 7f
                for (i in 0 until 7) {
                    val from = 380L + i * 110L
                    val wide = easeOutBack(window(t, from, 900), 1.2f)
                    val part = 0.3f + 0.7f * year.weekdays[i] / max
                    face.draw(
                        this, names[i], 0f, slot * (i + 1) - slot * 0.1f, size.width * part * wide, slot * 0.7f,
                        if (i == best) look.pop else look.ink,
                        swing = { c -> if (clock.reduceMotion) 0f else sin(t / 400f + i - c * 0.9f) * 14f },
                    )
                }
            },
        )
        Spacer(Modifier.height(16.dp))
        LeadLine(stringResource(R.string.replay_weekdays_share, share), look, 1_500)
    }
}

/** The day as a sun: a ray for every hour, as long as its listening. */
@Composable
private fun Clock(year: ReplayYear, look: Look) {
    val summary = year.data.summary
    val peak = summary.peakHour ?: return
    val personality = year.personality ?: return
    val clock = LocalSlideClock.current
    val face = rememberStretchFace()
    val reveal = YearSlide.CLOCK.revealAtMs + 500
    val hours = remember(summary) {
        val max = (summary.hourOfDay.maxOrNull() ?: 1L).coerceAtLeast(1L)
        FloatArray(24) { summary.hourOfDay.getOrElse(it) { 0L }.toFloat() / max }
    }
    for (h in 0 until 24) clock.beat(200L + h * 40L, Haptic.Tick)
    val (title, detail) = when (personality) {
        ListeningPersonality.NIGHT_OWL -> R.string.replay_year_night_owl to R.string.replay_year_night_owl_detail
        ListeningPersonality.EARLY_BIRD -> R.string.replay_year_early_bird to R.string.replay_year_early_bird_detail
        ListeningPersonality.GOLDEN_HOUR -> R.string.replay_year_golden_hour to R.string.replay_year_golden_hour_detail
        ListeningPersonality.DAYTIME -> R.string.replay_year_daytime to R.string.replay_year_daytime_detail
        ListeningPersonality.ALL_DAY -> R.string.replay_year_all_day to R.string.replay_year_all_day_detail
    }
    val name = stringResource(title)
    Page {
        LeadLine(stringResource(R.string.replay_clock_lead), look)
        Spacer(
            Modifier.fillMaxWidth().weight(1f).padding(vertical = 10.dp).drawBehind {
                val t = if (clock.reduceMotion) STILL_AT_MS else clock.elapsed()
                val reach = minOf(size.width * 0.56f, size.height * 0.5f)
                val inner = reach * 0.42f
                rotate((1f - easeOutCubic(window(t, 0, 1_600))) * -70f) {
                    for (h in 0 until 24) {
                        val grow = easeOutBack(window(t, 200L + h * 40L, 620))
                        if (grow <= 0f) continue
                        val turn = h / 24f * 2f * PI.toFloat() - PI.toFloat() / 2f
                        val sway = if (clock.reduceMotion) 1f else 1f + 0.05f * sin(t / 260f + h * 1.3f)
                        val length = (reach - inner) * (0.1f + 0.9f * hours[h]) * grow * sway
                        val dir = Offset(cos(turn), sin(turn))
                        drawLine(
                            if (h == peak && t > reveal) look.pop else look.ink,
                            center + dir * inner, center + dir * (inner + length),
                            (if (h == peak) 15.dp else 9.dp).toPx(), StrokeCap.Round,
                        )
                    }
                }
                val shown = window(t, reveal, 420)
                if (shown > 0f) {
                    val wide = inner * 1.25f
                    val hour = "%02d:00".format(Locale.ROOT, peak)
                    face.draw(this, hour, center.x - wide / 2f, center.y + inner * 0.2f, wide, inner * 0.4f, look.pop, grow = { c -> 0.05f + 0.95f * easeOutBack(window(t, reveal + c * 45L, 420)) })
                }
            },
        )
        PosterText({ posterLines(name, 2) }, reveal + 300, { look.pop }, Modifier.fillMaxWidth().height(160.dp), gravity = 1f, haptic = Haptic.Slam, said = name)
        NoteLine(stringResource(detail), look, reveal + 900, Modifier.padding(top = 14.dp))
    }
}

/** The genres as one block of type, each as tall as its share. */
@Composable
private fun Genres(year: ReplayYear, look: Look) {
    val genres = year.data.summary.genres.take(5)
    val most = genres.maxOf { it.ms }.coerceAtLeast(1L).toFloat()
    val lines = remember(genres) { genres.map { it.title.uppercase(Polish) } }
    Page {
        LeadLine(stringResource(R.string.replay_genres_lead), look)
        Spacer(Modifier.height(20.dp))
        PosterText(
            { lines }, 500, { if (it % 2 == 0) look.ink else look.pop }, Modifier.fillMaxWidth().weight(1f),
            shares = genres.map { 0.45f + it.ms / most }, stagger = 230, wave = 22f, haptic = Haptic.Slam,
        )
    }
}

@Composable
private fun ArtistReveal(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val artists = year.data.summary.artists
    val top = artists.firstOrNull() ?: return
    val reveal = YearSlide.ARTIST_REVEAL.revealAtMs
    val name = top.title.uppercase(Polish)
    Page {
        LeadLine(stringResource(R.string.replay_artist_lead), look)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            // The runners-up flick past before the one.
            val runners = artists.drop(1).take(4).reversed()
            val step = 420L
            val first = reveal - runners.size * step - 60
            runners.forEachIndexed { i, artist ->
                val from = first + i * step
                Box(
                    Modifier.fillMaxWidth().graphicsLayer {
                        val t = clock.elapsed()
                        alpha = if (t >= from && t < from + step && !clock.reduceMotion) 1f else 0f
                    },
                ) {
                    PosterText({ listOf("${runners.size + 1 - i}", artist.title.uppercase(Polish)) }, from - 260, { if (it == 0) look.pop else look.ink }, Modifier.fillMaxWidth().height(side * 0.8f), shares = listOf(1.4f, 1f), gravity = 0.5f, stagger = 0)
                }
            }
            RingText("$name • ", look.ink, reveal + 200, Modifier.size(side))
            Cover(
                url = top.artworkUrl, fallbackText = top.title, size = side * 0.72f, shape = CircleShape, px = CARD_ART_PX,
                modifier = Modifier.breathe(clock, reveal + 900).slam(clock, reveal, from = 2.2f),
            )
            Burst(reveal + 300, listOf(look.pop, look.ink, look.warm, look.cool), Modifier.size(side * 1.2f))
        }
        val lines = remember(name) { posterLines(top.title, 2) }
        PosterText({ lines }, reveal + 350, { look.pop }, Modifier.fillMaxWidth().height(if (lines.size > 1) 170.dp else 112.dp), gravity = 1f, said = top.title)
        NoteLine(
            stringResource(R.string.replay_minutes_together, spaced(top.ms / 60_000)) + ", " +
                pluralStringResource(R.plurals.replay_play_count, top.plays, spaced(top.plays.toLong())),
            look, reveal + 900, Modifier.padding(top = 14.dp),
        )
    }
}

/** The top five racing: bars that jostle on the way and finish at their share. */
@Composable
private fun Race(title: String, rows: List<ReplayRow>, look: Look) {
    val clock = LocalSlideClock.current
    val most = rows.maxOf { it.ms }.coerceAtLeast(1L).toFloat()
    clock.beat(RACE_FROM + RACE_MS, Haptic.Slam)
    Page {
        LeadLine(title, look)
        Spacer(Modifier.height(18.dp))
        rows.forEachIndexed { i, row ->
            Column(Modifier.fillMaxWidth().weight(1f).enter(clock, 250L + i * 90L), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(row.title, style = Lead.copy(fontSize = 21.sp, lineHeight = 25.sp), color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.replay_min, spaced(row.ms / 60_000)), style = Note, color = look.ink)
                }
                Spacer(Modifier.height(6.dp))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val art = 58.dp
                    val run = maxWidth - art
                    val far = run * (0.12f + 0.88f * row.ms / most)
                    fun reached(t: Float): Float {
                        val p = window(t, RACE_FROM, RACE_MS)
                        if (clock.reduceMotion || p >= 1f) return 1f
                        // Ahead, behind, ahead again: settled only at the line.
                        return (easeInOutCubic(p) + 0.16f * sin(p * 13f + i * 2.1f) * (1f - p) * p * 4f).coerceIn(0f, 1.15f)
                    }
                    Spacer(
                        Modifier.fillMaxWidth().height(art).drawBehind {
                            val w = (far.toPx() * reached(clock.elapsed())).coerceAtMost(run.toPx()) + art.toPx() / 2f
                            val round = androidx.compose.ui.geometry.CornerRadius(size.height / 2f)
                            drawRoundRect(if (i == 0) look.pop else look.warm, size = Size(w + art.toPx() / 2f, size.height), cornerRadius = round)
                        },
                    )
                    Cover(
                        row.artworkUrl, row.title, art, CircleShape, ROW_ART_PX,
                        Modifier.graphicsLayer {
                            val x = (far.toPx() * reached(clock.elapsed())).coerceAtMost(run.toPx())
                            translationX = x
                            // Rolling along its bar.
                            if (!clock.reduceMotion) rotationZ = (x - far.toPx()) / size.width * 114f
                        },
                    )
                }
            }
        }
    }
}

/** Numbers two to five, each beside a numeral as tall as its row. */
@Composable
private fun Ranks(title: String, rows: List<ReplayRow>, look: Look) {
    val clock = LocalSlideClock.current
    Page {
        LeadLine(title, look)
        Spacer(Modifier.height(18.dp))
        rows.forEachIndexed { i, row ->
            val from = 420L + i * 200L
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(vertical = 7.dp)) {
                val side = minOf(maxHeight, 132.dp)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterStart)) {
                    PosterText({ listOf("${row.rank}") }, from, { look.pop }, Modifier.width(74.dp).height(side), gravity = 0.5f)
                    Spacer(Modifier.width(14.dp))
                    Cover(row.artworkUrl, row.title, side, RoundedCornerShape(16.dp), CARD_ART_PX, Modifier.enter(clock, from + 80, 700, fromY = 0.dp, fromX = if (i % 2 == 0) 260.dp else (-260).dp, fromRotation = if (i % 2 == 0) 40f else -40f, haptic = null))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f).enter(clock, from + 260, haptic = null)) {
                        Text(row.title, style = Lead.copy(fontSize = 20.sp, lineHeight = 23.sp), color = look.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        row.subtitle?.let { Text(it, style = Note.copy(fontSize = 15.sp, lineHeight = 19.sp), color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Discovery(year: ReplayYear, look: Look) {
    val summary = year.data.summary
    val counts = listOf(
        summary.distinctSongs to R.plurals.replay_year_songs_word,
        summary.distinctArtists to R.plurals.replay_year_artists_word,
        summary.distinctAlbums to R.plurals.replay_year_albums_word,
    ).filter { it.first > 0 }
    Page {
        LeadLine(stringResource(R.string.replay_discovery_lead), look)
        Spacer(Modifier.height(18.dp))
        counts.forEachIndexed { i, (count, word) ->
            val from = 500L + i * 520L
            val figure = rememberCounter(count.toLong(), from, 1_300)
            PosterText({ listOf(figure().joinToString("")) }, from - 200, { if (i == 1) look.pop else look.ink }, Modifier.fillMaxWidth().weight(1f), gravity = 1f, haptic = null, said = "$count")
            NoteLine(pluralStringResource(word, count), look, from + 300, Modifier.padding(top = 6.dp, bottom = 14.dp))
        }
    }
}

@Composable
private fun Summary(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val summary = year.data.summary
    val actions = LocalStoryActions.current
    Page {
        PosterText({ if (year.isYear) listOf(summary.label) else year.words }, 60, { look.pop }, Modifier.fillMaxWidth().weight(1f), gravity = 1f, haptic = Haptic.Slam)
        Spacer(Modifier.height(16.dp))
        val art = remember(summary) { (summary.songs.map { it.song.thumbnailUrl } + summary.albums.map { it.artworkUrl }).filterNotNull().distinct().take(5) }
        if (art.size >= 3) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val side = maxWidth / art.size
                Row {
                    art.forEachIndexed { i, url -> Cover(url, "", side, RoundedCornerShape(0.dp), ROW_ART_PX, Modifier.enter(clock, 300L + i * 80L, fromY = 60.dp, haptic = null)) }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        Row {
            Names(stringResource(R.string.replay_year_summary_artists), summary.artists.take(5).map { it.title }, 600, look, Modifier.weight(1f))
            Spacer(Modifier.width(18.dp))
            Names(stringResource(R.string.replay_year_summary_songs), summary.songs.take(5).map { it.song.title }, 760, look, Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Row {
            Fact(stringResource(R.string.replay_year_summary_minutes), spaced(summary.minutes), 1_300, look, Modifier.weight(1f))
            Spacer(Modifier.width(18.dp))
            val genre = summary.genres.firstOrNull()?.title?.replaceFirstChar { it.titlecase(Polish) }
            if (genre != null) Fact(stringResource(R.string.top_genre), genre, 1_450, look, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
        }
        if (actions != null) {
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.enter(clock, 1_700, haptic = null)) {
                PosterLooks.forEachIndexed { i, own ->
                    Box(Modifier.weight(1f).height(44.dp).clickable { year.poster = i }, contentAlignment = Alignment.Center) {
                        Spacer(
                            Modifier.size(if (year.poster == i) 34.dp else 26.dp).drawBehind {
                                drawCircle(own.pop)
                                drawArc(own.paper, -45f, 180f, true)
                                drawCircle(look.ink, style = Stroke(1.5.dp.toPx()))
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.enter(clock, 1_850, haptic = null)) {
                PageButton(stringResource(R.string.share), look.ink, look.paper, Modifier.weight(1f), actions.share)
                Spacer(Modifier.width(10.dp))
                PageButton(stringResource(R.string.replay_again), null, look.ink, Modifier.weight(1f), actions.replay)
            }
        }
    }
}

@Composable
internal fun PageButton(label: String, fill: Color?, ink: Color, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.height(54.dp).clip(RoundedCornerShape(27.dp)).then(if (fill != null) Modifier.background(fill) else Modifier.pane(RoundedCornerShape(27.dp), Color(0xFF26262D))).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
) { Text(label, style = Note.copy(fontWeight = FontWeight.W700), color = ink, maxLines = 1) }

@Composable
private fun Names(title: String, names: List<String>, start: Long, look: Look, modifier: Modifier) {
    val clock = LocalSlideClock.current
    Column(modifier) {
        Text(title, style = Note.copy(fontSize = 13.sp, lineHeight = 17.sp), color = look.pop, modifier = Modifier.enter(clock, start))
        names.forEachIndexed { i, name ->
            Text(
                "${i + 1}  $name", style = Note.copy(fontSize = 16.sp, fontWeight = FontWeight.W700), color = look.ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp).enter(clock, start + 90L * (i + 1), fromY = 18.dp),
            )
        }
    }
}

@Composable
private fun Fact(title: String, value: String, start: Long, look: Look, modifier: Modifier) {
    val clock = LocalSlideClock.current
    Column(modifier.enter(clock, start)) {
        Text(title, style = Note.copy(fontSize = 13.sp, lineHeight = 17.sp), color = look.pop)
        Text(value, style = Lead.copy(fontSize = 25.sp, fontWeight = FontWeight.W900), color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val MINUTES_WORD = "MINUT"
private const val COUNT_MS = 1_900L
private const val ROAD_MS = 2_600L
private const val RACE_FROM = 700L
private const val RACE_MS = 2_600L
private const val MAX_BEADS = 60

/** Straight-line kilometres from Warsaw to each of `replay_cities`, nearest first. */
private val CITY_KM = longArrayOf(252, 517, 670, 1_317, 1_863, 2_760, 4_150, 6_850, 8_580, 15_590)
