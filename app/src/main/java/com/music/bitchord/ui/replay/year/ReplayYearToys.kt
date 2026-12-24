package com.music.bitchord.ui.replay.year

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.music.bitchord.R
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.replay.Cover
import com.music.bitchord.ui.replay.albumRows
import com.music.bitchord.ui.replay.grouped
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

// The pages of the story that can be played with: the quiz, the record, the
// crate, the calendar and the collector card.

private val Polish = Locale("pl")

/** A tap that is felt but not drawn, for things that answer by moving. */
@Composable
private fun Modifier.tapped(enabled: Boolean = true, onTap: () -> Unit) =
    clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled && LocalStoryActions.current != null, onClick = onTap)

/** [text] set around a circle, as many times as fits, and turning. */
@Composable
internal fun RingText(text: String, color: Color, start: Long, modifier: Modifier) {
    val clock = LocalSlideClock.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val paint = remember(context) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.anybody) }.getOrNull()
            fontVariationSettings = "'wdth' 100, 'wght' 900"
        }
    }
    Spacer(
        modifier.drawBehind {
            val t = if (clock.reduceMotion) STILL_AT_MS else clock.elapsed()
            val shown = easeOutCubic(window(t, start, 900))
            if (shown <= 0f) return@drawBehind
            val big = 26.dp.toPx()
            val r = size.minDimension / 2f - big
            paint.textSize = big
            paint.letterSpacing = 0f
            paint.color = color.copy(alpha = shown).toArgb()
            val round = 2f * PI.toFloat() * r
            val once = paint.measureText(text).coerceAtLeast(1f)
            val times = (round / once).toInt().coerceAtLeast(1)
            // The slack is shared between the letters, so the ring closes.
            paint.letterSpacing = ((round - once * times) / (text.length * times) / big).coerceIn(-0.12f, 0.6f)
            val path = android.graphics.Path().apply { addArc(RectF(center.x - r, center.y - r, center.x + r, center.y + r), 0f, 359.9f) }
            drawIntoCanvas {
                it.nativeCanvas.save()
                it.nativeCanvas.rotate(t * 0.02f + (1f - shown) * -120f, center.x, center.y)
                it.nativeCanvas.drawTextOnPath(text.repeat(times), path, 0f, 0f, paint)
                it.nativeCanvas.restore()
            }
        },
    )
}

