package com.music.bitchord.ui.replay.year

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.sin

/** What a page may do to the story it is in. */
class StoryActions(val share: () -> Unit, val replay: () -> Unit)

/** Null while a page is drawn as a picture, where there is nothing to press. */
val LocalStoryActions = compositionLocalOf<StoryActions?> { null }

/** Where a page's content may go, clear of the system bars and the buttons. */
val LocalStoryInsets = compositionLocalOf { PaddingValues(24.dp) }

/**
 * The Replay as a run of posters, scrolled down through.
 *
 * Nothing moves on by itself and nothing counts down: the finger is the clock.
 * Each page rises over the one before it on a curved edge, while that one sinks
 * back into the dark, and the scroll leans the type on both of them.
 *
 * One [SlideClock] per page drives everything on it. It runs while the page is
 * the one on screen, stops while a finger is held on it, and starts over once
 * the page has been left behind. A tap moves on, for anyone who would rather.
 */
@Composable
fun ReplayYearStories(
    year: ReplayYear,
    onClose: () -> Unit,
    onShare: (YearSlide) -> Unit,
    /** Holds everything while something (the share sheet) is up in front. */
    paused: Boolean = false,
    start: YearSlide = YearSlide.OPENER,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val slides = year.slides
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val pager = rememberPagerState(slides.indexOf(start).coerceAtLeast(0)) { slides.size }
    val current = pager.currentPage
    val slide = slides[current.coerceIn(slides.indices)]
    val times = remember(slides) { List(slides.size) { mutableFloatStateOf(0f) } }
    val beats = remember(slides) { List(slides.size) { HapticBeats() } }
    var held by remember { mutableStateOf(false) }

    // Off screen the story stops where it is, music and all.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onScreen by lifecycle.currentStateFlow.collectAsState()
    val stopped = held || paused || !onScreen.isAtLeast(Lifecycle.State.STARTED)

    LaunchedEffect(current, stopped) {
        if (stopped) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            withFrameMillis { now ->
                val step = (now - last).coerceAtMost(64L)
                last = now
                // A page starts telling its piece as soon as its edge is well in view.
                val peek = pager.currentPageOffsetFraction
                val coming = if (peek > PEEK) current + 1 else if (peek < -PEEK) current - 1 else current
                for (page in setOf(current, coming)) {
                    val from = times.getOrNull(page)?.floatValue ?: continue
                    times[page].floatValue = from + step
                    val hit = beats[page].strongestBetween(if (from == 0f) -1f else from, from + step)
                    if (hit != null && !(reduceMotion && hit == Haptic.Tick)) haptics.play(hit)
                }
            }
        }
    }
    LaunchedEffect(pager.settledPage) {
        times.forEachIndexed { i, time -> if (i > pager.settledPage || i < pager.settledPage - 1) time.floatValue = 0f }
    }

    var muted by remember { mutableStateOf(readMuted(context)) }
    Soundtrack(year, slide, stopped, muted)

    fun goTo(page: Int, millis: Int = 700) {
        if (page !in slides.indices) return
        scope.launch {
            if (reduceMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page, animationSpec = tween(millis, easing = Glide))
        }
    }

    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val insets = PaddingValues(
        start = 22.dp,
        end = 22.dp,
        top = safe.calculateTopPadding() + 62.dp,
        bottom = safe.calculateBottomPadding() + 64.dp,
    )
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VerticalPager(
            state = pager,
            beyondViewportPageCount = 1,
            flingBehavior = PagerDefaults.flingBehavior(
                pager,
                snapAnimationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMediumLow * 0.7f),
                snapPositionalThreshold = 0.22f,
            ),
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val offset = remember(page) { { pager.currentPage - page + pager.currentPageOffsetFraction } }
            val clock = remember(page, reduceMotion) { SlideClock({ times[page].floatValue }, reduceMotion, beats[page]) }
            val actions = remember(page) { StoryActions(share = { onShare(slides[page]) }, replay = { goTo(0, 2_400) }) }
            CompositionLocalProvider(
                LocalSlideClock provides clock,
                LocalPageOffset provides offset,
                LocalStoryActions provides actions,
                LocalStoryInsets provides insets,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .stacked(slides[page].look(year).pop, offset)
                        .pointerInput(page) {
                            detectTapGestures(
                                onPress = {
                                    tryAwaitRelease()
                                    held = false
                                },
                                onLongPress = { held = true },
                                onTap = { goTo(page + 1) },
                            )
                        },
                ) { YearSlideContent(slides[page], year) }
            }
        }

        val ink by animateColorAsState(slide.look(year).ink, tween(260), label = "story-ink")
        Row(
            Modifier.fillMaxWidth().padding(top = safe.calculateTopPadding() + 8.dp, start = 22.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Mark(ink)
            Spacer(Modifier.weight(1f))
            Round(
                if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                stringResource(if (muted) R.string.replay_year_unmute else R.string.replay_year_mute),
                ink,
            ) {
                muted = !muted
                writeMuted(context, muted)
            }
            Round(Icons.Rounded.Close, stringResource(R.string.close_replay), ink, onClose)
        }
        if (slide != YearSlide.SUMMARY) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = safe.calculateBottomPadding() + 8.dp, start = 12.dp, end = 12.dp)) {
                ScrollHint(ink, { times[current].floatValue }, reduceMotion, Modifier.align(Alignment.Center))
                Round(Icons.Rounded.IosShare, stringResource(R.string.share_my_replay), ink, modifier = Modifier.align(Alignment.CenterEnd)) { onShare(slide) }
            }
        }
    }
}

