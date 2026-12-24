package com.music.bitchord.ui.replay.year

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.stats.RankedSong
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.replay.Cover
import com.music.bitchord.ui.replay.grouped
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// The pages of the story that are games and things to touch. Each keeps its
// own drags inside its own pane, so the page around it still scrolls.

private val Polish = Locale("pl")

@Composable
private fun live() = LocalStoryActions.current != null

/** A burst of [party]'s own, over the pane it is in. */
@Composable
private fun Party(party: Animatable<Float, *>, look: Look, modifier: Modifier) {
    if (party.value <= 0f) return
    val reduce = LocalSlideClock.current.reduceMotion
    CompositionLocalProvider(LocalSlideClock provides remember { SlideClock({ party.value * 1_600f }, reduce) }) {
        Burst(1, listOf(look.pop, look.warm, look.cool, Color.White), modifier, count = 80)
    }
}

/** Guess the number of plays by pulling liquid along a glass; then it settles on the truth. */
@Composable
internal fun Plays(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val actual = year.data.summary.totalPlays
    val top = remember(actual) { (actual * (1.4f + Random(year.year).nextFloat())).toInt() }
    val level = remember { Animatable(0.12f) }
    val party = remember { Animatable(0f) }
    var guessed by remember { mutableIntStateOf(-1) }
    val on = live()
    val shown = { ((if (on) level.value else actual / top.toFloat()) * top).toInt() }
    Page {
        LeadLine(stringResource(R.string.replay_plays_lead), look)
        Spacer(Modifier.height(18.dp))
        PosterText({ listOf(grouped(shown().toLong())) }, 300, { look.pop }, Modifier.fillMaxWidth().height(150.dp), haptic = null, said = stringResource(R.string.replay_plays_lead))
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).enter(clock, 500, fromScale = 0.9f).pane(RoundedCornerShape(36.dp))
                .pointerInput(on, guessed) {
                    if (!on || guessed >= 0) return@pointerInput
                    detectHorizontalDragGestures { change, by ->
                        change.consume()
                        val before = (level.value * 24).toInt()
                        val next = (level.value + by / size.width).coerceIn(0.01f, 1f)
                        if ((next * 24).toInt() != before) haptics.play(Haptic.Tick)
                        scope.launch { level.snapTo(next) }
                    }
                },
        ) {
            Spacer(
                Modifier.fillMaxSize().drawBehind {
                    val t = if (clock.reduceMotion) 0f else clock.elapsed()
                    val full = if (on) level.value else actual / top.toFloat()
                    fun liquid(phase: Float, rise: Float, color: Color) {
                        val y = size.height * (1f - full * 0.94f) - rise
                        val path = Path().apply {
                            moveTo(0f, size.height)
                            for (k in 0..40) {
                                val u = k / 40f
                                lineTo(size.width * u, y + sin(u * 7f + t / 420f + phase) * 9.dp.toPx() + sin(u * 13f - t / 300f) * 3.dp.toPx())
                            }
                            lineTo(size.width, size.height); close()
                        }
                        drawPath(path, color)
                    }
                    liquid(1.6f, 10.dp.toPx(), look.warm)
                    liquid(0f, 0f, look.pop)
                    for (i in 0..8) {
                        val p = ((t / (2_600f + i * 310f)) + i * 0.13f) % 1f
                        val y = size.height * (1f - p * full * 0.9f)
                        drawCircle(look.paper.copy(alpha = 0.35f * (1f - p)), (2f + i % 4).dp.toPx(), Offset(size.width * ((i * 0.37f + 0.1f) % 1f), y))
                    }
                },
            )
            Party(party, look, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(16.dp))
        if (guessed < 0 && on) {
            PageButton(stringResource(R.string.replay_plays_check), look.ink, look.paper, Modifier.fillMaxWidth()) {
                guessed = shown()
                haptics.play(Haptic.Tap)
                scope.launch {
                    level.animateTo(actual / top.toFloat(), tween(1_300, easing = FastOutSlowInEasing))
                    haptics.play(Haptic.Slam)
                    if (abs(guessed - actual) < actual * 0.12f) party.animateTo(1f, tween(1_600))
                }
            }
        } else {
            val off = abs(guessed - actual) * 100f / actual.coerceAtLeast(1)
            LeadLine(
                when {
                    !on -> stringResource(R.string.replay_plays_plain)
                    off < 12f -> stringResource(R.string.replay_plays_close, grouped(guessed.toLong()))
                    guessed > actual -> stringResource(R.string.replay_plays_over, grouped(guessed.toLong()))
                    else -> stringResource(R.string.replay_plays_under, grouped(guessed.toLong()))
                },
                look,
            )
        }
    }
}

