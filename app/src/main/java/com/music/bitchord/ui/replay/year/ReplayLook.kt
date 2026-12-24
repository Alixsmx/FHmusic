package com.music.bitchord.ui.replay.year

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * A page's colours: the dark it is printed on, what is written on it, the loud
 * colour, and that colour's deep and distant relatives for everything second.
 */
class Look(val paper: Color, val ink: Color, val pop: Color, val warm: Color, val cool: Color)

/** A flat pane a step up from the page. */
internal fun Modifier.pane(shape: Shape, tint: Color = PANE): Modifier = clip(shape).background(tint)

private val PANE = Color(0xFF1B1B20)
