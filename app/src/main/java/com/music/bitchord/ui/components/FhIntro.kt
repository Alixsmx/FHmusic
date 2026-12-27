package com.music.bitchord.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp

/** The mark's two letters, as drawn in ic_logo: x, y in a 730 by 484 field. */
private val LetterF = floatArrayOf(
    295f, 153.2f, 291.1f, 153.8f, 287.6f, 154.8f, 284.3f, 156.3f, 281.4f, 158.3f, 278.7f, 160.9f, 274.1f, 167.3f, 183.5f, 373.3f,
    241.9f, 349.4f, 271.1f, 283.4f, 321.2f, 281.1f, 347.6f, 240.8f, 289.1f, 240.8f, 309.6f, 197f, 417f, 195.2f, 444.9f, 153.2f,
)
private val LetterH = floatArrayOf(
    494.5f, 154.4f, 457.2f, 238.5f, 413.4f, 239.1f, 426.3f, 208.7f, 372f, 234.9f, 320f, 342.9f, 365.6f, 340.6f, 394.2f, 279.2f,
    440.9f, 278.7f, 414.6f, 338.3f, 460.1f, 335.3f, 546.5f, 136.9f,
)
private const val CENTRE_X = 365f
private const val CENTRE_Y = 255f
private const val WIDE = 363f

/** The letters' own lean: how far right a stroke goes for each step up. The screen parts along it. */
private const val LEAN = 0.44f

/** All of it, from black to the app. */
private const val INTRO_MS = 1_650f
private const val LONGEST_FRAME_MS = 50f
private const val MEET = 0.30f
private const val PART = 0.44f

private val Out = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val Pull = CubicBezierEasing(0.72f, 0f, 0.12f, 1f)

private fun letter(points: FloatArray) = Path().apply {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
    close()
}

/**
 * The app opening: F and H meet, then part along their own lean — F down, H up —
 * each pulling its half of the screen away and leaving the app behind them.
 *
 * [opened] goes from 0 to 1 as they part, for what is behind to move with them.
 */
@Composable
fun FhIntro(opened: MutableFloatState, modifier: Modifier = Modifier, onDone: () -> Unit) {
    val progress = remember { mutableFloatStateOf(0f) }
    val f = remember { letter(LetterF) }
    val h = remember { letter(LetterH) }
    LaunchedEffect(Unit) {
        opened.floatValue = 0f
        // The page is built under it meanwhile, in frames as long as the whole opening on a slow TV: each
        // counts for a few at most, so all of it is seen, if a little later.
        var last = withFrameNanos { it }
        while (progress.floatValue < 1f) withFrameNanos {
            progress.floatValue = (progress.floatValue + ((it - last) / 1_000_000f).coerceAtMost(LONGEST_FRAME_MS) / INTRO_MS).coerceAtMost(1f)
            last = it
            opened.floatValue = Pull.transform(((progress.floatValue - PART) / (1f - PART)).coerceIn(0f, 1f))
        }
        opened.floatValue = 1f
        onDone()
    }
    Canvas(modifier.fillMaxSize()) { opening(progress.floatValue, opened.floatValue, f, h) }
}

private fun DrawScope.opening(t: Float, open: Float, f: Path, h: Path) {
    val met = Out.transform((t / MEET).coerceIn(0f, 1f))
    // A breath in before they let go.
    val held = ((t - MEET) / (PART - MEET)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    val far = size.height * 1.12f * open
    val unit = minOf(size.width * 0.46f, size.height * 0.62f) / WIDE
    val apart = unit * (70f * (1f - met) - 7f * held * (1f - open))
    // Both halves of the screen first, so neither cuts into the other's letter.
    screen(open, down = false)
    screen(open, down = true)
    letter(f, far + apart, down = true, unit, met, open)
    letter(h, far + apart, down = false, unit, met, open)
}

/** One side of the screen, on its way out along the lean. */
private fun DrawScope.screen(open: Float, down: Boolean) {
    val way = if (down) 1f else -1f
    val panel = Offset(-LEAN * size.height * 1.12f * open * way, size.height * 1.12f * open * way)
    val middle = size.width / 2f
    val reach = size.height * 1.3f
    fun edge(y: Float) = middle + (size.height / 2f - y) * LEAN
    // The edge that uncovers the app leans too, higher at the split.
    val lift = size.width * 0.05f
    val side = Path().apply {
        if (down) {
            // A hair over the other half, so nothing shows through where they meet.
            moveTo(edge(-lift) + 1f, -lift); lineTo(edge(reach) + 1f, reach); lineTo(-reach, reach); lineTo(-reach, lift); close()
        } else {
            val end = size.height
            moveTo(edge(end + lift), end + lift); lineTo(edge(end - reach), end - reach); lineTo(size.width + reach, end - reach); lineTo(size.width + reach, end - lift); close()
        }
    }
    translate(panel.x, panel.y) {
        drawPath(side, Color.Black)
        if (open > 0f && open < 1f) {
            val glow = (1f - open).coerceAtMost(open * 6f).coerceIn(0f, 1f)
            val from = if (down) Offset(edge(-lift), -lift) else Offset(edge(size.height + lift), size.height + lift)
            val along = if (down) Offset(edge(size.height), size.height) else Offset(edge(0f), 0f)
            val across = if (down) Offset(-reach, lift) else Offset(size.width + reach, size.height - lift)
            drawLine(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f * glow), Color.Transparent), from, along), from, along, 1.5.dp.toPx())
            drawLine(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f * glow), Color.Transparent), from, across), from, across, 1.5.dp.toPx())
        }
    }
}

/** A letter [by] along the lean, and where it has just been. */
private fun DrawScope.letter(letter: Path, by: Float, down: Boolean, unit: Float, shown: Float, open: Float) {
    val way = if (down) 1f else -1f
    val moved = Offset(-LEAN * by * way, by * way)
    val trail = if (open in 0.02f..0.98f) 4 else 0
    for (i in trail downTo 0) {
        val lag = 1f - 0.05f * i
        val at = if (i == 0) moved else Offset(moved.x * lag, moved.y * lag)
        translate(size.width / 2f - CENTRE_X * unit + at.x, size.height / 2f - CENTRE_Y * unit + at.y) {
            scale(unit, unit, pivot = Offset.Zero) { drawPath(letter, Color.White, alpha = if (i == 0) shown else 0.10f * shown) }
        }
    }
}

/** How what is behind the opening comes forward as it parts. */
fun behindIntro(opened: Float): Float = 1.10f - 0.10f * opened

