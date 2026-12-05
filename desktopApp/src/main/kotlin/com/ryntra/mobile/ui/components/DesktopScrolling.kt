package com.ryntra.mobile.ui.components

import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.v2.ScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ryntra.mobile.platform.middleClickAutoscroll
import com.ryntra.mobile.ui.theme.RyntraDesign

/**
 * Hosts a page's list the way a desktop list behaves: the overlay scrollbar along the
 * right edge and middle-button autoscroll, both driven by the list's own state.
 */
@Composable
fun DesktopScrollPage(
    state: LazyListState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().middleClickAutoscroll(state)) {
        content()
        DesktopVerticalScrollbar(state)
    }
}

@Composable
fun DesktopScrollPage(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().middleClickAutoscroll(state)) {
        content()
        DesktopVerticalScrollbar(state)
    }
}

/**
 * The thin overlay scrollbar a Windows 11 list shows along its right edge, so a long
 * page can be dragged and its length read at a glance without the mouse wheel.
 */
@Composable
fun BoxScope.DesktopVerticalScrollbar(state: LazyListState) {
    DesktopVerticalScrollbar(rememberScrollbarAdapter(state))
}

@Composable
fun BoxScope.DesktopVerticalScrollbar(state: LazyGridState) {
    DesktopVerticalScrollbar(rememberScrollbarAdapter(state))
}

@Composable
private fun BoxScope.DesktopVerticalScrollbar(adapter: ScrollbarAdapter) {
    val thumb = RyntraDesign.colors.labelSecondary
    VerticalScrollbar(
        adapter = adapter,
        style = ScrollbarStyle(
            minimalHeight = 48.dp,
            thickness = 6.dp,
            shape = CircleShape,
            hoverDurationMillis = 200,
            unhoverColor = thumb.copy(alpha = 0.28f),
            hoverColor = thumb.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .padding(vertical = 6.dp, horizontal = 3.dp),
    )
}
