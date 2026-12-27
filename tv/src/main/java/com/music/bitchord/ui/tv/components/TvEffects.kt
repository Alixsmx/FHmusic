package com.music.bitchord.ui.tv.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.TvPerf
import com.music.bitchord.data.settings.TvPrefs
import com.music.bitchord.ui.tv.theme.TvGlass
import com.music.bitchord.ui.tv.theme.TvLook
import com.music.bitchord.ui.tv.theme.TvType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The kinds of background, as Settings names them. */
val TvSkies = listOf("off" to "Wyłączone", "aurora" to "Zorza", "stars" to "Gwiazdy", "snow" to "Śnieg", "bubbles" to "Bąbelki", "waves" to "Fale")

/** The same numbers each start, 0..1. */
private fun noise(i: Int, k: Int): Float {
    val x = sin(i * 127.1 + k * 311.7) * 43758.5453
    return (x - kotlin.math.floor(x)).toFloat()
}

/**
 * What drifts behind the pages. Its clock ticks [TvPerf.skyFrames] times a second
 * and is read only in the draw pass, so nothing recomposes; it stops while the
 * app is away or [paused].
 */
@Composable
fun TvSky(paused: Boolean, modifier: Modifier = Modifier) {
    val kind = TvPrefs.sky.value
    if (kind == "off") return
    val seconds = remember { mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    val still = !TvPerf.lively && TvPerf.tier != TvPerf.Tier.LITE
    LaunchedEffect(kind, paused, still, owner) {
        if (paused || still) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val step = 1000L / TvPerf.skyFrames
                delay(step)
                seconds.floatValue += step / 1000f
            }
        }
    }
    Canvas(modifier.fillMaxSize()) { sky(kind, seconds.floatValue, TvPrefs.skyPower.value / 100f, TvLook.cover ?: Color(0xFF7A3CFF)) }
}

private fun DrawScope.sky(kind: String, t: Float, power: Float, tint: Color) {
    val (w, h) = size
    when (kind) {
        "aurora" -> listOf(tint, Color(0xFFFF2B4A), Color(0xFF3C6BFF)).forEachIndexed { i, c ->
            val at = Offset(w / 2 + w * 0.45f * cos(t * (0.10f + 0.03f * i) + i * 2.1f), h / 2 + h * 0.42f * sin(t * (0.13f - 0.02f * i) + i * 1.3f))
            val r = w * (0.42f - 0.05f * i)
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.34f * power), Color.Transparent), at, r), r, at)
        }
        "stars" -> repeat(90) { i ->
            val lit = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * (0.5f + noise(i, 4)) + 9f * noise(i, 5)))
            drawCircle(Color.White.copy(alpha = 0.62f * lit * power), (0.5f + 1.0f * noise(i, 6)).dp.toPx(), Offset(noise(i, 1) * w, (noise(i, 2) * h + t * (1f + 2f * noise(i, 3))) % h))
        }
        "snow" -> repeat(60) { i ->
            val deep = 0.4f + 0.6f * noise(i, 3)
            drawCircle(
                Color.White.copy(alpha = 0.5f * deep * power), (0.7f + 1.3f * deep).dp.toPx(),
                Offset(noise(i, 1) * w + 16.dp.toPx() * sin(t * 0.7f * deep + 7f * noise(i, 4)), (noise(i, 2) * h + t * 24.dp.toPx() * deep) % h),
            )
        }
        "bubbles" -> repeat(16) { i ->
            val r = (8f + 34f * noise(i, 3)).dp.toPx()
            val at = Offset(noise(i, 1) * w + 12.dp.toPx() * sin(t * 0.4f + i), h + r - (noise(i, 2) * h + t * (6f + 9f * noise(i, 5)).dp.toPx()) % (h + 2 * r))
            drawCircle(Color.White.copy(alpha = 0.045f * power), r, at)
            drawCircle(Color.White.copy(alpha = 0.20f * power), r, at, style = Stroke(1.dp.toPx()))
        }
        "waves" -> repeat(4) { i ->
            val path = androidx.compose.ui.graphics.Path()
            val base = h * (0.62f + 0.1f * i)
            path.moveTo(0f, h)
            for (s in 0..24) {
                val x = w * s / 24f
                path.lineTo(x, base + h * 0.05f * sin(s * 0.42f + t * (0.35f + 0.1f * i) + i * 1.7f))
            }
            path.lineTo(w, h)
            path.close()
            drawPath(path, tint.copy(alpha = 0.10f * power))
        }
    }
}

