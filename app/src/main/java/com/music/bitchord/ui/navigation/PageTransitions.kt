package com.music.bitchord.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LookPrefs

/**
 * How one page gives way to another.
 *
 * Pages paint no background of their own, so two of them crossfading are two
 * pages of text over each other. The one leaving is gone before the one coming
 * has any weight; the new page then slides in from the side it was opened to,
 * and back out of it again.
 */
class PageTransitions {
    /** How deep in the stack each page was when it came up. */
    private val depths = HashMap<String, Int>()

    fun between(from: AppDestination, to: AppDestination, depth: Int): ContentTransform {
        val forward = depth > (depths[from.key] ?: 0)
        depths[to.key] = depth
        val style = if (AppSettings.reduceAnimation.value) "fast" else LookPrefs.pages.value
        return when (style) {
            "none" -> EnterTransition.None togetherWith ExitTransition.None
            "fast" -> fadeIn(tween(130, delayMillis = 40)) togetherWith fadeOut(tween(50))
            else -> if (from.isReplay() || to.isReplay()) rising(forward) else sideways(forward)
        }
    }

    private fun AppDestination.isReplay() = (this as? AppDestination.Route)?.entry?.route == AppRoute.Replay

    private fun sideways(forward: Boolean): ContentTransform {
        val way = if (forward) 1 else -1
        return (slideInHorizontally(tween(340, easing = Settle)) { way * it / 7 } + fadeIn(tween(200, delayMillis = 60))) togetherWith
            (slideOutHorizontally(tween(200, easing = Settle)) { -way * it / 14 } + fadeOut(tween(80)))
    }

    /** Replay comes up out of the panel that opens it, and goes back down into it. */
    private fun rising(forward: Boolean): ContentTransform =
        if (forward) {
            (slideInVertically(tween(420, easing = Settle)) { it / 9 } + scaleIn(tween(420, easing = Settle), 0.96f) + fadeIn(tween(220, delayMillis = 60))) togetherWith
                (scaleOut(tween(220), 0.97f) + fadeOut(tween(90)))
        } else {
            (scaleIn(tween(320, easing = Settle), 0.97f) + fadeIn(tween(200, delayMillis = 60))) togetherWith
                (slideOutVertically(tween(240)) { it / 10 } + fadeOut(tween(110)))
        }

    private companion object {
        val Settle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    }
}