/** The year as a wave, a crest a week; a finger along it reads each one. */
@Composable
internal fun Wave(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val weeks = year.weeks
    val max = weeks.max().coerceAtLeast(1L).toFloat()
    var picked by remember { mutableIntStateOf(weeks.indexOf(weeks.max())) }
    val on = live()
    Page {
        LeadLine(stringResource(R.string.replay_wave_lead), look)
        Spacer(Modifier.height(18.dp))
        PosterText({ listOf(grouped(weeks[picked] / 60_000)) }, 400, { look.pop }, Modifier.fillMaxWidth().height(130.dp), haptic = null, said = "")
        val from = LocalDate.ofYearDay(year.year, picked * 7 + 1)
        val to = from.plusDays(6).let { if (it.year > year.year) LocalDate.of(year.year, 12, 31) else it }
        val day = DateTimeFormatter.ofPattern("d MMM", Polish)
        NoteLine(stringResource(R.string.replay_wave_week, day.format(from), day.format(to)), look, 600, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))
        Spacer(
            Modifier.fillMaxWidth().weight(1f).enter(clock, 350, fromY = 60.dp).pane(RoundedCornerShape(36.dp))
                .pointerInput(on) {
                    if (!on) return@pointerInput
                    fun read(x: Float) {
                        val week = (x / size.width * weeks.size).toInt().coerceIn(weeks.indices)
                        if (week != picked) { picked = week; haptics.play(Haptic.Tick) }
                    }
                    detectHorizontalDragGestures(onDragStart = { read(it.x) }) { change, _ -> change.consume(); read(change.position.x) }
                }
                .pointerInput(on) { if (on) detectTapGestures { picked = (it.x / size.width * weeks.size).toInt().coerceIn(weeks.indices) } }
                .drawBehind {
                    val t = if (clock.reduceMotion) STILL_AT_MS else clock.elapsed()
                    val base = size.height * 0.9f
                    fun at(i: Int): Offset {
                        val p = easeOutBack(window(t, 500L + i * 22L, 700))
                        val sway = if (clock.reduceMotion) 0f else sin(t / 500f + i * 0.6f) * 3.dp.toPx()
                        return Offset(size.width * (i + 0.5f) / weeks.size, base - size.height * 0.76f * weeks[i] / max * p + sway)
                    }
                    val line = Path()
                    for (i in weeks.indices) {
                        val now = at(i)
                        if (i == 0) line.moveTo(now.x, now.y) else at(i - 1).let { last -> line.cubicTo((last.x + now.x) / 2f, last.y, (last.x + now.x) / 2f, now.y, now.x, now.y) }
                    }
                    val area = Path().apply { addPath(line); lineTo(at(weeks.lastIndex).x, size.height); lineTo(at(0).x, size.height); close() }
                    drawPath(area, look.warm.copy(alpha = 0.55f))
                    drawPath(line, look.pop, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    val spot = at(picked)
                    drawLine(Color.White.copy(alpha = 0.5f), Offset(spot.x, 0f), Offset(spot.x, size.height), 1.5.dp.toPx())
                    drawCircle(look.pop.copy(alpha = 0.35f), 17.dp.toPx(), spot)
                    drawCircle(Color.White, 7.dp.toPx(), spot)
                },
        )
        NoteLine(stringResource(R.string.replay_wave_hint), look, 1_400, Modifier.padding(top = 14.dp))
    }
}

