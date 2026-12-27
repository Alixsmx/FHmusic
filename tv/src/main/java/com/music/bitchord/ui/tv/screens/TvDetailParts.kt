package com.music.bitchord.ui.tv.screens

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import com.music.bitchord.ui.tv.theme.TvType
import com.music.bitchord.ui.tv.components.tvRim
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.tv.components.tvClick
import com.music.bitchord.ui.tv.components.tvInitialFocus
import com.music.bitchord.ui.tv.components.tvLift
import com.music.bitchord.ui.tv.components.tvPlatter
import com.music.bitchord.ui.tv.theme.TvGlass

/**
 * A page's actions: Play, lit even at rest, then Shuffle and — on an artist —
 * Subscribe, each with its name on it. A glyph alone in a circle left it to be
 * guessed from three metres away.
 *
 * [onFocused] fires as focus arrives in the row, so the page can scroll home:
 * the row sits at the top of the page, and the page should be at its top too.
 */
@Composable
internal fun TvActionRow(
    canPlay: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    subscribed: Boolean? = null,
    onToggleSubscription: () -> Unit = {},
    /** Whether a release is in the library; null where it can't be put there. */
    saved: Boolean? = null,
    onToggleSaved: () -> Unit = {},
    onEdit: (() -> Unit)? = null,
    onFocused: () -> Unit = {},
) {
    Row(
        modifier = modifier.onFocusChanged { if (it.hasFocus) onFocused() },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvAction(BitChordIcons.Play, "Odtwórz", onPlay, Modifier.tvInitialFocus(canPlay), enabled = canPlay, lit = true)
        TvAction(BitChordIcons.Shuffle, "Losowo", onShuffle, enabled = canPlay)
        if (subscribed != null) {
            TvAction(if (subscribed) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (subscribed) "Subskrybujesz" else "Subskrybuj", onToggleSubscription)
        }
        if (saved != null) TvAction(if (saved) BitChordIcons.Check else BitChordIcons.Plus, if (saved) "W bibliotece" else "Do biblioteki", onToggleSaved)
        onEdit?.let { TvAction(com.music.bitchord.ui.icons.SfIcons.Pencil, "Edytuj", it) }
    }
}

/** One action: a glyph and its name on a capsule of glass; [lit] is the one meant first. */
@Composable
private fun TvAction(icon: ImageVector, name: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, lit: Boolean = false) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .tvLift(interaction, CircleShape, focusedScale = 1.08f, elevation = 13.dp, outlined = true)
            .tvPlatter(interaction, resting = Color.White.copy(alpha = if (lit) 0.26f else 0.12f))
            .tvRim(CircleShape)
            .tvClick(interaction, enabled = enabled, onClick = onClick)
            .padding(start = 18.dp, end = 23.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (focused) TvGlass.OnPlatter else Color.White
        Icon(imageVector = icon, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
        Text(text = name, style = TvType.Headline, color = ink, maxLines = 1)
    }
}
