package com.ryntra.mobile.ui.dashboard.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.ryntra.mobile.ui.theme.RyntraDesign
import kotlinx.coroutines.delay

/** A strong ease-out: numbers race up and then settle, the way the big reveals feel. */
internal val RecapEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Each story's colours. [base] fills the screen, [shapes] paint its scene, [ink] is the
 * text and [accent] marks what matters (kicker, best month, badges). Light bases get
 * dark ink, the way the bold year-end recaps alternate.
 */
@Immutable
internal data class RecapPalette(val base: Color, val shapes: List<Color>, val accent: Color, val ink: Color)

internal val LocalRecapPalette = staticCompositionLocalOf { RecapPalettes.intro }

/** The current story's text colour. */
@Composable
@ReadOnlyComposable
internal fun recapInk(): Color = LocalRecapPalette.current.ink

internal object RecapPalettes {
    private val modrinth = Color(0xFF1BD96A)
    private val lime = Color(0xFFC6F432)
    private val night = Color(0xFF0A0A0C)

    val intro = RecapPalette(night, listOf(modrinth, lime, Color(0xFF0E8F4F)), modrinth, Color.White)
    val downloads = RecapPalette(lime, listOf(Color(0xFF0B3D20), modrinth, Color(0xFF0E8F4F)), Color(0xFF0B3D20), Color(0xFF07140C))
    val rhythm = RecapPalette(Color(0xFF4B21E0), listOf(Color(0xFFFF4FD8), Color(0xFF8F6BFF), Color(0xFF1E0A6E)), Color(0xFFFFB3EF), Color.White)
    val topProject = RecapPalette(Color(0xFFFF5A1F), listOf(Color(0xFFFFC233), Color(0xFFFF8A3D), Color(0xFF7A1A00)), Color(0xFF2B0A00), Color(0xFF1A0600))
    val ranking = RecapPalette(Color(0xFF0A1B3D), listOf(Color(0xFF00B8FF), Color(0xFF00E5C3), Color(0xFF3D5AFE)), Color(0xFF00E5C3), Color.White)
    val reach = RecapPalette(Color(0xFFFF3CAC), listOf(Color(0xFF7A0F4F), Color(0xFFFFC2E6), Color(0xFF2B86C5)), Color(0xFF3D0026), Color(0xFF22000F))
    val releases = RecapPalette(Color(0xFF0E0F0C), listOf(lime, modrinth, Color(0xFF0B5A2E)), lime, Color.White)
    val newProjects = RecapPalette(
        Color(0xFFFFD452),
        listOf(Color(0xFFFF5E62), Color(0xFF7C4DFF), modrinth, Color(0xFF00B8FF)),
        Color(0xFFB3261E),
        Color(0xFF1A1200),
    )
    val contributions = RecapPalette(
        Color(0xFF1C0B3A),
        listOf(Color(0xFFB388FF), Color(0xFF7C4DFF), Color(0xFF3A1D8C)),
        Color(0xFFB388FF),
        Color.White,
    )
    val earnings = RecapPalette(Color(0xFF053B2A), listOf(Color(0xFFFFC233), Color(0xFF2AF598), Color(0xFF0B5A40)), Color(0xFF2AF598), Color.White)
    val summary = RecapPalette(night, listOf(modrinth, Color(0xFF7C4DFF), Color(0xFFFF5A1F)), modrinth, Color.White)
}

/**
 * Fades and lifts an element into place [order] beats after the story appears, so a
 * story builds up line by line instead of arriving all at once.
 */
internal fun Modifier.recapReveal(order: Int): Modifier = composed {
    val isReduced = RyntraDesign.motion.isReduced
    val progress = remember { Animatable(if (isReduced) 1f else 0f) }
    val lift = with(LocalDensity.current) { 36.dp.toPx() }
    LaunchedEffect(Unit) {
        if (isReduced) return@LaunchedEffect
        delay(REVEAL_START_MILLIS + order * REVEAL_STEP_MILLIS)
        progress.animateTo(1f, tween(REVEAL_MILLIS, easing = RecapEaseOut))
    }
    graphicsLayer {
        val value = progress.value
        alpha = value
        translationY = (1f - value) * lift
        val scale = 0.94f + 0.06f * value
        scaleX = scale
        scaleY = scale
    }
}

/** Counts up from zero to [target] after [delayMillis], then shows the exact figure. */
@Composable
internal fun CountUpText(
    target: Double,
    format: (Double) -> String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    delayMillis: Int = REVEAL_START_MILLIS,
) {
    val isReduced = RyntraDesign.motion.isReduced
    val value = remember(target) { Animatable(if (isReduced) target.toFloat() else 0f) }
    LaunchedEffect(target) {
        if (isReduced) return@LaunchedEffect
        delay(delayMillis.toLong())
        value.animateTo(target.toFloat(), tween(COUNT_UP_MILLIS, easing = RecapEaseOut))
    }
    // Float steps stop being whole numbers past 16 million; the last frame shows the real value.
    val shown = if (value.value >= target.toFloat()) target else value.value.toDouble()
    Text(text = format(shown), style = style, color = color, modifier = modifier)
}

/** 0 to 1 over a bar's growth, started [order] beats in and springing slightly past its end. */
@Composable
internal fun rememberBarGrowth(order: Int, startMillis: Int = BARS_START_MILLIS): Float {
    val isReduced = RyntraDesign.motion.isReduced
    val growth = remember { Animatable(if (isReduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (isReduced) return@LaunchedEffect
        delay((startMillis + order * BAR_STEP_MILLIS).toLong())
        growth.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 140f))
    }
    return growth.value
}

private const val REVEAL_START_MILLIS = 180
private const val REVEAL_STEP_MILLIS = 140L
private const val REVEAL_MILLIS = 900
private const val COUNT_UP_MILLIS = 1_800
private const val BARS_START_MILLIS = 500
private const val BAR_STEP_MILLIS = 55
