package com.music.bitchord.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** The logo's way in from above and its rest, before the curtain goes. */
private const val COMES_S = 0.55f
private const val RESTS_S = 0.73f
private const val LONGEST_FRAME_S = 0.05f

/** How long the curtain takes to fall: the shortest, and the longest that can be chosen. */
val IntroSeconds = 0.9f..2f

/** How far the cloth's sides trail behind the logo. */
private const val TRAILS = 0.2f
private const val FOLDS = 48

/** 0 to 1, gently at both ends. */
private fun ease(t: Float): Float {
    val a = t.coerceIn(0f, 1f).pow(2.4f)
    val b = (1f - t.coerceIn(0f, 1f)).pow(2.4f)
    return a / (a + b)
}

/**
 * The app opening: the logo drops in from above, then falls on and takes the curtain with it, whose
 * edge waves as it goes. [seconds] is the fall alone; [opened] goes from 0 to 1 with it, for what is behind.
 */
@Composable
fun FhIntro(opened: MutableFloatState, seconds: Float, modifier: Modifier = Modifier, onDone: () -> Unit) {
    val time = remember { mutableFloatStateOf(0f) }
    val logo = painterResource(R.drawable.ic_logo)
    val cloth = remember { Path() }
    val hem = remember { Path() }
    // Less on a tall screen, where the same time is a longer way.
    val trails = remember { mutableFloatStateOf(TRAILS) }
    LaunchedEffect(Unit) {
        opened.floatValue = 0f
        // The page is built under it meanwhile, in frames as long as the whole opening on a slow TV: each
        // counts for a few at most, so all of it is seen, if a little later.
        var last = withFrameNanos { it }
        while (time.floatValue < RESTS_S + seconds) withFrameNanos {
            time.floatValue += ((it - last) / 1_000_000_000f).coerceAtMost(LONGEST_FRAME_S)
            last = it
            opened.floatValue = ease((time.floatValue - RESTS_S) / seconds / (1f - trails.floatValue))
        }
        opened.floatValue = 1f
        onDone()
    }
    Canvas(modifier.fillMaxSize().onSizeChanged { trails.floatValue = TRAILS * minOf(1f, 1.3f * it.width / it.height.coerceAtLeast(1)) }) {
        val (w, h) = size
        val p = ((time.floatValue - RESTS_S) / seconds).coerceIn(0f, 1f)
        val lively = sin(PI.toFloat() * p)
        val spare = h * 0.08f
        hem.rewind()
        for (i in 0..FOLDS) {
            val across = i / FOLDS.toFloat() - 0.5f
            val y = -spare + (h + 2 * spare) * ease((p - trails.floatValue * sin(PI.toFloat() * across).pow(2)) / (1f - trails.floatValue)) +
                minOf(w, h) * 0.035f * lively * sin(across * 11f - p * 7f)
            if (i == 0) hem.moveTo(0f, y) else hem.lineTo(w * i / FOLDS, y)
        }
        cloth.rewind()
        cloth.addPath(hem)
        cloth.lineTo(w, h + 9f)
        cloth.lineTo(0f, h + 9f)
        cloth.close()
        drawPath(cloth, Color.Black)
        drawPath(hem, Color.White, alpha = 0.3f * lively, style = Stroke(1.dp.toPx()))
        val wide = minOf(w * 0.42f, h * 0.5f)
        val high = wide * 484f / 730f
        val above = (1f - (time.floatValue / COMES_S).coerceAtMost(1f)).pow(4) * h * 0.75f
        translate((w - wide) / 2f, (h - high) / 2f - above + h * 1.16f * opened.floatValue) {
            with(logo) { draw(Size(wide, high)) }
        }
    }
}

/** How what is behind the opening comes forward as it parts. */
fun behindIntro(opened: Float): Float = 1.06f - 0.06f * opened