/** A sky to pull through the day, with how much played at each hour of it. */
@Composable
internal fun Sky(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val hours = year.data.summary.hourOfDay
    val peak = year.data.summary.peakHour ?: 0
    var hand by remember { mutableFloatStateOf(-1f) }
    val on = live()
    val now = { if (hand >= 0f) hand else peak * (if (clock.reduceMotion) 1f else easeInOutCubic(window(clock.elapsed(), 600, 2_200))) }
    val most = hours.max().coerceAtLeast(1L).toFloat()
    val shown by remember { androidx.compose.runtime.derivedStateOf { now().toInt().coerceIn(0, 23) } }
    Page {
        LeadLine(stringResource(R.string.replay_sky_lead), look)
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).enter(clock, 250, fromScale = 0.92f).pane(RoundedCornerShape(36.dp))
                .pointerInput(on) {
                    if (!on) return@pointerInput
                    detectHorizontalDragGestures(onDragStart = { hand = now() }) { change, by ->
                        change.consume()
                        val before = hand.toInt()
                        hand = (hand + by / size.width * 24f).coerceIn(0f, 23.99f)
                        if (hand.toInt() != before) haptics.play(Haptic.Tick)
                    }
                },
        ) {
            Spacer(
                Modifier.fillMaxSize().drawBehind {
                    val h = now()
                    val t = if (clock.reduceMotion) 0f else clock.elapsed()
                    val (high, low) = skyAt(h)
                    drawRect(Brush.verticalGradient(listOf(high.copy(alpha = 0.92f), low.copy(alpha = 0.92f))))
                    val night = (abs(h - 13f) - 5.5f).coerceIn(0f, 2.5f) / 2.5f
                    if (night > 0f) for (i in 0 until 46) {
                        val twinkle = 0.45f + 0.55f * abs(sin(t / 700f + i))
                        drawCircle(Color.White.copy(alpha = night * twinkle * 0.9f), (0.7f + i % 3 * 0.6f).dp.toPx(), Offset(size.width * ((i * 0.7549f) % 1f), size.height * 0.62f * ((i * 0.5698f) % 1f)))
                    }
                    // The sun is up from six to nine in the evening; the moon has the rest.
                    val sun = h in 6f..21f
                    val p = if (sun) (h - 6f) / 15f else ((h + 3f) % 24f) / 9f
                    val middle = Offset(size.width * (0.1f + 0.8f * p), size.height * (0.62f - 0.44f * sin(p * PI.toFloat())))
                    val glow = if (sun) Color(0xFFFFE08A) else Color(0xFFD9E2FF)
                    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.75f), glow.copy(alpha = 0f)), middle, 120.dp.toPx()), 120.dp.toPx(), middle)
                    drawCircle(Brush.radialGradient(listOf(Color.White, glow), Offset(middle.x - 8.dp.toPx(), middle.y - 8.dp.toPx()), 40.dp.toPx()), 30.dp.toPx(), middle)
                    if (!sun) drawCircle(high, 24.dp.toPx(), Offset(middle.x + 13.dp.toPx(), middle.y - 7.dp.toPx()))
                    // Under it, the skyline: a tower an hour.
                    val wide = size.width / 24f
                    for (i in 0 until 24) {
                        val grown = if (clock.reduceMotion) 1f else easeOutBack(window(t, 500L + i * 40L, 600))
                        val tall = size.height * (0.05f + 0.27f * hours.getOrElse(i) { 0L } / most) * grown
                        val lit = i == shown
                        drawRoundRect(
                            if (lit) look.pop else Color(0xFF070912).copy(alpha = 0.82f),
                            Offset(i * wide + wide * 0.08f, size.height - tall), Size(wide * 0.84f, tall + 20.dp.toPx()),
                            androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()),
                        )
                    }
                },
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp).height(96.dp), verticalAlignment = Alignment.CenterVertically) {
            PosterText({ listOf("%02d:00".format(Locale.ROOT, shown)) }, 500, { look.pop }, Modifier.width(176.dp).height(80.dp), gravity = 0.5f, haptic = null, said = "$shown:00")
            Spacer(Modifier.width(18.dp))
            val minutes = hours.getOrElse(shown) { 0L } / 60_000
            Text(stringResource(R.string.replay_sky_minutes, grouped(minutes)), style = Note, color = look.ink, modifier = Modifier.weight(1f).enter(clock, 700))
        }
        NoteLine(stringResource(R.string.replay_sky_hint), look, 1_500)
    }
}

