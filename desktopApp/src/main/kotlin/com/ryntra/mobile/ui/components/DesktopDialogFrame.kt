package com.ryntra.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ryntra.mobile.ui.theme.RyntraDesign

/**
 * The desktop shape of a phone's full-screen editor: a large window-like panel centred
 * over a dimmed app, rather than a sheet that swallows the whole window. On a small
 * window it simply grows to fill it.
 *
 * [onScrimClick] is null for editors that hold unsaved input, so a stray click beside
 * the panel cannot throw the work away.
 */
@Composable
fun DesktopDialogFrame(
    onScrimClick: (() -> Unit)?,
    maxWidth: Dp = DefaultMaxWidth,
    maxHeight: Dp = DefaultMaxHeight,
    content: @Composable () -> Unit,
) {
    val colors = RyntraDesign.colors
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = scrimInteraction, indication = null, enabled = onScrimClick != null) {
                onScrimClick?.invoke()
            },
    ) {
        val width = (this.maxWidth - Margin * 2).coerceAtMost(maxWidth)
        val height = (this.maxHeight - Margin * 2).coerceAtMost(maxHeight)
        Surface(
            shape = RoundedCornerShape(if (colors.isPlatformNative) 28.dp else 22.dp),
            color = colors.background,
            shadowElevation = 24.dp,
            modifier = Modifier
                .width(width)
                .height(height)
                // Clicks inside the panel must not reach the scrim behind it.
                .clickable(interactionSource = panelInteraction, indication = null, onClick = {}),
        ) {
            Box(Modifier.fillMaxSize()) { content() }
        }
    }
}

private val DefaultMaxWidth = 820.dp
private val DefaultMaxHeight = 900.dp
private val Margin = 32.dp