/** The clip each page is scored with: the best part of a song that belongs to it. */
@Composable
private fun Soundtrack(year: ReplayYear, slide: YearSlide, stopped: Boolean, muted: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember { YearClipPlayer(context.applicationContext, scope) }
    val starts = remember { mutableStateMapOf<String, BestPartStart>() }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(muted) { player.muted = muted }
    LaunchedEffect(stopped) { player.hold(stopped) }
    // Every page's best part is looked up at once, in the order they are told.
    LaunchedEffect(year) {
        val gate = Semaphore(LOOKUPS_AT_ONCE)
        year.slides.mapNotNull { year.clips[it] }.distinctBy { it.videoId }.forEach { song ->
            BestParts.known(song.videoId)?.let { starts[song.videoId] = it }
            launch {
                if (song.videoId in starts) return@launch
                gate.withPermit { starts[song.videoId] = BestParts.startFor(context.applicationContext, song) }
            }
        }
    }
    LaunchedEffect(slide) {
        // A page with nothing of its own keeps what is playing, rather than falling silent.
        val song = year.clips[slide] ?: return@LaunchedEffect
        delay(SETTLE_MS) // Flicking past several pages plays only the one stopped at.
        withTimeoutOrNull(LOOKUP_MAX_MS) { while (song.videoId !in starts) delay(50) }
        player.play(clipOf(player, song, starts, slide))
        year.slides.getOrNull(year.slides.indexOf(slide) + 1)?.let { next ->
            delay(PRIME_AFTER_MS)
            player.prime(year.clips[next]?.let { clipOf(player, it, starts, next) })
        }
    }
}

private fun clipOf(player: YearClipPlayer, song: Song, starts: Map<String, BestPartStart>, slide: YearSlide): YearClipPlayer.Clip? {
    val best = starts[song.videoId] ?: BestPartStart(BestPart.fallbackMs(0), BestPartStart.Source.FALLBACK)
    // The best part starts a quarter-second before its line is sung (see BestPart.snap).
    return player.clipFor(song, (best.startMs + SNAP_LEAD_MS + SETTLE_MS - slide.revealAtMs).coerceAtLeast(0))
}

// ── The stack ───────────────────────────────────────────────────────────────

/** Pages below rise on a curved edge; pages above sink back and darken under them. */
private fun Modifier.stacked(edge: Color, offset: () -> Float): Modifier = graphicsLayer {
    val o = offset()
    if (o > 0f) {
        translationY = size.height * o * 0.74f
        scaleX = 1f - 0.08f * o
        scaleY = scaleX
    } else if (o < 0f && o > -1f) {
        clip = true
        shape = RisingEdge(sin(-o * PI.toFloat()) * 74.dp.toPx())
    }
}.drawWithContent {
    drawContent()
    val o = offset()
    if (o > 0f) drawRect(Color.Black, alpha = (o * 0.7f).coerceAtMost(1f))
    if (o < 0f && o > -1f) {
        val depth = sin(-o * PI.toFloat()) * 74.dp.toPx()
        val rim = Path().apply { moveTo(0f, depth); quadraticTo(size.width / 2f, -depth, size.width, depth) }
        drawPath(rim, edge, style = androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx()))
    }
}