/** The colours of the sky at [hour], overhead and at the horizon. */
private fun skyAt(hour: Float): Pair<Color, Color> {
    val stops = listOf(
        0f to (Color(0xFF05061A) to Color(0xFF14184A)), 5f to (Color(0xFF151A4F) to Color(0xFF7A3B78)),
        7f to (Color(0xFF3D6FC4) to Color(0xFFFFB07A)), 12f to (Color(0xFF1C7FDB) to Color(0xFF9ADBFF)),
        17f to (Color(0xFF2F6FCB) to Color(0xFFFFD08A)), 20f to (Color(0xFF3A2470) to Color(0xFFFF6B4A)),
        22f to (Color(0xFF0B0C2C) to Color(0xFF3A1F5E)), 24f to (Color(0xFF05061A) to Color(0xFF14184A)),
    )
    val i = stops.indexOfLast { it.first <= hour }.coerceIn(0, stops.lastIndex - 1)
    val p = (hour - stops[i].first) / (stops[i + 1].first - stops[i].first)
    return lerp(stops[i].second.first, stops[i + 1].second.first, p) to lerp(stops[i].second.second, stops[i + 1].second.second, p)
}

/** The genres as drops of colour in a dish, to be stirred. */
@Composable
internal fun Aura(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val genres = year.data.summary.genres.take(5)
    val sum = genres.sumOf { it.ms }.coerceAtLeast(1L).toFloat()
    val colors = remember { listOf(Color(0xFFFF6A3D), Color(0xFF3DA5FF), Color(0xFFB8F26B), Color(0xFFFF5FA8), Color(0xFFFFD45C)) }
    val scope = rememberCoroutineScope()
    val pull = remember { Animatable(0f) }
    var finger by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    val on = live()
    Page {
        LeadLine(stringResource(R.string.replay_aura_lead), look)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            Spacer(
                Modifier.size(side).enter(clock, 250, 800, fromScale = 0.4f).clip(CircleShape)
                    .pointerInput(on) {
                        if (!on) return@pointerInput
                        detectDragGestures(
                            onDragStart = { scope.launch { pull.animateTo(1f, spring(stiffness = Spring.StiffnessLow)) } },
                            onDragEnd = { scope.launch { pull.animateTo(0f, spring(0.35f, Spring.StiffnessVeryLow)) } },
                            onDragCancel = { scope.launch { pull.animateTo(0f) } },
                        ) { change, _ -> change.consume(); finger = Offset(change.position.x / size.width, change.position.y / size.height) }
                    }
                    .drawBehind {
                        val t = if (clock.reduceMotion) 3_000f else clock.elapsed()
                        drawRect(Color(0xFF1B1B20))
                        genres.forEachIndexed { i, genre ->
                            val part = sqrt(genre.ms / sum)
                            val turn = i * 2f * PI.toFloat() / genres.size + t / (3_400f + i * 500f)
                            val away = 0.31f + 0.07f * sin(t / 1_900f + i * 2f)
                            val home = Offset(0.5f + cos(turn) * away, 0.5f + sin(turn) * away)
                            // Smaller drops follow the finger faster.
                            val gone = pull.value * (0.9f - 0.5f * part)
                            val swirl = Offset(cos(t / 260f + i * 1.3f), sin(t / 260f + i * 1.3f)) * (0.1f * pull.value)
                            val middle = Offset((home.x + (finger.x + swirl.x - home.x) * gone) * size.width, (home.y + (finger.y + swirl.y - home.y) * gone) * size.height)
                            val r = size.width * (0.2f + 0.34f * part)
                            drawCircle(colors[i].copy(alpha = 0.9f), r * 0.62f, middle)
                        }
                    },
            )
        }
        genres.chunked(2).forEachIndexed { r, line ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).enter(clock, 800L + r * 130L), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.forEachIndexed { c, genre ->
                    val i = r * 2 + c
                    Row(Modifier.weight(1f).pane(CircleShape).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.size(12.dp).drawBehind { drawCircle(colors[i]) })
                        Spacer(Modifier.width(9.dp))
                        Text(genre.title, style = Note.copy(fontSize = 15.sp, lineHeight = 18.sp), color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${(genre.ms * 100 / sum).toInt()}%", style = Note.copy(fontSize = 15.sp, lineHeight = 18.sp), color = look.pop)
                    }
                }
                if (line.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** The artists in bubbles as big as their listening. A touched one tells, and shoves the rest. */
@Composable
internal fun Bubbles(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val artists = remember(year) { year.data.summary.artists.take(9) }
    var picked by remember { mutableIntStateOf(0) }
    val on = live()
    Page {
        LeadLine(stringResource(R.string.replay_bubbles_lead), look)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(vertical = 10.dp)) {
            val w = maxWidth.value
            val h = maxHeight.value
            // Packed once: pushed apart until none overlap, kept inside the pane.
            val packed = remember(artists, w, h) {
                val most = artists.maxOf { it.ms }.coerceAtLeast(1L).toFloat()
                val r = artists.map { (0.09f + 0.13f * sqrt(it.ms / most)) * minOf(w * 1.05f, h) }
                val random = Random(3)
                val x = FloatArray(r.size) { w * (0.2f + 0.6f * random.nextFloat()) }
                val y = FloatArray(r.size) { h * (0.2f + 0.6f * random.nextFloat()) }
                repeat(260) {
                    for (a in r.indices) for (b in 0 until a) {
                        val dx = x[a] - x[b]
                        val dy = y[a] - y[b]
                        val gap = hypot(dx, dy).coerceAtLeast(0.1f)
                        val over = (r[a] + r[b] + 7f - gap) / 2f
                        if (over > 0f) { x[a] += dx / gap * over; y[a] += dy / gap * over; x[b] -= dx / gap * over; y[b] -= dy / gap * over }
                    }
                    for (a in r.indices) { x[a] = x[a].coerceIn(minOf(r[a], w / 2f), maxOf(w - r[a], w / 2f)); y[a] = y[a].coerceIn(minOf(r[a], h / 2f), maxOf(h - r[a], h / 2f)) }
                }
                // Settled in the middle of what room is left.
                val dx = w / 2f - (r.indices.minOf { x[it] - r[it] } + r.indices.maxOf { x[it] + r[it] }) / 2f
                val dy = h / 2f - (r.indices.minOf { y[it] - r[it] } + r.indices.maxOf { y[it] + r[it] }) / 2f
                for (a in r.indices) { x[a] += dx; y[a] += dy }
                Triple(x, y, r)
            }
            artists.forEachIndexed { i, artist ->
                val (x, y, r) = packed
                val size = (r[i] * 2f).dp
                val big by animateFloatAsState(if (picked == i) 1.1f else 0.95f, spring(0.4f, Spring.StiffnessMediumLow), label = "bubble")
                Box(
                    Modifier.offset((x[i] - r[i]).dp, (y[i] - r[i]).dp).size(size)
                        .enter(clock, 300L + i * 90L, 800, fromY = 220.dp, fromScale = 0.2f, haptic = Haptic.Tick)
                        .graphicsLayer {
                            val t = if (clock.reduceMotion) 0f else clock.elapsed()
                            scaleX = big; scaleY = big
                            translationX = sin(t / 900f + i * 1.7f) * 4.dp.toPx()
                            translationY = cos(t / 1_100f + i * 2.3f) * 5.dp.toPx()
                        }
                        .pointerInput(on) { if (on) detectTapGestures { picked = i; haptics.play(Haptic.Tap) } },
                ) {
                    Cover(artist.artworkUrl, artist.title, size, CircleShape, CARD_ART_PX)
                    Spacer(
                        Modifier.fillMaxSize().drawBehind {
                            if (picked == i) drawCircle(look.pop, style = Stroke(6.dp.toPx())) else drawCircle(look.paper.copy(alpha = 0.35f))
                        },
                    )
                }
            }
        }
        val artist = artists[picked]
        Column(Modifier.fillMaxWidth().height(84.dp).enter(clock, 1_000)) {
            Text(artist.title, style = Lead.copy(fontWeight = FontWeight.W900), color = look.pop, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.replay_bubbles_line, picked + 1, grouped(artist.ms / 60_000)), style = Note, color = look.ink)
        }
    }
}

