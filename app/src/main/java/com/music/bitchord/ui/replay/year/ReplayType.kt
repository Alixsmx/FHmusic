package com.music.bitchord.ui.replay.year

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.music.bitchord.R
import com.music.bitchord.ui.haptics.Haptic
import kotlin.math.sin

/** How far the page is from resting on screen: 0 at rest, -1 a page below, 1 a page above. */
val LocalPageOffset = compositionLocalOf<() -> Float> { { 0f } }

@OptIn(ExperimentalTextApi::class)
private fun cut(weight: Int) = Font(
    R.font.anybody,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(88f)),
)

/** The story's text face: the same letters as the posters, at a reading width. */
val StoryFace = FontFamily(cut(500), cut(600), cut(700), cut(900))

val Lead = TextStyle(fontFamily = StoryFace, fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.W700, letterSpacing = (-0.4).sp)
val Note = TextStyle(fontFamily = StoryFace, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.W600)

/**
 * Letters whose width can be set freely.
 *
 * The face has a width axis from very narrow to very wide, so a line can be
 * made to fill any box exactly by choosing the width of its letters rather than
 * stretching them. The axis is sampled in steps, one paint each, and anything
 * between two steps is a scale too small to see, which is what lets the widths
 * move every frame without making a typeface every frame.
 */
internal class StretchFace private constructor(base: Typeface) {
    private val paints = Array(STEPS) { step ->
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
            typeface = base
            fontVariationSettings = "'wdth' ${MIN + step * STEP}, 'wght' 900"
        }
    }
    private val advances = HashMap<Char, FloatArray>()

    /** The advance of [char] at [axis], for a text size of one. */
    private fun advance(char: Char, axis: Float): Float {
        val table = advances.getOrPut(char) {
            FloatArray(STEPS) { step ->
                paints[step].run {
                    textSize = 1_000f
                    textScaleX = 1f
                    measureText(char.toString()) / 1_000f
                }
            }
        }
        val at = ((axis - MIN) / STEP).coerceIn(0f, STEPS - 1f)
        val low = at.toInt().coerceAtMost(STEPS - 2)
        return table[low] + (table[low + 1] - table[low]) * (at - low)
    }

    private fun total(text: String, axis: Float, swing: (Int) -> Float, grow: (Int) -> Float): Float {
        var sum = 0f
        for (i in text.indices) sum += advance(text[i], (axis + swing(i)).coerceIn(MIN, MAX)) * grow(i)
        return sum
    }

    /** The tallest capitals [text] can have in [width] and still look like letters. */
    fun tallest(text: String, width: Float): Float =
        width / (total(text, MIN, { 0f }, { 1f }) * SQUEEZE).coerceAtLeast(0.01f) * CAP

    /**
     * Draws [text] across exactly [width] with capitals [cap] high, standing on
     * [baseline]. [swing] moves each letter along the width axis, and the rest
     * give way to it; [grow] is how much of its width each letter takes yet.
     */
    fun draw(
        scope: DrawScope,
        text: String,
        left: Float,
        baseline: Float,
        width: Float,
        cap: Float,
        color: Color,
        swing: (Int) -> Float = { 0f },
        grow: (Int) -> Float = { 1f },
        rise: (Int) -> Float = { 1f },
    ) {
        if (text.isEmpty() || width <= 1f || cap <= 1f) return
        val size = cap / CAP
        var low = MIN - 60f
        var high = MAX + 60f
        repeat(12) {
            val mid = (low + high) / 2f
            if (total(text, mid, swing, grow) * size < width) low = mid else high = mid
        }
        val axis = (low + high) / 2f
        val scale = (width / (total(text, axis, swing, grow) * size).coerceAtLeast(0.01f)).coerceIn(0.4f, 2.6f)
        val argb = color.toArgb()
        scope.drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            var x = left
            text.forEachIndexed { i, char ->
                val own = (axis + swing(i)).coerceIn(MIN, MAX)
                val wanted = advance(char, own) * size * scale * grow(i)
                val up = rise(i)
                if (wanted > 0.5f && up > 0.01f && char != ' ') {
                    val step = ((own - MIN) / STEP + 0.5f).toInt().coerceIn(0, STEPS - 1)
                    val paint = paints[step]
                    paint.textSize = size
                    paint.textScaleX = wanted / (advance(char, MIN + step * STEP) * size).coerceAtLeast(0.01f)
                    paint.color = argb
                    if (up < 0.999f) {
                        native.save()
                        native.clipRect(x - size, baseline - cap * 1.35f, x + wanted + size, baseline + cap * 0.3f)
                        native.drawText(char.toString(), x, baseline + (1f - up) * cap * 1.6f, paint)
                        native.restore()
                    } else {
                        native.drawText(char.toString(), x, baseline, paint)
                    }
                }
                x += wanted
            }
        }
    }

    companion object {
        private const val MIN = 50f
        private const val MAX = 150f
        private const val STEPS = 26
        private const val STEP = (MAX - MIN) / (STEPS - 1)

        /** Capital height of the face, as a share of its size. */
        private const val CAP = 0.675f

        /** How far below its narrowest cut a letter may still be squeezed. */
        private const val SQUEEZE = 0.72f

        @Volatile
        private var shared: StretchFace? = null

        /** Used on the drawing thread only, like the paints it holds. */
        fun of(context: Context): StretchFace = shared ?: StretchFace(
            runCatching { ResourcesCompat.getFont(context, R.font.anybody) }.getOrNull() ?: Typeface.DEFAULT_BOLD,
        ).also { shared = it }

        fun needsHeadroom(text: String) = text.any { it in "ĆŃÓŚŹŻÁÉÍÚÜÖÄÇŠŽČŘĚÝÑ" }
        fun needsFootroom(text: String) = text.any { it in "ĄĘÇ,;Q" }
    }
}

