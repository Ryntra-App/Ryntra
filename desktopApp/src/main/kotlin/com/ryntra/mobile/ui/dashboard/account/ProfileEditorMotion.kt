package com.ryntra.mobile.ui.dashboard.account

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.ryntra.mobile.ui.theme.RyntraDesign

// Everything that opens or closes with the profile editor (the form, the avatar
// hint, the remove button, the bio) uses these, so the header grows and shrinks as
// one motion. A fade or slide alone keeps the old height until it finishes and then
// snaps, which reads as a bounce of every row below. The curve is a plain tween with
// no overshoot on purpose: the expressive spring overshoots on height changes.
private val ProfileEditorEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val RESIZE_MILLIS = 320
private const val FADE_MILLIS = 200

@Composable
internal fun profileEditorEnter(): EnterTransition {
    val motion = RyntraDesign.motion
    return expandVertically(
        animationSpec = tween(motion.duration(RESIZE_MILLIS), easing = ProfileEditorEasing),
        expandFrom = Alignment.Top,
    ) + fadeIn(tween(motion.duration(FADE_MILLIS), delayMillis = motion.duration(RESIZE_MILLIS - FADE_MILLIS)))
}

@Composable
internal fun profileEditorExit(): ExitTransition {
    val motion = RyntraDesign.motion
    return shrinkVertically(
        animationSpec = tween(motion.duration(RESIZE_MILLIS), easing = ProfileEditorEasing),
        shrinkTowards = Alignment.Top,
    ) + fadeOut(tween(motion.duration(FADE_MILLIS)))
}