/** The openings, as Settings names them. */
val TvIntros = listOf("split" to "Spadająca kurtyna", "gleam" to "Błysk", "rings" to "Kręgi", "zoom" to "Zbliżenie", "off" to "Wyłączona")

/** The mark over the app while it draws its first page; a key or [IntroMs] ends it. */
@Composable
fun TvIntro(onDone: () -> Unit) {
    val kind = TvPrefs.intro.value
    val began = remember { mutableLongStateOf(0L) }
    val progress = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (kind == "off" || !TvPerf.lively) {
            onDone()
            return@LaunchedEffect
        }
        while (progress.floatValue < 1f) withFrameNanos {
            if (began.longValue == 0L) began.longValue = it
            progress.floatValue = ((it - began.longValue) / 1_000_000f / IntroMs).coerceAtMost(1f)
        }
        onDone()
    }
    if (kind == "off") return
    fun came() = 1f - (1f - (progress.floatValue / 0.45f).coerceAtMost(1f)).let { it * it * it }
    fun gone() = ((progress.floatValue - 0.68f) / 0.32f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - gone() }
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.height * (0.35f + 0.45f * came())
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFA2D48).copy(alpha = 0.5f * came()), Color.Transparent), center, r), r, center)
            if (kind == "rings") repeat(3) { i ->
                val k = (progress.floatValue * 1.3f - 0.12f * i).coerceIn(0f, 1f)
                drawCircle(Color(0xFFFA2D48).copy(alpha = 1f - k), size.height * (0.12f + 0.42f * k), center, style = Stroke(2.dp.toPx()))
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_logo),
            contentDescription = "FH Music",
            tint = Color.White,
            modifier = Modifier.width(190.dp).graphicsLayer {
                val s = 0.85f + 0.15f * came() + if (kind == "zoom") 7f * gone() * gone() else 0.08f * gone()
                scaleX = s
                scaleY = s
                alpha = came()
            },
        )
    }
}

private const val IntroMs = 1_400f

/** The time, again each minute. */
@Composable
fun rememberClock(pattern: String): String {
    val format = remember(pattern) { SimpleDateFormat(pattern, Locale.forLanguageTag("pl")) }
    var now by remember(pattern) { mutableStateOf(format.format(Date())) }
    LaunchedEffect(pattern) {
        while (true) {
            now = format.format(Date())
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    return now
}

fun clockPattern(choice: String) = if (choice == "12") "h:mm a" else "HH:mm"

/**
 * The screen at rest while music plays on: the cover and the time on black, moved
 * to another place each half minute so nothing burns into the panel.
 */
@Composable
fun TvAmbient(song: Song?, style: String) {
    var place by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            place++
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        if (style == "black") return@BoxWithConstraints
        val (wide, high) = 300.dp to if (style == "cover") 270.dp else 110.dp
        val x = (maxWidth - wide) * noise(place, 1)
        val y = (maxHeight - high) * noise(place, 2)
        Column(
            modifier = Modifier.offset(x, y).width(wide).graphicsLayer { alpha = 0.72f },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (style == "cover" && song != null) TvArtwork(url = song.thumbnailUrl, modifier = Modifier.size(150.dp))
            Text(rememberClock(clockPattern(TvPrefs.clock.value)), style = TvType.LargeTitle.copy(fontSize = 40.sp, lineHeight = 44.sp), color = TvGlass.TextPrimary)
            if (song != null) Text(
                "${song.title} · ${song.artist}", style = TvType.Callout, color = TvGlass.TextSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
        }
    }
}
