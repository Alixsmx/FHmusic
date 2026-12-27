package com.music.bitchord.ui.tv.dialogs

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.PlaylistInfo
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.stats.ListeningNow
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.components.clock
import com.music.bitchord.ui.tv.components.*

private fun PlaylistPrivacy.next() = PlaylistPrivacy.entries[(ordinal + 1) % PlaylistPrivacy.entries.size]
private val PlaylistPrivacy.means: String
    get() = when (this) {
        PlaylistPrivacy.PRIVATE -> "Widzisz ją tylko Ty."
        PlaylistPrivacy.UNLISTED -> "Zobaczy ją każdy, kto ma link."
        PlaylistPrivacy.PUBLIC -> "Każdy może ją znaleźć i dodać do siebie."
    }

/** Names a new playlist and says who may see it; [song] goes in with it. */
@Composable
fun TvNewPlaylistDialog(viewModel: MainViewModel, song: Song?, onMade: (UserPlaylist) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var privacy by remember { mutableStateOf(PlaylistPrivacy.PRIVATE) }
    var sending by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val create = {
        if (name.isNotBlank() && !sending) {
            sending = true
            viewModel.createPlaylist(name, privacy, song) { made ->
                sending = false
                if (made == null) failed = true else onMade(made)
            }
        }
    }
    TvDialog(
        title = "Nowa playlista",
        message = if (failed) "YouTube nie utworzył playlisty. Spróbuj jeszcze raz." else privacy.means,
        onDismissRequest = onDismiss,
    ) {
        PlaylistName(name, create) { name = it }
        TvDialogButton(text = "Widoczność: ${privacy.label}", onClick = { privacy = privacy.next() })
        Spacer(Modifier.size(6.dp))
        TvDialogButton(text = if (sending) "Tworzę…" else "Utwórz", enabled = name.isNotBlank() && !sending, onClick = create)
        Spacer(Modifier.size(6.dp))
        TvDialogButton(text = "Anuluj", onClick = onDismiss)
    }
}

/** Renames the account's own playlist, changes who may see it, or deletes it. */
@Composable
fun TvEditPlaylistDialog(playlist: UserPlaylist, viewModel: MainViewModel, onDeleted: () -> Unit, onDismiss: () -> Unit) {
    var info by remember { mutableStateOf<PlaylistInfo?>(null) }
    var name by remember { mutableStateOf(playlist.title) }
    var privacy by remember { mutableStateOf<PlaylistPrivacy?>(null) }
    var sure by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(playlist.playlistId) { viewModel.loadPlaylistInfo(playlist) { info = it; privacy = it.privacy } }
    val save = {
        info?.let { was ->
            viewModel.editPlaylist(playlist, was, name, was.description, privacy, null) { done -> if (done) onDismiss() else failed = true }
        }
        Unit
    }
    TvDialog(
        title = "Edytuj playlistę",
        message = if (failed) "YouTube nie zapisał zmian." else privacy?.means ?: "Widoczność zostaje bez zmian, dopóki jej nie wybierzesz.",
        onDismissRequest = onDismiss,
    ) {
        PlaylistName(name, save) { name = it }
        TvDialogButton(text = "Widoczność: ${privacy?.label ?: "bez zmian"}", onClick = { privacy = privacy?.next() ?: PlaylistPrivacy.PRIVATE })
        Spacer(Modifier.size(6.dp))
        TvDialogButton(text = "Zapisz", enabled = info != null && name.isNotBlank(), onClick = save)
        Spacer(Modifier.size(6.dp))
        TvDialogButton(
            text = if (sure) "Na pewno usunąć?" else "Usuń playlistę",
            onClick = {
                if (sure) {
                    viewModel.deletePlaylist(playlist)
                    onDeleted()
                } else {
                    sure = true
                }
            },
        )
    }
}

@Composable
private fun PlaylistName(name: String, onDone: () -> Unit, onChange: (String) -> Unit) {
    TvTextField(
        value = name,
        onValueChange = onChange,
        placeholder = "Nazwa playlisty",
        capitalization = KeyboardCapitalization.Sentences,
        imeAction = ImeAction.Done,
        onImeAction = onDone,
        modifier = Modifier.tvInitialFocus(),
    )
    Spacer(Modifier.size(16.dp))
}

/** What another of the account's devices was playing, to go on with here. */
@Composable
fun TvContinueDialog(entry: ListeningNow.Entry, onPlay: () -> Unit, onDismiss: () -> Unit) = TvDialog(
    title = entry.title,
    message = "${entry.artist}\nOstatnio ${entry.device.where}.",
    onDismissRequest = onDismiss,
) {
    TvDialogButton(text = if (entry.resumeSec > 0) "Graj od ${entry.clock()}" else "Graj", onClick = onPlay, initialFocus = true)
    Spacer(Modifier.size(6.dp))
    TvDialogButton(text = "Nie teraz", onClick = onDismiss)
}
