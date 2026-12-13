package com.ryntra.mobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.theme.RyntraDesign

/**
 * The Ryntra style's UINavigationBar.
 *
 * A tab root shows a large title under the button row that scrolls away into the small
 * centred title, as iOS does. A pushed screen shows only the small title and a back
 * button. Bar buttons sit in iOS 26 glass capsules. The bar is flush with the page until
 * content scrolls under it, then takes the bar material and a hairline edge.
 *
 * The collapse is driven by the same [TopAppBarScrollBehavior] Material's bars use; this
 * bar sets its own collapse range, so the behavior never consumes more than the title.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun RyntraNavigationBar(
    title: String,
    avatarUrl: String?,
    avatarDescription: String,
    isRefreshing: Boolean,
    onAvatarClick: () -> Unit,
    navigationIcon: ImageVector?,
    navigationDescription: String?,
    onNavigationClick: () -> Unit,
    showAvatar: Boolean,
    onSearchClick: (() -> Unit)?,
    searchDescription: String,
    onNotificationsClick: (() -> Unit)?,
    unreadNotificationCount: Int,
    notificationsDescription: String,
    scrollBehavior: TopAppBarScrollBehavior?,
    modifier: Modifier,
) {
    val colors = RyntraDesign.colors
    val isPushed = navigationIcon != null
    val largeTitleHeightPx = with(LocalDensity.current) { LargeTitleHeight.toPx() }
    val state = scrollBehavior?.state
    if (state != null && !isPushed) {
        SideEffect {
            if (state.heightOffsetLimit != -largeTitleHeightPx) state.heightOffsetLimit = -largeTitleHeightPx
        }
    }
    val collapsedFraction = if (isPushed) 1f else state?.collapsedFraction ?: 0f
    val isScrolledUnder = (state?.contentOffset ?: 0f) < -1f
    val edge by animateFloatAsState(
        targetValue = if (isScrolledUnder) 1f else 0f,
        animationSpec = RyntraDesign.effectsSpec(),
        label = "Navigation bar edge",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(lerp(colors.background, colors.chrome, edge))
            .statusBarsPadding(),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(NavigationRowHeight)) {
            if (navigationIcon != null) {
                Box(modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) {
                    BarButton(onClick = onNavigationClick) {
                        RyntraIcon(
                            // iOS's back glyph whatever icon the caller passed for Material.
                            icon = Lucide.ChevronLeft,
                            contentDescription = navigationDescription,
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            BasicText(
                text = title,
                style = RyntraDesign.headline.copy(color = colors.labelPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = InlineTitleInset)
                    .graphicsLayer { alpha = ((collapsedFraction - 0.6f) / 0.4f).coerceIn(0f, 1f) }
                    .then(if (isPushed) Modifier.semantics { heading() } else Modifier),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
            ) {
                if (isRefreshing) {
                    RyntraProgressIndicator(
                        color = colors.labelSecondary,
                        modifier = Modifier.padding(end = 10.dp).size(20.dp),
                    )
                }
                BarActions(
                    onSearchClick = onSearchClick,
                    searchDescription = searchDescription,
                    onNotificationsClick = onNotificationsClick,
                    unreadNotificationCount = unreadNotificationCount,
                    notificationsDescription = notificationsDescription,
                )
                if (showAvatar) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = avatarDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(BarButtonSize)
                            .clip(CircleShape)
                            .background(colors.surfaceRaised)
                            .clickable(role = Role.Button, onClick = onAvatarClick),
                    )
                }
            }
        }
        if (!isPushed) {
            val heightOffset = state?.heightOffset ?: 0f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(with(LocalDensity.current) { (largeTitleHeightPx + heightOffset).coerceAtLeast(0f).toDp() })
                    .clipToBounds(),
            ) {
                BasicText(
                    text = title,
                    style = RyntraDesign.largeTitle.copy(color = colors.labelPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
                        .graphicsLayer { alpha = 1f - collapsedFraction }
                        .semantics { heading() },
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.separator.copy(alpha = colors.separator.alpha * edge)),
        )
    }
}

// Search and notifications share one glass capsule, the way iOS 26 groups bar buttons.
@Composable
private fun BarActions(
    onSearchClick: (() -> Unit)?,
    searchDescription: String,
    onNotificationsClick: (() -> Unit)?,
    unreadNotificationCount: Int,
    notificationsDescription: String,
) {
    if (onSearchClick == null && onNotificationsClick == null) return
    val colors = RyntraDesign.colors
    BarCapsule {
        if (onSearchClick != null) {
            BarIcon(onClick = onSearchClick) {
                RyntraIcon(Lucide.Compass, contentDescription = searchDescription, tint = colors.labelPrimary, modifier = Modifier.size(20.dp))
            }
        }
        if (onNotificationsClick != null) {
            BarIcon(onClick = onNotificationsClick) {
                BellGlyph(unreadCount = unreadNotificationCount, contentDescription = notificationsDescription)
            }
        }
    }
}

// iOS badges are a red capsule with white figures, whatever the app's accent.
@Composable
private fun BellGlyph(unreadCount: Int, contentDescription: String) {
    val colors = RyntraDesign.colors
    val resolvedDescription = if (unreadCount > 0) {
        "$contentDescription, ${stringResource(R.string.notifications_unread_count, unreadCount)}"
    } else {
        contentDescription
    }
    Box {
        RyntraIcon(Lucide.Bell, contentDescription = resolvedDescription, tint = colors.labelPrimary, modifier = Modifier.size(20.dp))
        if (unreadCount > 0) {
            BasicText(
                text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                style = RyntraDesign.caption.copy(color = Color.White, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = (-7).dp)
                    .clearAndSetSemantics {}
                    .background(colors.destructive, CircleShape)
                    .widthIn(min = 17.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun BarButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    BarCapsule {
        BarIcon(onClick = onClick, content = content)
    }
}

@Composable
private fun BarCapsule(content: @Composable RowScope.() -> Unit) {
    val colors = RyntraDesign.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .shadow(
                elevation = if (colors.isDark) 0.dp else 6.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.14f),
            )
            .clip(CircleShape)
            .background(if (colors.isDark) colors.surfaceRaised else colors.surface)
            .border(0.5.dp, colors.chromeBorder, CircleShape),
        content = content,
    )
}

@Composable
private fun BarIcon(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(BarButtonSize)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        content()
    }
}

private val NavigationRowHeight = 52.dp
private val LargeTitleHeight = 52.dp
private val BarButtonSize = 40.dp

// Room for a back button on the left and a capsule of two buttons and an avatar on the
// right, so a long inline title ellipsizes instead of running under them.
private val InlineTitleInset = 112.dp