/** A page whose top edge bows upward by [depth]. */
private class RisingEdge(private val depth: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(
        Path().apply {
            moveTo(0f, depth)
            quadraticTo(size.width / 2f, -depth, size.width, depth)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        },
    )
}

// ── Furniture ───────────────────────────────────────────────────────────────

@Composable
internal fun Mark(ink: Color) = Icon(
    painter = painterResource(R.drawable.ic_logo),
    contentDescription = null,
    tint = ink,
    modifier = Modifier.size(width = 44.dp, height = 30.dp),
)

@Composable
private fun Round(icon: ImageVector, said: String, ink: Color, onClick: () -> Unit) = Round(icon, said, ink, Modifier, onClick)

@Composable
private fun Round(icon: ImageVector, said: String, ink: Color, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
) { Icon(icon, said, tint = ink, modifier = Modifier.size(24.dp)) }

/** Two strokes falling, once the page has had time to say its piece. */
@Composable
private fun ScrollHint(ink: Color, elapsed: () -> Float, reduceMotion: Boolean, modifier: Modifier) {
    Spacer(
        modifier.size(width = 30.dp, height = 48.dp).drawBehind {
            val t = elapsed() - HINT_AFTER_MS
            if (t <= 0f) return@drawBehind
            val shown = (t / 500f).coerceAtMost(1f)
            for (i in 0..1) {
                val p = if (reduceMotion) 0.5f else ((t / 1_500f) + i * 0.5f) % 1f
                val y = size.height * (0.2f + 0.45f * p)
                val alpha = shown * sin(p * PI.toFloat())
                val wing = 9.dp.toPx()
                listOf(-1f, 1f).forEach { side ->
                    drawLine(ink.copy(alpha = alpha), Offset(center.x + side * wing, y), Offset(center.x, y + wing * 0.62f), 3.dp.toPx(), StrokeCap.Round)
                }
            }
        },
    )
}

/**
 * [slide] as it stands with everything landed, without the buttons. What the
 * shared picture is made from.
 */
@Composable
internal fun YearCardStill(year: ReplayYear, slide: YearSlide, modifier: Modifier = Modifier) {
    val clock = remember { SlideClock({ STILL_AT_MS }, reduceMotion = false) }
    CompositionLocalProvider(
        LocalSlideClock provides clock,
        LocalStoryActions provides null,
        LocalStoryInsets provides PaddingValues(start = 22.dp, end = 22.dp, top = 66.dp, bottom = 24.dp),
    ) {
        Box(modifier) {
            YearSlideContent(slide, year)
            Row(Modifier.padding(start = 22.dp, top = 20.dp)) { Mark(slide.look(year).ink) }
        }
    }
}

private fun prefs(context: Context) = context.getSharedPreferences("replay_year", Context.MODE_PRIVATE)

private fun readMuted(context: Context): Boolean =
    runCatching { prefs(context).getBoolean("muted", false) }.getOrDefault(false)

private fun writeMuted(context: Context, muted: Boolean) {
    runCatching { prefs(context).edit().putBoolean("muted", muted).apply() }
}

private val Glide = CubicBezierEasing(0.7f, 0f, 0.18f, 1f)

/** When a page is photographed: everything on it has landed by then. */
internal const val STILL_AT_MS = 12_000f

/** How much of a page has to be in view before it starts. */
private const val PEEK = 0.1f

private const val HINT_AFTER_MS = 3_800f
private const val LOOKUPS_AT_ONCE = 3
private const val LOOKUP_MAX_MS = 2_500L
private const val SETTLE_MS = 180L
private const val PRIME_AFTER_MS = 1_200L
private const val SNAP_LEAD_MS = 250L