/** Which of three was number one? Wrong answers shake and step back; the right one is celebrated. */
@Composable
internal fun Guess(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val best = year.data.summary.songs.first().song.videoId
    var wrong by remember { mutableStateOf(emptySet<Int>()) }
    var right by remember { mutableStateOf(false) }
    val party = remember { Animatable(0f) }
    Page {
        LeadLine(stringResource(R.string.replay_guess_lead), look)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Column {
                year.quiz.forEachIndexed { i, ranked ->
                    val isBest = ranked.song.videoId == best
                    val shake = remember { Animatable(0f) }
                    val lift = remember { Animatable(0f) }
                    LaunchedEffect(right, wrong) {
                        lift.animateTo(if (right && isBest) 1f else if (i in wrong || right) -1f else 0f, tween(380, easing = FastOutSlowInEasing))
                    }
                    BoxWithConstraints(
                        Modifier.fillMaxWidth().weight(1f).padding(vertical = 7.dp)
                            .enter(clock, 450L + i * 170L, 700, fromY = 90.dp, fromRotation = if (i % 2 == 0) 8f else -8f, haptic = Haptic.Tap)
                            .graphicsLayer {
                                translationX = sin(shake.value * 30f) * 16.dp.toPx() * (1f - shake.value)
                                scaleX = 1f + 0.03f * lift.value
                                scaleY = scaleX
                                alpha = 1f + 0.62f * lift.value.coerceAtMost(0f)
                            }
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (right && isBest) look.pop else look.ink.copy(alpha = 0.1f))
                            .tapped(enabled = !right && i !in wrong) {
                                if (isBest) {
                                    right = true
                                    haptics.play(Haptic.Slam)
                                    scope.launch { party.snapTo(0f); party.animateTo(1f, tween(1_600)) }
                                } else {
                                    wrong = wrong + i
                                    haptics.play(Haptic.Tap)
                                    scope.launch { shake.snapTo(0f); shake.animateTo(1f, tween(420)) }
                                }
                            },
                    ) {
                        val ink = if (right && isBest) look.paper else look.ink
                        val side = minOf(maxHeight, maxWidth * 0.5f)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
                            Cover(ranked.song.thumbnailUrl, ranked.song.title, side, RoundedCornerShape(0.dp), CARD_ART_PX)
                            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                                Text(ranked.song.title, style = Lead.copy(fontSize = 21.sp, lineHeight = 24.sp), color = ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Text(ranked.song.artist, style = Note.copy(fontSize = 15.sp), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            val confetti = remember(look) { listOf(Color(0xFFFF4A26), Color(0xFF2B3CFF), Color(0xFFFFC21A), Color(0xFFFFA3D1), look.pop) }
            if (right) {
                androidx.compose.runtime.CompositionLocalProvider(LocalSlideClock provides remember { SlideClock({ party.value * 1_600f }, clock.reduceMotion) }) {
                    Burst(1, confetti, Modifier.fillMaxSize(), count = 90)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val line = when {
            right && wrong.isEmpty() -> R.string.replay_guess_right
            right -> R.string.replay_guess_finally
            wrong.isNotEmpty() -> R.string.replay_guess_wrong
            else -> R.string.replay_guess_hint
        }
        androidx.compose.runtime.key(line) { Text(stringResource(line), style = Lead.copy(fontSize = 22.sp), color = look.ink, modifier = Modifier.enter(clock, 1_100)) }
    }
}

/** The song of the year on a record that turns by itself, and faster if helped. */
@Composable
internal fun SongReveal(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val scope = rememberCoroutineScope()
    val top = year.data.summary.songs.firstOrNull() ?: return
    val reveal = YearSlide.SONG_REVEAL.revealAtMs
    val spun = remember { Animatable(0f) }
    clock.beat(reveal, Haptic.Slam)
    Page {
        LeadLine(stringResource(R.string.replay_song_lead), look)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight) * 0.98f
            Box(
                Modifier.size(side)
                    .pointerInput(Unit) {
                        val speed = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = { speed.resetTracking() },
                            onDragEnd = { scope.launch { spun.animateDecay(speed.calculateVelocity().x * 0.35f, exponentialDecay(0.35f)) } },
                        ) { change, by ->
                            change.consume()
                            speed.addPosition(change.uptimeMillis, change.position)
                            scope.launch { spun.snapTo(spun.value + by * 0.35f) }
                        }
                    }
                    .graphicsLayer {
                        val t = clock.elapsed()
                        // Rolls in from the side, then settles to 33 turns a minute.
                        val p = if (clock.reduceMotion) 1f else easeOutCubic(window(t, 250, 1_100))
                        translationX = (1f - p) * size.width * 1.3f
                        rotationZ = spun.value + (1f - p) * 300f + (if (clock.reduceMotion) 0f else t * 0.075f)
                    }
                    .drawBehind {
                        drawCircle(look.pop)
                        for (i in 0..11) drawCircle(Color.Black.copy(alpha = 0.2f), size.minDimension / 2f * (0.55f + i * 0.036f), style = Stroke(1.6.dp.toPx()))
                        // Two glints, so the turning can be seen.
                        for (k in 0..1) for (i in 0..4) {
                            val r = size.minDimension / 2f * (0.6f + i * 0.075f)
                            drawArc(
                                Color.White.copy(alpha = 0.5f), 20f + k * 180f + i * 4f, 22f, false,
                                androidx.compose.ui.geometry.Offset(center.x - r, center.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2), style = Stroke(2.dp.toPx()),
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Cover(top.song.thumbnailUrl, top.song.title, side * 0.5f, CircleShape, CARD_ART_PX)
                Spacer(Modifier.size(14.dp).background(look.paper, CircleShape))
            }
        }
        val lines = remember(top) { posterLines(top.song.title, 3) }
        PosterText({ lines }, reveal + 300, { look.ink }, Modifier.fillMaxWidth().height((74 * lines.size + 30).dp), gravity = 1f, haptic = Haptic.Slam, said = top.song.title)
        Text(top.song.artist, style = Lead.copy(fontSize = 22.sp), color = look.pop, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp).enter(clock, reveal + 700))
        NoteLine(pluralStringResource(R.plurals.replay_year_played_times, top.plays, grouped(top.plays.toLong())), look, reveal + 850, Modifier.padding(top = 2.dp))
    }
}

/** The albums as sleeves in a crate, flipped through from the fifth to the first, then by hand. */
@Composable
internal fun Crate(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val rows = year.data.summary.let { summary -> remember(summary) { summary.albumRows(5).reversed() } }
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var byHand by remember { mutableStateOf(false) }
    val hand = remember { Animatable(0f) }
    val last = rows.lastIndex
    for (i in 1..last) clock.beat(CRATE_FROM + (i - 1) * CRATE_STEP + 250, Haptic.Tap)
    /** Which sleeve is at the front; halfway between two while one falls. */
    val front = {
        if (byHand) hand.value else {
            val t = clock.elapsed() - CRATE_FROM
            if (clock.reduceMotion) last.toFloat() else {
                val whole = (t / CRATE_STEP).coerceIn(0f, last.toFloat())
                val base = whole.toInt().coerceAtMost(last)
                (base + easeInOutCubic(((whole - base) * 1.7f).coerceAtMost(1f))).coerceAtMost(last.toFloat())
            }
        }
    }
    val sleeves = rows.size
    val shown by remember { derivedStateOf { (front() + 0.5f).toInt() % sleeves } }
    val base by remember { derivedStateOf { front().toInt() } }
    Page {
        LeadLine(stringResource(R.string.replay_albums_lead), look)
        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f).tapped {
                val from = front()
                byHand = true
                haptics.play(Haptic.Tap)
                scope.launch {
                    hand.snapTo(from)
                    hand.animateTo((from + 0.5f).toInt() + 1f, tween(420, easing = FastOutSlowInEasing))
                }
            },
            contentAlignment = Alignment.BottomCenter,
        ) {
            val side = minOf(maxWidth * 0.86f, maxHeight * 0.74f)
            for (i in last downTo 0) {
                val row = rows[i]
                Cover(
                    row.artworkUrl, row.title, side, RoundedCornerShape(3.dp), CARD_ART_PX,
                    Modifier.zIndex(-Math.floorMod(i - base, sleeves).toFloat()).padding(bottom = 18.dp).graphicsLayer {
                        // Once it has fallen, a sleeve goes to the back of the crate.
                        var behind = (i - front()) % sleeves
                        if (behind <= -1f) behind += sleeves
                        val arrive = if (clock.reduceMotion) 1f else easeOutBack(window(clock.elapsed(), 200L + (last - i) * 90L, 620))
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                        cameraDistance = 9f * density
                        if (behind >= 0f) {
                            translationY = -behind * side.toPx() * 0.115f + (1f - arrive) * size.height * 1.4f
                            scaleX = 1f - behind * 0.075f
                            scaleY = scaleX
                        } else {
                            // Tipped forward out of the crate.
                            rotationX = (-behind * 92f).coerceAtMost(92f)
                            alpha = (1f + behind * 1.05f).coerceIn(0f, 1f)
                        }
                    },
                    elevated = true,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(110.dp).enter(clock, 500, haptic = null)) {
            val row = rows[shown]
            PosterText({ listOf("${row.rank}") }, 500, { look.pop }, Modifier.width(76.dp).height(96.dp), gravity = 0.5f, haptic = null)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(row.title, style = Lead.copy(fontSize = 23.sp, lineHeight = 26.sp), color = look.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                row.subtitle?.let { Text(it, style = Note, color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

/** A tile a month, turning over one after another; each names its song in turn, or when touched. */
@Composable
internal fun Months(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val tops = year.data.monthTops
    var picked by remember { mutableIntStateOf(-1) }
    val named by remember {
        derivedStateOf {
            if (picked >= 0) picked
            else if (clock.reduceMotion) tops.lastIndex
            else ((clock.elapsed() - 1_800f) / 1_300f).toInt().coerceAtLeast(0) % tops.size
        }
    }
    val columns = if (tops.size <= 4) 2 else 3
    val rows = tops.chunked(columns)
    Page {
        LeadLine(stringResource(R.string.replay_months_lead), look)
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val gap = 8.dp
            val side = minOf((maxWidth - gap * (columns - 1)) / columns, (maxHeight - gap * (rows.size - 1)) / rows.size)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                rows.forEachIndexed { r, line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        line.forEachIndexed { c, top ->
                            val i = r * columns + c
                            clock.beat(300L + i * 95L + 200, Haptic.Tick)
                            Box(
                                Modifier.size(side).graphicsLayer {
                                    val p = window(clock.elapsed(), 300L + i * 95L, 560)
                                    alpha = if (p > 0.35f || clock.reduceMotion) 1f else 0f
                                    if (!clock.reduceMotion) rotationX = 90f * (1f - easeOutBack(((p - 0.35f) / 0.65f).coerceIn(0f, 1f)))
                                    cameraDistance = 10f * density
                                }.tapped { picked = i },
                            ) {
                                Cover(top.song.song.thumbnailUrl, top.song.song.title, side, RoundedCornerShape(2.dp), CARD_ART_PX)
                                val on = named == i
                                Text(
                                    java.time.format.DateTimeFormatter.ofPattern("LLL", Polish).format(top.month).trimEnd('.'),
                                    style = Note.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.W700),
                                    color = if (on) look.paper else look.ink,
                                    modifier = Modifier.align(Alignment.BottomStart).background(if (on) look.pop else look.paper).padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 14.dp).height(74.dp).enter(clock, 1_700)) {
            val song = tops[named].song.song
            Text(song.title, style = Lead.copy(fontSize = 23.sp, lineHeight = 27.sp), color = look.pop, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = Note, color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** What kind of listener, dealt face down and turned over; a tap turns it to the figures. */
@Composable
internal fun TypeCard(year: ReplayYear, look: Look) {
    val clock = LocalSlideClock.current
    val summary = year.data.summary
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val turned = remember { Animatable(0f) }
    val (title, detail) = when (year.type) {
        ListenerType.LOOPER -> R.string.replay_type_looper to R.string.replay_type_looper_detail
        ListenerType.LOYAL -> R.string.replay_type_loyal to R.string.replay_type_loyal_detail
        ListenerType.EXPLORER -> R.string.replay_type_explorer to R.string.replay_type_explorer_detail
        ListenerType.COLLECTOR -> R.string.replay_type_collector to R.string.replay_type_collector_detail
        ListenerType.MIXER -> R.string.replay_type_mixer to R.string.replay_type_mixer_detail
    }
    val name = stringResource(title)
    clock.beat(TURN_AT + 350, Haptic.Slam)
    val angle = {
        val dealt = if (clock.reduceMotion) 1f else easeInOutCubic(window(clock.elapsed(), TURN_AT, 800))
        180f * (1f - dealt) + turned.value
    }
    // 0 the back, 1 the face, 2 the figures.
    val side by remember {
        derivedStateOf {
            val a = angle()
            if (clock.elapsed() < TURN_AT + 800 && turned.value == 0f && !clock.reduceMotion) (if (a > 90f) 0 else 1)
            else if (((a + 90f) / 180f).toInt() % 2 == 0) 1 else 2
        }
    }
    Page {
        LeadLine(stringResource(R.string.replay_type_lead), look)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
            val wide = minOf(maxWidth * 0.94f, maxHeight * 0.7f)
            Box(
                Modifier.width(wide).aspectRatio(0.7f)
                    .enter(clock, 150, 760, fromY = 420.dp, fromRotation = -24f)
                    .graphicsLayer {
                        val t = clock.elapsed()
                        rotationY = angle() + if (clock.reduceMotion) 0f else sin(t / 900f) * 5f
                        rotationX = if (clock.reduceMotion) 0f else sin(t / 1_250f) * 4f
                        cameraDistance = 14f * density
                    }
                    .clip(RoundedCornerShape(26.dp)).background(look.ink)
                    .tapped {
                        haptics.play(Haptic.Tap)
                        scope.launch { turned.animateTo((turned.targetValue + 180f), tween(620, easing = FastOutSlowInEasing)) }
                    },
            ) {
                when (side) {
                    0 -> Spacer(Modifier.fillMaxSize().arcs(look.pop, 7))
                    1 -> Column(Modifier.fillMaxSize().padding(22.dp)) {
                        Spacer(Modifier.fillMaxWidth().weight(1f).arcs(look.pop, 3))
                        PosterText({ posterLines(name, 2) }, TURN_AT + 500, { look.paper }, Modifier.fillMaxWidth().height(120.dp), gravity = 1f, said = name)
                        Text(stringResource(detail), style = Note.copy(fontSize = 16.sp, lineHeight = 21.sp), color = look.paper, modifier = Modifier.padding(top = 14.dp))
                    }
                    else -> Column(Modifier.fillMaxSize().graphicsLayer { scaleX = -1f }.padding(24.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                        Gauge(stringResource(R.string.replay_type_loyalty), (summary.artists.firstOrNull()?.ms ?: 0L) * 100f / summary.totalMs.coerceAtLeast(1), stringResource(R.string.replay_type_loyalty_detail), look, turned.value)
                        Gauge(stringResource(R.string.replay_type_curiosity), summary.distinctSongs * 100f / summary.totalPlays.coerceAtLeast(1), stringResource(R.string.replay_type_curiosity_detail), look, turned.value)
                        Gauge(stringResource(R.string.replay_type_peak), summary.hourOfDay.max() * 100f / summary.hourOfDay.sum().coerceAtLeast(1), stringResource(R.string.replay_type_peak_detail), look, turned.value)
                    }
                }
            }
        }
        NoteLine(stringResource(R.string.replay_type_hint), look, TURN_AT + 1_600)
    }
}

/** One figure of the card, filling as the card comes round. */
@Composable
private fun Gauge(name: String, percent: Float, detail: String, look: Look, turn: Float) {
    val full = percent.coerceIn(1f, 100f) / 100f
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(name, style = Lead.copy(fontSize = 21.sp), color = look.paper, modifier = Modifier.weight(1f))
            Text("${percent.toInt()}%", style = Lead.copy(fontSize = 21.sp, fontWeight = FontWeight.W900), color = look.pop)
        }
        Spacer(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).height(12.dp).drawBehind {
                drawRect(look.paper.copy(alpha = 0.2f))
                drawRect(look.pop, size = size.copy(width = size.width * full * (((turn % 360f) - 90f) / 90f).coerceIn(0f, 1f)))
            },
        )
        Text(detail, style = Note.copy(fontSize = 14.sp, lineHeight = 18.sp), color = look.paper.copy(alpha = 0.75f))
    }
}

/** The strokes of the mark, sounding: the card's picture. */
@Composable
private fun Modifier.arcs(color: Color, count: Int): Modifier {
    val clock = LocalSlideClock.current
    return drawBehind {
        val t = if (clock.reduceMotion) 0f else clock.elapsed()
        for (i in 0 until count) {
            val half = size.width * (0.44f - i * 0.22f / count)
            val y = size.height * (i + 0.6f) / count
            val path = androidx.compose.ui.graphics.Path()
            for (k in 0..40) {
                val u = k / 20f - 1f
                val x = center.x + u * half
                val py = y - (1f - u * u) * size.height * 0.36f / count + sin(t / 260f + u * 5f + i * 0.8f) * 5.dp.toPx() * (1f - u * u)
                if (k == 0) path.moveTo(x, py) else path.lineTo(x, py)
            }
            drawPath(path, color, style = Stroke((if (count > 3) 12 else 17).dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
    }
}

private const val CRATE_FROM = 1_100L
private const val CRATE_STEP = 950L
private const val TURN_AT = 1_000L
