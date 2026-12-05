package com.ryntra.mobile.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.unit.dp
import com.ryntra.mobile.ui.theme.RyntraDesign
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape

@Composable
internal fun RyntraIcon(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = rememberVectorPainter(icon),
        contentDescription = contentDescription,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier,
    )
}

@Composable
internal fun RyntraProgressIndicator(color: Color, modifier: Modifier = Modifier) {
    // The hand-drawn arc belongs to the Ryntra style; Material draws its own.
    if (RyntraDesign.isPlatformNative) {
        CircularProgressIndicator(color = color, strokeWidth = 2.dp, modifier = modifier)
        return
    }
    // UIActivityIndicatorView: eight rounded spokes, each a step dimmer than the one
    // ahead of it, and the brightest spoke stepping round rather than spinning smoothly.
    val leadingSpoke = if (RyntraDesign.motion.isReduced) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "Activity indicator")
        val step by transition.animateFloat(
            initialValue = 0f,
            targetValue = SPOKE_COUNT.toFloat(),
            animationSpec = infiniteRepeatable(tween(durationMillis = 800, easing = LinearEasing)),
            label = "Activity step",
        )
        step
    }
    Canvas(
        modifier = modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
    ) {
        val lead = leadingSpoke.toInt()
        val stroke = size.minDimension * 0.09f
        val outer = size.minDimension / 2f - stroke / 2f
        val inner = outer * 0.48f
        repeat(SPOKE_COUNT) { index ->
            val age = (lead - index + SPOKE_COUNT) % SPOKE_COUNT
            val angle = Math.toRadians(index * 360.0 / SPOKE_COUNT - 90.0)
            val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            drawLine(
                color = color.copy(alpha = 1f - age * 0.11f),
                start = center + direction * inner,
                end = center + direction * outer,
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

private const val SPOKE_COUNT = 8

@Composable
internal fun RyntraSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    if (RyntraDesign.isPlatformNative) {
        // Material names this role titleSmall on onSurfaceVariant; the Ryntra style
        // uses the inset-grouped section header, an uppercase footnote in secondary label.
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.semantics { heading() },
        )
        return
    }
    BasicText(
        text = text.uppercase(),
        style = RyntraDesign.sectionLabel.copy(color = RyntraDesign.colors.labelSecondary),
        modifier = modifier.semantics { heading() },
    )
}

/**
 * A card surface in whichever language the active style speaks.
 *
 * The Ryntra style draws an inset-grouped cell: the secondary grouped background on the
 * grouped page, no outline, the way iOS separates sections by tone. Material's expressive
 * style also separates by tone, so in the platform style the same card is a filled
 * container on the theme's large shape. Screens used to draw the
 * Ryntra version unconditionally, which left iOS-like outlined cards inside Material.
 */
@Composable
internal fun Modifier.ryntraCard(ryntraShape: Shape): Modifier =
    if (RyntraDesign.isPlatformNative) {
        clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer)
    } else {
        clip(ryntraShape).background(RyntraDesign.colors.surface)
    }

/**
 * A selectable tile — a range, a metric, a release channel.
 *
 * Material marks the chosen one with a secondary-container fill rather than an edge,
 * the same role its chips and navigation indicator use for "selected".
 */
@Composable
internal fun Modifier.ryntraChoice(
    isSelected: Boolean,
    ryntraShape: Shape,
    ryntraSelectedEdge: Color = RyntraDesign.colors.accent,
): Modifier =
    if (RyntraDesign.isPlatformNative) {
        val colors = MaterialTheme.colorScheme
        // Unselected sits a tone above surfaceContainer so it still reads when the
        // tile is placed on a card rather than on the page.
        clip(MaterialTheme.shapes.medium)
            .background(if (isSelected) colors.secondaryContainer else colors.surfaceContainerHighest)
    } else {
        // Picked reads as a tint of the accent with its edge, the way iOS marks a chosen
        // option card; the rest stay plain cells.
        background(
            if (isSelected) ryntraSelectedEdge.copy(alpha = 0.14f) else RyntraDesign.colors.surface,
            ryntraShape,
        ).then(if (isSelected) Modifier.border(1.dp, ryntraSelectedEdge, ryntraShape) else Modifier)
    }

/**
 * A card that answers selection the way Material's expressive components do: it takes
 * the secondary-container tone, eases in slightly, and its corners open up. A tone
 * shift alone between two near-identical surfaces was too faint to read as "picked".
 */
@Composable
internal fun Modifier.expressiveSelectableCard(isSelected: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    val corner by animateDpAsState(
        targetValue = if (isSelected) 32.dp else 20.dp,
        animationSpec = RyntraDesign.spatialSpec(),
        label = "Card corner",
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 0.97f else 1f,
        animationSpec = RyntraDesign.spatialSpec(),
        label = "Card scale",
    )
    val container by animateColorAsState(
        targetValue = if (isSelected) colors.secondaryContainer else colors.surfaceContainer,
        animationSpec = RyntraDesign.effectsSpec(),
        label = "Card tone",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
        .clip(RoundedCornerShape(corner))
        .background(container)
}
