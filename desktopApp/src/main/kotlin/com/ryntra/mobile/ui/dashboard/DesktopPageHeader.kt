package com.ryntra.mobile.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.ryntra.mobile.ui.theme.RyntraDesign

/**
 * A desktop page title in place of the phone's collapsing app bar: one line, set flush
 * with the content below it, with a back button on pushed screens. A window has room to
 * keep the title in view, so nothing here collapses on scroll.
 */
@Composable
fun DesktopPageHeader(
    title: String,
    isRefreshing: Boolean,
    onBack: (() -> Unit)?,
    backDescription: String,
    modifier: Modifier = Modifier,
) {
    val colors = RyntraDesign.colors
    val gutter = RyntraDesign.pageGutter
    val titleStyle = when {
        !colors.isPlatformNative && onBack == null -> RyntraDesign.largeTitle.copy(fontSize = 30.sp, lineHeight = 36.sp)
        !colors.isPlatformNative -> RyntraDesign.headline.copy(fontSize = 22.sp, lineHeight = 28.sp)
        onBack == null -> MaterialTheme.typography.headlineMedium
        else -> MaterialTheme.typography.titleLarge
    }
    // Read here: the transition lambda below is not a composable scope.
    val fadeSpec = RyntraDesign.effectsSpec<Float>()
    Box(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(HeaderHeight)
                .padding(
                    start = if (onBack == null) gutter + 4.dp else (gutter - 8.dp).coerceAtLeast(4.dp),
                    end = gutter + 4.dp,
                ),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Lucide.ArrowLeft, contentDescription = backDescription, modifier = Modifier.size(22.dp))
                }
            }
            AnimatedContent(
                targetState = title,
                transitionSpec = { fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec) },
                label = "Page title",
                modifier = Modifier.padding(start = if (onBack == null) 0.dp else 4.dp).weight(1f),
            ) { text ->
                Text(
                    text = text,
                    style = titleStyle.copy(fontWeight = if (colors.isPlatformNative) FontWeight.Normal else FontWeight.Bold),
                    color = colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isRefreshing) {
            LinearProgressIndicator(
                color = colors.accent,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = gutter + 4.dp),
            )
        }
    }
}

private val HeaderHeight = 72.dp
