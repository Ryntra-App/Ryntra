package com.ryntra.mobile.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch

/**
 * Pointer feedback for plain clickables on the desktop: a soft wash while the mouse is
 * over the element and a deeper one while it is pressed, drawn with rounded corners.
 *
 * The phone styles give no hover at all (Ryntra) or paint a ripple's state layer as a
 * hard-edged band across whatever the clickable covers (Material), which on a mouse-driven
 * list reads as a glitch. Components that bring their own indication, such as Material's
 * buttons, keep it; anything clipped before its clickable keeps that clip's shape.
 */
internal class DesktopStateIndication(
    private val hover: Color,
    private val press: Color,
    private val cornerRadius: Dp,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        StateWashNode(interactionSource, hover, press, cornerRadius)

    override fun hashCode(): Int = (hover.hashCode() * 31 + press.hashCode()) * 31 + cornerRadius.hashCode()

    override fun equals(other: Any?): Boolean =
        other is DesktopStateIndication &&
            other.hover == hover &&
            other.press == press &&
            other.cornerRadius == cornerRadius
}

private class StateWashNode(
    private val interactionSource: InteractionSource,
    private val hover: Color,
    private val press: Color,
    private val cornerRadius: Dp,
) : Modifier.Node(), DrawModifierNode {
    private val hoverProgress = Animatable(0f)
    private val pressProgress = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var hovers = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is HoverInteraction.Enter -> hovers++
                    is HoverInteraction.Exit -> hovers = (hovers - 1).coerceAtLeast(0)
                    is PressInteraction.Press -> launch { pressProgress.animateTo(1f, tween(PRESS_MILLIS)) }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel,
                    -> launch { pressProgress.animateTo(0f, tween(RELEASE_MILLIS)) }
                }
                if (interaction is HoverInteraction) {
                    launch { hoverProgress.animateTo(if (hovers > 0) 1f else 0f, tween(HOVER_MILLIS)) }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val hoverAlpha = hoverProgress.value
        val pressAlpha = pressProgress.value
        if (hoverAlpha == 0f && pressAlpha == 0f) return
        val radius = CornerRadius(cornerRadius.toPx())
        if (hoverAlpha > 0f) {
            drawRoundRect(hover.copy(alpha = hover.alpha * hoverAlpha), cornerRadius = radius)
        }
        if (pressAlpha > 0f) {
            drawRoundRect(press.copy(alpha = press.alpha * pressAlpha), cornerRadius = radius)
        }
    }

    private companion object {
        const val HOVER_MILLIS = 120
        const val PRESS_MILLIS = 60
        const val RELEASE_MILLIS = 200
    }
}
