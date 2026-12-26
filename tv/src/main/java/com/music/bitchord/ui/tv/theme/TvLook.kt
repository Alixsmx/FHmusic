package com.music.bitchord.ui.tv.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.settings.TvPrefs

/** An accent the focused control can take. */
data class TvAccent(val id: String, val title: String, val color: Color)

/** What the look settings come to, ready to draw with. Snapshot state all through. */
object TvLook {
    val accents = listOf(
        TvAccent("white", "Biały", Color.White),
        TvAccent("cover", "Z okładki", Color.White),
        TvAccent("red", "Czerwony", Color(0xFFFF3B4E)),
        TvAccent("pink", "Różowy", Color(0xFFFF5FA2)),
        TvAccent("violet", "Fioletowy", Color(0xFF9B7BFF)),
        TvAccent("blue", "Niebieski", Color(0xFF4AA3FF)),
        TvAccent("teal", "Turkusowy", Color(0xFF3FD0C9)),
        TvAccent("orange", "Pomarańczowy", Color(0xFFFF9A3D)),
        TvAccent("gold", "Złoty", Color(0xFFFFCB45)),
        TvAccent("silver", "Srebrny", Color(0xFFC9CCD6)),
    )

    /** The playing cover's colour, set by the canvas; the "cover" accent follows it. */
    var cover by mutableStateOf<Color?>(null)

    /** The focused platter. */
    val platter: Color by derivedStateOf {
        when (val id = TvPrefs.accent.value) {
            "cover" -> cover?.let(::bright) ?: Color.White
            else -> accents.firstOrNull { it.id == id }?.color ?: Color.White
        }
    }

    val onPlatter: Color by derivedStateOf { if (platter.luminance() > 0.22f) Color(0xFF0C0C0E) else Color.White }

    val font: FontFamily by derivedStateOf {
        when (TvPrefs.font.value) {
            "google_sans" -> TvGoogleSans
            "minecraft" -> TvMinecraft
            "system" -> FontFamily.SansSerif
            "serif" -> FontFamily.Serif
            else -> TvSFProDisplay
        }
    }

    /** A cover's corners, of a card [scale] times the usual. */
    val card: Shape by derivedStateOf { TvPrefs.corners.value.let { if (it >= 100) CircleShape else RoundedCornerShape(it.dp) } }

    /** Rows, buttons and fields: never quite a circle. */
    fun control(usual: Int): Shape = RoundedCornerShape((usual * (TvPrefs.corners.value.coerceAtMost(24) / 10f)).coerceIn(0f, 24f).dp)

    val gap: Dp get() = TvPrefs.cardGap.value.dp

    fun width(usual: Dp): Dp = if (usual == Dp.Unspecified) usual else usual * TvPrefs.cardSize.value

    /** The deep colour the canvas takes from a cover, light enough to be a platter. */
    private fun bright(c: Color): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt(), hsv)
        hsv[1] = hsv[1].coerceAtMost(0.62f)
        hsv[2] = 0.96f
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}
