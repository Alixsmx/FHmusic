package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.session.MediaController
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.stats.ListeningNow
import com.music.bitchord.data.stats.ListeningNowSync
import com.music.bitchord.playback.playSongs
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import kotlinx.coroutines.delay

fun ListeningNow.Entry.clock(): String = "%d:%02d".format(resumeSec / 60, resumeSec % 60)

suspend fun MediaController.continueWith(offer: ListeningNowSync.Offer) {
    val entry = offer.entry
    ListeningNowSync.answered()
    playSongs(listOf(offer.song), 0)
    if (entry.resumeSec > 0) seekTo(entry.resumeSec * 1000)
}

/** Asks the account what another device was playing, as the app comes up and then every [everyMs], while it is quiet here. */
@Composable
fun rememberContinue(playing: Boolean, everyMs: Long? = 60_000): ListeningNowSync.Offer? {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(playing) {
        if (playing) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // The account is still being put in place as the app starts.
            delay(1_500)
            ListeningNowSync.look()
            while (everyMs != null) {
                delay(everyMs)
                ListeningNowSync.look()
            }
        }
    }
    val offer by ListeningNowSync.offer.collectAsStateWithLifecycle()
    return offer?.takeIf { !playing }
}

/** A strip of glass from the top of the screen: what played on another device, a tap away from going on here. */
@Composable
fun ContinueHere(playing: Boolean, onPlay: (ListeningNowSync.Offer) -> Unit) {
    val offer = rememberContinue(playing)
    var shown by remember { mutableStateOf<ListeningNowSync.Offer?>(null) }
    LaunchedEffect(offer) { if (offer != null) shown = offer }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = offer != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            val going = shown ?: return@AnimatedVisibility
            val entry = going.entry
            val shape = RoundedCornerShape(26.dp)
            Row(
                Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .shadow(18.dp, shape)
                    .clip(shape)
                    .background(Color(0xF21A1A1C))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
                    .clickable { onPlay(going) }
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(going.song.artworkAt(160), null, Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.08f)), contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f)) {
                    Text("Ostatnio ${entry.device.where}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f), maxLines = 1)
                    Text(entry.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (entry.resumeSec > 0) "${entry.artist} · graj od ${entry.clock()}" else entry.artist,
                        style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(BitChordIcons.Play, "Graj dalej", Modifier.size(20.dp), tint = Color.Black)
                }
                IconButton(onClick = ListeningNowSync::answered, Modifier.size(36.dp)) {
                    Icon(SfIcons.Close, "Zamknij", Modifier.size(18.dp), tint = Color.White.copy(alpha = 0.7f))
                }
            }
        }
    }
}
