package com.music.bitchord.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.PlaylistInfo
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import kotlinx.coroutines.delay

/** The name, picture, description and visibility of a playlist that is already there. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPlaylistSheet(
    playlist: UserPlaylist,
    coverUrl: String?,
    /** Null while it is still being asked for. */
    info: PlaylistInfo?,
    onSave: (PlaylistDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    Sheet(onDismiss) {
        if (info == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            NewPlaylistForm(
                onBack = null,
                onClose = onDismiss,
                onCreate = onSave,
                offline = false,
                whole = true,
                initial = PlaylistDraft(info.title.ifBlank { playlist.title }, info.description, info.privacy),
                coverUrl = coverUrl,
            )
        }
    }
}

/** Finding songs for one playlist, each put in with a tap: the sheet stays up for the next. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSongsSheet(
    playlist: UserPlaylist,
    onAdd: (Song, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Song>?>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    // Being added, then in: null is neither.
    val added = remember { mutableStateMapOf<String, Boolean>() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(query) {
        failed = false
        if (query.isBlank()) {
            found = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        found = null
        YtMusicRepository.search(query.trim(), SearchFilter.SONGS).fold(
            onSuccess = { rows ->
                found = rows.mapNotNull {
                    when (it) {
                        is SearchResult.Track -> it.song
                        is SearchResult.TopTrack -> it.song
                        else -> null
                    }
                }.distinctBy { it.videoId }
            },
            onFailure = {
                failed = true
                found = emptyList()
            },
        )
    }
    Sheet(onDismiss) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 22.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(SfIcons.Close, "Zamknij", tint = MaterialTheme.colorScheme.onBackground) }
                Column(Modifier.weight(1f)) {
                    Text("Dodaj utwory", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text(playlist.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 13.dp)
                    .focusRequester(focus),
                decorationBox = { field ->
                    if (query.isEmpty()) Text("Tytuł albo wykonawca", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    field()
                },
            )
            val rows = found
            when {
                rows == null -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                rows.isEmpty() -> Text(
                    text = when {
                        failed -> "Nie udało się wyszukać. Sprawdź internet."
                        query.isBlank() -> "Wpisz, czego szukasz, i dotknij plusa przy utworze."
                        else -> "Nic nie znaleziono."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                )
                else -> LazyColumn(Modifier.weight(1f), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    items(rows, key = { it.videoId }) { song ->
                        Row(
                            Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(song.artworkAt(160), null, Modifier.size(50.dp).clip(RoundedCornerShape(7.dp)))
                            Column(Modifier.weight(1f)) {
                                Text(song.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            val state = added[song.videoId]
                            IconButton(
                                enabled = state == null,
                                onClick = {
                                    added[song.videoId] = false
                                    onAdd(song) { ok -> if (ok) added[song.videoId] = true else added.remove(song.videoId) }
                                },
                            ) {
                                when (state) {
                                    false -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    true -> Icon(BitChordIcons.Check, "Dodano", tint = MaterialTheme.colorScheme.primary)
                                    null -> Icon(BitChordIcons.Plus, "Dodaj", tint = MaterialTheme.colorScheme.onBackground)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(onDismiss: () -> Unit, content: @Composable () -> Unit) = ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = RectangleShape,
    containerColor = MaterialTheme.colorScheme.background,
    dragHandle = null,
    contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
) { Box(Modifier.fillMaxSize().statusBarsPadding()) { content() } }
