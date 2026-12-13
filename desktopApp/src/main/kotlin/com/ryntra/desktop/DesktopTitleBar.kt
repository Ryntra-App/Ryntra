package com.ryntra.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryntra.mobile.ui.theme.RyntraDesign
import dev.nucleusframework.window.DecoratedWindowScope
import dev.nucleusframework.window.LocalIsDarkTheme
import dev.nucleusframework.window.WindowControls
import dev.nucleusframework.window.windowDragArea
import org.jetbrains.compose.resources.painterResource
import ryntra.desktopapp.generated.resources.Res
import ryntra.desktopapp.generated.resources.ryntra_glyph_small

/**
 * The window caption, Windows 11 style on every system: small app glyph, the name in caption type, and the system
 * buttons, on the same chrome colour as the navigation pane below it. Like every
 * WinUI app, the caption text fades while the window is in the background.
 */
@Composable
fun DecoratedWindowScope.DesktopTitleBar(title: String) {
    val colors = RyntraDesign.colors
    val inactiveAlpha = if (state.isActive) 1f else 0.5f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TitleBarHeight),
    ) {
        Box(Modifier.fillMaxSize().windowDragArea())
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
                .alpha(inactiveAlpha),
        ) {
            Image(
                painter = painterResource(Res.drawable.ryntra_glyph_small),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = title,
                style = CaptionStyle,
                color = colors.labelPrimary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        // Nucleus draws the caption glyphs for a dark title bar unless told otherwise,
        // which left them pale grey on the light theme.
        CompositionLocalProvider(LocalIsDarkTheme provides colors.isDark) {
            WindowControls(Modifier.align(Alignment.CenterEnd))
        }
    }
}

val TitleBarHeight = 40.dp
private val CaptionStyle = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
