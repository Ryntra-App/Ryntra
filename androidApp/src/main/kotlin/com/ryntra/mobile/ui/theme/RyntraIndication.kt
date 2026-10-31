package com.ryntra.mobile.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The Ryntra style's answer to a ripple. iOS has no ripple: a pressed row or control is
 * washed with a highlight under the finger that eases back on release. Provided as the
 * ambient indication, so every clickable, Material's own buttons and list rows included,
 * behaves that way.
 */
internal class RyntraPressIndication(private val highlight: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressHighlightNode(interactionSource, highlight)

    override fun hashCode(): Int = highlight.hashCode()

    override fun equals(other: Any?): Boolean = other is RyntraPressIndication && other.highlight == highlight
}

private class PressHighlightNode(
    private val interactionSource: InteractionSource,
    private val highlight: Color,
) : Modifier.Node(), DrawModifierNode {
    private val pressProgress = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressProgress.animateTo(1f, tween(PRESS_MILLIS))
                    is PressInteraction.Release,
                    is PressInteraction.Cancel,
                    -> pressProgress.animateTo(0f, tween(RELEASE_MILLIS))
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val progress = pressProgress.value
        if (progress > 0f) {
            drawRect(highlight.copy(alpha = highlight.alpha * progress))
        }
    }

    private companion object {
        const val PRESS_MILLIS = 60
        const val RELEASE_MILLIS = 220
    }
}
