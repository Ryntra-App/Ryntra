package com.ryntra.mobile.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

/**
 * UINavigationController's push and pop. The new screen slides in from the trailing edge
 * over the old one, which drifts back by about a third of the width and dims, so the stack
 * reads as cards laid on top of each other. Popping plays it in reverse with the outgoing
 * screen kept on top.
 */
internal fun ryntraNavigationTransition(
    isPop: Boolean,
    slide: FiniteAnimationSpec<IntOffset>,
    dim: FiniteAnimationSpec<Float>,
): ContentTransform = if (isPop) {
    ContentTransform(
        targetContentEnter = slideInHorizontally(slide) { -it * PARALLAX_PERCENT / 100 } +
            fadeIn(dim, initialAlpha = DIMMED_ALPHA),
        initialContentExit = slideOutHorizontally(slide) { it },
        targetContentZIndex = -1f,
    )
} else {
    ContentTransform(
        targetContentEnter = slideInHorizontally(slide) { it },
        initialContentExit = slideOutHorizontally(slide) { -it * PARALLAX_PERCENT / 100 } +
            fadeOut(dim, targetAlpha = DIMMED_ALPHA),
    )
}

/**
 * Switching tabs on iOS swaps content in place. The new tab fades in over the old one,
 * which holds still underneath and is dropped once covered: fading both at once showed
 * two half-transparent screens on top of each other.
 */
internal fun ryntraTabTransition(isReduced: Boolean): ContentTransform = if (isReduced) {
    ContentTransform(EnterTransition.None, ExitTransition.None)
} else {
    ContentTransform(
        targetContentEnter = fadeIn(tween(TAB_FADE_MILLIS)),
        initialContentExit = fadeOut(tween(durationMillis = 0, delayMillis = TAB_FADE_MILLIS)),
    )
}

private const val PARALLAX_PERCENT = 30
private const val DIMMED_ALPHA = 0.55f
private const val TAB_FADE_MILLIS = 200