/** A card with the year's hidden gem under frost, to be rubbed clear. */
@Composable
internal fun Scratch(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val pearl = year.pearl ?: return
    val on = live()
    val strokes = remember { mutableStateListOf<Pair<Offset, Offset>>() }
    var rubbed by remember { mutableFloatStateOf(0f) }
    val frost = remember { Animatable(1f) }
    val party = remember { Animatable(0f) }
    val open = !on || rubbed > ENOUGH
    Page {
        LeadLine(stringResource(R.string.replay_scratch_lead), look)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth * 0.94f, maxHeight * 0.92f)
            Box(Modifier.size(side).enter(clock, 250, 700, fromY = 160.dp, fromRotation = -8f).pane(RoundedCornerShape(34.dp))) {
                Cover(pearl.song.thumbnailUrl, pearl.song.title, side, RoundedCornerShape(34.dp), CARD_ART_PX)
                Spacer(
                    Modifier.fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = if (on) frost.value else 0f }
                        .pointerInput(on) {
                            if (!on) return@pointerInput
                            detectDragGestures { change, by ->
                                change.consume()
                                if (rubbed > ENOUGH) return@detectDragGestures
                                strokes += (change.position - by) to change.position
                                rubbed += by.getDistance() / size.width
                                if (strokes.size % 5 == 0) haptics.play(Haptic.Tick)
                                if (rubbed > ENOUGH) scope.launch {
                                    haptics.play(Haptic.Slam)
                                    launch { party.animateTo(1f, tween(1_600)) }
                                    frost.animateTo(0f, tween(600))
                                }
                            }
                        }
                        .drawBehind {
                            drawRect(look.pop)
                            for (i in 0..13) drawLine(look.warm.copy(alpha = 0.35f), Offset(size.width * (i * 0.16f - 1f), size.height), Offset(size.width * (i * 0.16f), 0f), 5.dp.toPx())
                            strokes.forEach { (a, b) -> drawLine(Color.Black, a, b, 46.dp.toPx(), StrokeCap.Round, blendMode = BlendMode.Clear) }
                        },
                )
                if (on && strokes.isEmpty()) Text("?", style = Lead.copy(fontSize = 130.sp, lineHeight = 130.sp, fontWeight = FontWeight.W900), color = look.paper, modifier = Modifier.align(Alignment.Center).breathe(clock, 600, 0.06f))
                Party(party, look, Modifier.fillMaxSize())
            }
        }
        Column(Modifier.fillMaxWidth().height(112.dp)) {
            key(open) {
                if (open) {
                    Text(pearl.song.title, style = Lead.copy(fontWeight = FontWeight.W900), color = look.pop, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(pearl.song.artist, style = Note, color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.replay_scratch_plays, pearl.plays), style = Note, color = look.ink, modifier = Modifier.padding(top = 4.dp))
                } else {
                    NoteLine(stringResource(R.string.replay_scratch_hint), look, 900)
                }
            }
        }
    }
}

