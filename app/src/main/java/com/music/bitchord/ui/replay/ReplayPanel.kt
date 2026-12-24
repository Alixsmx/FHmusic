package com.music.bitchord.ui.replay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.ROW_ART_PX

/**
 * How much has been listened to, and what led it: one quiet panel rather than a
 * row of cards. The time is the only large thing on it; under it runs the day,
 * a hair line for each hour as tall as its listening, and then the song, the
 * artist and the album, each a way in to its own chart.
 */
@Composable
internal fun ReplayPanel(cards: List<ReplayHeroCard>, onOpen: (ReplayStoryPage) -> Unit, modifier: Modifier = Modifier) {
    val time = cards.firstOrNull() ?: return
    val ink = MaterialTheme.colorScheme.onBackground
    val quiet = ink.copy(alpha = 0.6f)
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(ink.copy(alpha = 0.06f)).padding(vertical = 8.dp)) {
        Column(Modifier.fillMaxWidth().clickable { onOpen(time.page) }.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp)) {
            Row {
                Text(
                    time.value,
                    fontSize = 56.sp, lineHeight = 58.sp, fontWeight = FontWeight.W500, letterSpacing = (-2.2).sp,
                    color = ink, maxLines = 1, modifier = Modifier.alignByBaseline(),
                )
                Spacer(Modifier.width(8.dp))
                Text("min", fontSize = 20.sp, color = quiet, modifier = Modifier.alignByBaseline())
            }
            time.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (time.hours.any { it > 0 }) DayLine(time.hours, Modifier.fillMaxWidth().padding(top = 18.dp).height(38.dp))
        }
        cards.drop(1).forEach { card ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(card.page) }.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(card.artworkUrl, card.value, 44.dp, if (card.page == ReplayStoryPage.ARTISTS) CircleShape else RoundedCornerShape(7.dp), ROW_ART_PX)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(card.value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.W600, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(card.label, style = MaterialTheme.typography.bodyMedium, color = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Midnight to midnight in twenty-four strokes, growing once as they arrive. */
@Composable
private fun DayLine(hours: List<Long>, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val most = hours.max().coerceAtLeast(1L).toFloat()
    val peak = hours.indexOf(hours.max())
    Spacer(
        modifier.drawBehind {
            val wide = 3.dp.toPx()
            val step = (size.width - wide) / (hours.size - 1)
            hours.forEachIndexed { i, ms ->
                val x = wide / 2f + i * step
                val tall = (size.height - wide) * (0.04f + 0.96f * ms / most) * grown.value
                drawLine(ink.copy(alpha = if (i == peak) 1f else 0.32f), Offset(x, size.height - wide / 2f), Offset(x, size.height - wide / 2f - tall), wide, StrokeCap.Round)
            }
        },
    )
}