@Composable
internal fun rememberStretchFace(): StretchFace {
    val context = LocalContext.current
    return remember(context) { StretchFace.of(context) }
}

/** [text] in up to [max] lines of about the same length, for a poster. */
fun posterLines(text: String, max: Int = 3): List<String> {
    // "(feat. …)" and "[Remastered]" are not what the song is called.
    val short = text.substringBefore(" (").substringBefore(" [").ifBlank { text }.uppercase(java.util.Locale("pl"))
    val words = short.split(' ').filter { it.isNotBlank() }
    if (words.size <= 1) return listOf(short)
    val lines = ((short.length + 7) / 9).coerceIn(1, minOf(max, words.size))
    val target = short.length / lines.toFloat()
    val out = ArrayList<String>()
    var line = ""
    words.forEach { word ->
        val joined = if (line.isEmpty()) word else "$line $word"
        if (line.isNotEmpty() && out.size < lines - 1 && joined.length > target * 1.15f) {
            out += line
            line = word
        } else {
            line = joined
        }
    }
    return out + line
}

/**
 * Lines of enormous type, each one filling the width of its box whatever it
 * says, with a wave running through the widths of its letters. They unfold from
 * the left as the page arrives, and lean as the page is scrolled.
 *
 * [lines] is read while drawing, so a figure can count without composing.
 */
@Composable
fun PosterText(
    lines: () -> List<String>,
    start: Long,
    color: (Int) -> Color,
    modifier: Modifier = Modifier,
    /** How the height is shared between the lines; even when null. */
    shares: List<Float>? = null,
    /** 0 stands the lines at the top of the box, 1 at its foot. */
    gravity: Float = 0f,
    stagger: Long = 150L,
    wave: Float = 16f,
    haptic: Haptic? = Haptic.Tap,
    said: String = lines().joinToString(" "),
) {
    val clock = LocalSlideClock.current
    val offset = LocalPageOffset.current
    val face = rememberStretchFace()
    if (haptic != null) lines().indices.forEach { clock.beat(start + it * stagger + 200, haptic) }
    Spacer(
        modifier.semantics { contentDescription = said }.drawBehind {
            val now = lines()
            if (now.isEmpty()) return@drawBehind
            val t = clock.elapsed()
            val still = clock.reduceMotion
            val gap = 8.dp.toPx()
            val sum = now.indices.sumOf { (shares?.getOrNull(it) ?: 1f).toDouble() }.toFloat()
            val room = size.height - gap * (now.size - 1)
            val heads = now.map { if (StretchFace.needsHeadroom(it)) 0.24f else 0f }
            val feet = now.map { if (StretchFace.needsFootroom(it)) 0.2f else 0f }
            val caps = now.mapIndexed { i, line ->
                val slot = room * (shares?.getOrNull(i) ?: 1f) / sum
                minOf(slot / (1f + heads[i] + feet[i]), face.tallest(line, size.width))
            }
            val used = caps.indices.sumOf { (caps[it] * (1f + heads[it] + feet[it])).toDouble() }.toFloat() + gap * (now.size - 1)
            var y = (size.height - used).coerceAtLeast(0f) * gravity
            now.forEachIndexed { i, line ->
                val cap = caps[i]
                val from = start + i * stagger
                val lean = if (still) 0f else offset() * 46f
                val ramp = window(t, from + 300, 900)
                val beat = if (still) 0f else wave * ramp
                face.draw(
                    scope = this,
                    text = line,
                    left = 0f,
                    baseline = y + cap * (1f + heads[i]),
                    width = size.width,
                    cap = cap,
                    color = color(i),
                    swing = { c -> beat * sin(t / 430f - c * 0.85f + i * 1.7f) + lean * sin(c * 1.4f + i) },
                    grow = { c -> if (still) 1f else 0.04f + 0.96f * easeOutBack(window(t, from + c * LETTER_MS, 560)) },
                    rise = { c -> if (still) window(t, from, 200) else easeOutCubic(window(t, from + c * LETTER_MS, 420)) },
                )
                y += cap * (1f + heads[i] + feet[i]) + gap
            }
        },
    )
}

/** A figure that runs up to [target], zero-padded so it never changes shape, split into lines of three digits. */
@Composable
fun rememberCounter(target: Long, start: Long, duration: Long): () -> List<String> {
    val clock = LocalSlideClock.current
    for (k in 1 until 14) {
        val p = 1.0 - Math.cbrt(1.0 - k / 14.0)
        clock.beat(start + (duration * p).toLong(), Haptic.Tick)
    }
    clock.beat(start + duration, Haptic.Slam)
    return remember(target, start, duration, clock) {
        val digits = target.toString().length
        val head = (digits - 1) % 3 + 1
        val count = {
            val p = if (clock.reduceMotion) 1f else easeOutCubic(window(clock.elapsed(), start, duration))
            val shown = (target * p.toDouble()).toLong().toString().padStart(digits, '0')
            listOf(shown.take(head)) + shown.drop(head).chunked(3)
        }
        count
    }
}

private const val LETTER_MS = 48L