/** Three rounds of which of two songs was played for longer. */
@Composable
internal fun Duel(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val on = live()
    var round by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableIntStateOf(-1) }
    val party = remember { Animatable(0f) }
    val over = round >= year.duels.size
    Page {
        LeadLine(stringResource(R.string.replay_duel_lead), look)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (over) {
                PosterText({ listOf("$score", "Z ${year.duels.size}") }, 0, { if (it == 0) look.pop else look.ink }, Modifier.fillMaxSize().padding(vertical = 30.dp), shares = listOf(1.6f, 1f), gravity = 0.5f)
            } else {
                val pair = year.duels[round]
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf(pair.first, pair.second).forEachIndexed { i, side ->
                        val other = if (i == 0) pair.second else pair.first
                        Side(side, side.ms >= other.ms, chosen, i, look, Modifier.weight(1f).enter(clock, 300L + i * 200L, 700, fromY = 0.dp, fromX = if (i == 0) (-320).dp else 320.dp)) {
                            if (!on || chosen >= 0) return@Side
                            chosen = i
                            val won = side.ms >= other.ms
                            if (won) score++
                            haptics.play(if (won) Haptic.Slam else Haptic.Tap)
                            scope.launch {
                                delay(1_500)
                                chosen = -1
                                round++
                                if (round >= year.duels.size && score == year.duels.size) party.animateTo(1f, tween(1_600))
                            }
                        }
                    }
                }
                Text(
                    "VS", style = Lead.copy(fontSize = 21.sp, fontWeight = FontWeight.W900), color = look.paper, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).slam(clock, 700).drawBehind { drawCircle(look.pop, 27.dp.toPx()) },
                )
            }
            Party(party, look, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(12.dp))
        LeadLine(
            if (!over) stringResource(R.string.replay_duel_round, round + 1, year.duels.size)
            else stringResource(if (score == year.duels.size) R.string.replay_duel_all else if (score > 0) R.string.replay_duel_some else R.string.replay_duel_none),
            look,
        )
    }
}

