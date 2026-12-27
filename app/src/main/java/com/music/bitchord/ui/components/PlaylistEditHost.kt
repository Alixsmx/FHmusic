package com.music.bitchord.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.PlaylistCovers
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.PlaylistInfo
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.ui.MainViewModel

/** Which playlist is being changed, and which is being added to. */
class PlaylistEditing {
    var editing by mutableStateOf<UserPlaylist?>(null)
    var adding by mutableStateOf<UserPlaylist?>(null)
}

@Composable
fun PlaylistEditHost(state: PlaylistEditing, viewModel: MainViewModel, notice: (String) -> Unit) {
    state.editing?.let { playlist ->
        var info by remember(playlist.playlistId) { mutableStateOf<PlaylistInfo?>(null) }
        LaunchedEffect(playlist.playlistId) { viewModel.loadPlaylistInfo(playlist) { info = it } }
        EditPlaylistSheet(
            playlist = playlist,
            coverUrl = PlaylistCovers.of(playlist.browseId) ?: playlist.thumbnailUrl,
            info = info,
            onSave = { draft ->
                state.editing = null
                info?.let { was ->
                    viewModel.editPlaylist(playlist, was, draft.title, draft.description, draft.privacy, draft.cover) { done ->
                        notice(if (done) "Zapisano playlistę" else "YouTube nie zapisał zmian")
                    }
                }
            },
            onDismiss = { state.editing = null },
        )
    }
    state.adding?.let { playlist ->
        AddSongsSheet(
            playlist = playlist,
            onAdd = { song, onResult ->
                viewModel.addToPlaylists(listOf(playlist), song) { added, alreadyThere, _ -> onResult(added + alreadyThere > 0) }
            },
            onDismiss = { state.adding = null },
        )
    }
}

/** Makes what the form was filled in with, and opens it to be filled with songs. */
fun MainViewModel.createFrom(draft: PlaylistDraft, song: com.music.bitchord.data.model.Song?, notice: (String) -> Unit) =
    createPlaylist(draft.title, draft.privacy ?: com.music.bitchord.data.model.PlaylistPrivacy.PRIVATE, song, draft.description, draft.cover) { made ->
        if (made == null) notice("YouTube nie utworzył playlisty")
        else if (song == null) openDetail(made.browseId, made.title, "", made.thumbnailUrl, BrowseType.PLAYLIST)
    }

/** The page with the picture picked for it, and with a way to save it even where YouTube left the button out. */
@Composable
fun MainViewModel.completed(page: DetailPage, signedIn: Boolean): DetailPage {
    val owned by playlistOwned.collectAsStateWithLifecycle()
    val mine by playlists.collectAsStateWithLifecycle()
    val covered = PlaylistCovers.on(page)
    return remember(covered, owned, mine, signedIn) { if (signedIn) covered.copy(library = savedState(covered)) else covered }
}

/** The page's playlist where the account made it. */
@Composable
fun MainViewModel.ownPlaylist(page: DetailPage?, signedIn: Boolean): UserPlaylist? {
    val owned by playlistOwned.collectAsStateWithLifecycle()
    return page?.takeIf { signedIn && owned[it.browseId] == true && it.browseId.startsWith("VL") }
        ?.let { UserPlaylist(it.browseId.removePrefix("VL"), it.title, it.subtitle, it.thumbnailUrl) }
}