@Composable
private fun Side(song: RankedSong, better: Boolean, chosen: Int, index: Int, look: Look, modifier: Modifier, onPick: () -> Unit) {
    val told = chosen >= 0
    val size by animateFloatAsState(if (!told) 1f else if (better) 1.02f else 0.94f, spring(0.5f, Spring.StiffnessMediumLow), label = "side")
    BoxWithConstraints(
        modifier.fillMaxWidth().graphicsLayer { scaleX = size; scaleY = size; alpha = if (told && !better) 0.45f else 1f }
            .pane(RoundedCornerShape(30.dp), if (told && better) look.warm else Color(0xFF1B1B20))
            .pointerInput(chosen, song) { detectTapGestures { onPick() } },
    ) {
        val art = minOf(maxHeight, maxWidth * 0.46f)
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Cover(song.song.thumbnailUrl, song.song.title, art, RoundedCornerShape(30.dp), CARD_ART_PX)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(song.song.title, style = Lead.copy(fontSize = 21.sp, lineHeight = 24.sp), color = look.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(song.song.artist, style = Note.copy(fontSize = 15.sp), color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (told) Text(stringResource(R.string.replay_min, grouped(song.ms / 60_000)), style = Lead.copy(fontSize = 21.sp, fontWeight = FontWeight.W900), color = look.ink, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

/** Pairs, played with the year's covers. */
@Composable
internal fun Memory(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val on = live()
    val tiles = year.tiles
    val up = remember { mutableStateListOf<Int>() }
    val found = remember { mutableStateListOf<Int>() }
    var moves by remember { mutableIntStateOf(0) }
    val party = remember { Animatable(0f) }
    Page {
        LeadLine(stringResource(R.string.replay_memory_lead), look)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
            val gap = 14.dp
            val side = minOf((maxWidth - gap) / 2, (maxHeight - gap * 2) / 3)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                for (r in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (c in 0 until 2) {
                        val i = r * 2 + c
                        val face = !on || i in up || i in found
                        val turn by animateFloatAsState(if (face) 180f else 0f, tween(420, easing = FastOutSlowInEasing), label = "tile")
                        Box(
                            Modifier.size(side).enter(clock, 250L + i * 90L, 640, fromY = 90.dp, fromRotation = if (c == 0) -14f else 14f)
                                .graphicsLayer { rotationY = turn; cameraDistance = 12f * density }
                                .pane(RoundedCornerShape(26.dp), if (i in found) look.pop else Color(0xFF1B1B20))
                                .pointerInput(on, i) {
                                    if (!on) return@pointerInput
                                    detectTapGestures {
                                        if (i in up || i in found || up.size >= 2) return@detectTapGestures
                                        up += i
                                        haptics.play(Haptic.Tick)
                                        if (up.size == 2) {
                                            moves++
                                            val (a, b) = up.toList()
                                            scope.launch {
                                                delay(if (tiles[a] == tiles[b]) 380 else 900)
                                                if (tiles[a] == tiles[b]) { found += a; found += b; haptics.play(Haptic.Slam) }
                                                up.clear()
                                                if (found.size == tiles.size) party.animateTo(1f, tween(1_600))
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (turn > 90f) Cover(tiles[i], "", side - 14.dp, RoundedCornerShape(20.dp), CARD_ART_PX, Modifier.graphicsLayer { scaleX = -1f })
                            else Box(Modifier.size(side * 0.42f), contentAlignment = Alignment.Center) { Mark(look.pop) }
                        }
                    }
                }
            }
            Party(party, look, Modifier.fillMaxSize())
        }
        val done = found.size == tiles.size
        LeadLine(if (done) stringResource(R.string.replay_memory_done, moves) else stringResource(R.string.replay_memory_hint), look)
    }
}

/** A dark ball with an answer in it. */
@Composable
internal fun Oracle(look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val on = live()
    val answers = stringArrayResource(R.array.replay_oracle)
    var answer by remember { mutableIntStateOf(-1) }
    val stir = remember { Animatable(0f) }
    Page {
        LeadLine(stringResource(R.string.replay_oracle_lead), look)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight) * 0.96f
            Box(
                Modifier.size(side).enter(clock, 250, 900, fromScale = 0.3f).breathe(clock, 1_200, 0.02f)
                    .graphicsLayer { rotationZ = sin(stir.value * 26f) * 7f * (1f - stir.value) }
                    .clip(CircleShape)
                    .pointerInput(on) {
                        if (on) detectTapGestures {
                            if (stir.isRunning) return@detectTapGestures
                            haptics.play(Haptic.Tap)
                            scope.launch {
                                answer = -1
                                stir.snapTo(0f)
                                stir.animateTo(1f, tween(1_300))
                                answer = answers.indices.random()
                                haptics.play(Haptic.Slam)
                            }
                        }
                    }
                    .drawBehind {
                        val t = if (clock.reduceMotion) 2_000f else clock.elapsed()
                        val wild = if (stir.isRunning) 1f - stir.value * 0.5f else 0f
                        drawRect(Color(0xFF1B1B20))
                        // Rings turning around the answer, wilder while it is being stirred.
                        for (i in 0 until 4) {
                            val r = size.minDimension / 2f * (0.94f - i * 0.075f)
                            val turn = t / (26f + i * 11f) * (if (i % 2 == 0) 1f else -1f) + stir.value * 720f * (1f + 0.4f * i)
                            drawArc(
                                if (i % 2 == 0) look.pop else look.warm, turn, 200f - i * 28f + 60f * wild, false,
                                Offset(center.x - r, center.y - r), Size(r * 2f, r * 2f), style = Stroke((9f - i * 1.5f).dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (answer >= 0 || !on) {
                    key(answer) {
                        val lines = remember { posterLines(answers[answer.coerceAtLeast(0)], 4) }
                        val seen = remember { Animatable(0f) }
                        androidx.compose.runtime.LaunchedEffect(Unit) { seen.animateTo(1_400f, tween(1_400, easing = androidx.compose.animation.core.LinearEasing)) }
                        CompositionLocalProvider(LocalSlideClock provides remember { SlideClock({ if (on) seen.value else STILL_AT_MS }, clock.reduceMotion) }) {
                            PosterText({ lines }, 0, { Color.White }, Modifier.width(side * 0.54f).height(side * 0.42f), gravity = 0.5f, haptic = null, stagger = 90)
                        }
                    }
                } else if (!stir.isRunning) {
                    Text("?", style = Lead.copy(fontSize = 120.sp, lineHeight = 120.sp, fontWeight = FontWeight.W900), color = look.pop)
                }
            }
        }
        NoteLine(stringResource(R.string.replay_oracle_hint), look, 1_200)
    }
}

/** How far a finger rubs, in widths of the card, before the rest of the frost gives. */
private const val ENOUGH = 4.2f
