package com.ryntra.mobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ryntra.mobile.R
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.ryntra.mobile.preferences.GlassQuality
import com.ryntra.mobile.ui.theme.RyntraDesign
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

@Immutable
data class RyntraTab(
    val label: String,
    val icon: ImageVector,
)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun RyntraTopBar(
    title: String,
    avatarUrl: String?,
    avatarDescription: String,
    isRefreshing: Boolean,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: ImageVector? = null,
    navigationDescription: String? = null,
    onNavigationClick: () -> Unit = {},
    showAvatar: Boolean = true,
    onSearchClick: (() -> Unit)? = null,
    searchDescription: String = "",
    onNotificationsClick: (() -> Unit)? = null,
    unreadNotificationCount: Int = 0,
    notificationsDescription: String = "",
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    if (RyntraDesign.isPlatformNative) {
        PlatformTopBar(
            title = title,
            avatarUrl = avatarUrl,
            avatarDescription = avatarDescription,
            isRefreshing = isRefreshing,
            onAvatarClick = onAvatarClick,
            navigationIcon = navigationIcon,
            navigationDescription = navigationDescription,
            onNavigationClick = onNavigationClick,
            showAvatar = showAvatar,
            onSearchClick = onSearchClick,
            searchDescription = searchDescription,
            onNotificationsClick = onNotificationsClick,
            unreadNotificationCount = unreadNotificationCount,
            notificationsDescription = notificationsDescription,
            scrollBehavior = scrollBehavior,
            modifier = modifier,
        )
        return
    }
    RyntraNavigationBar(
        title = title,
        avatarUrl = avatarUrl,
        avatarDescription = avatarDescription,
        isRefreshing = isRefreshing,
        onAvatarClick = onAvatarClick,
        navigationIcon = navigationIcon,
        navigationDescription = navigationDescription,
        onNavigationClick = onNavigationClick,
        showAvatar = showAvatar,
        onSearchClick = onSearchClick,
        searchDescription = searchDescription,
        onNotificationsClick = onNotificationsClick,
        unreadNotificationCount = unreadNotificationCount,
        notificationsDescription = notificationsDescription,
        scrollBehavior = scrollBehavior,
        modifier = modifier,
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
private fun PlatformTopBar(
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
    // A plain Text, not a Crossfade: a flexible app bar measures and scales its own
    // title, and a nested transition with its own layout fights that.
    val titleContent: @Composable () -> Unit = {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val navigationContent: @Composable () -> Unit = {
        navigationIcon?.let { icon ->
            IconButton(onClick = onNavigationClick) {
                Icon(icon, contentDescription = navigationDescription)
            }
        }
    }
    val actionsContent: @Composable RowScope.() -> Unit = {
        if (onSearchClick != null) {
            IconButton(onClick = onSearchClick) {
                Icon(imageVector = Lucide.Compass, contentDescription = searchDescription)
            }
        }
        if (onNotificationsClick != null) {
            NotificationBell(
                unreadCount = unreadNotificationCount,
                onClick = onNotificationsClick,
                contentDescription = notificationsDescription,
            )
        }
        if (showAvatar) {
            IconButton(onClick = onAvatarClick) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = avatarDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                )
            }
        }
    }

    // A background refresh is a thin bar along the bottom edge of the app bar, Material's
    // place for "this screen's content is updating". It overlays the bar instead of taking
    // a slot among the actions, so the icons never shift while a refresh runs.
    Box(modifier) {
        // A tab root gets the collapsing headline; a pushed screen keeps the compact
        // bar so its back button and title stay on one line.
        if (navigationIcon == null) {
            MediumFlexibleTopAppBar(
                title = titleContent,
                navigationIcon = navigationContent,
                actions = actionsContent,
                scrollBehavior = scrollBehavior,
            )
        } else {
            TopAppBar(
                title = titleContent,
                navigationIcon = navigationContent,
                actions = actionsContent,
                scrollBehavior = scrollBehavior,
            )
        }
        if (isRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun NotificationBell(
    unreadCount: Int,
    onClick: () -> Unit,
    contentDescription: String,
) {
    val resolvedDescription = if (unreadCount > 0) {
        "$contentDescription, ${stringResource(R.string.notifications_unread_count, unreadCount)}"
    } else {
        contentDescription
    }
    // The badge sits beside the button, not inside it: IconButton clips its content
    // to the round state layer, which cut the top-right corner off a "9+" pill.
    Box(contentAlignment = Alignment.Center) {
        IconButton(onClick = onClick) {
            Icon(Lucide.Bell, contentDescription = resolvedDescription)
        }
        if (unreadCount > 0) {
            Badge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = 4.dp)
                    .widthIn(min = 20.dp)
                    .clearAndSetSemantics {},
            ) {
                // One line, never wrapped: a wrapped label drops the plus out of the pill.
                Text(
                    text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun RyntraTabBar(
    tabs: List<RyntraTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    glassQuality: GlassQuality = GlassQuality.Balanced,
    modifier: Modifier = Modifier,
) {
    if (RyntraDesign.isPlatformNative) {
        // NavigationBar, not the expressive ShortNavigationBar: this is the app's only
        // way between tabs, so it stays on the component that ships in stable Material.
        // The defaults are the point of the change — they carry the spec's own roles, a
        // secondaryContainer indicator with onSecondaryContainer content. Overriding
        // them to primary/primaryContainer drew the selected icon in the container's
        // own hue under dynamic colour.
        NavigationBar(modifier = modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, tab ->
                NavigationBarItem(
                    selected = selectedIndex == index,
                    onClick = { onSelect(index) },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    label = { Text(tab.label, maxLines = 1) },
                )
            }
        }
        return
    }
    GlassSurface(
        hazeState = hazeState,
        quality = glassQuality,
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 5.dp, vertical = 5.dp),
        ) {
            // iOS 26 moves one glass lens between tabs instead of lighting each in place,
            // so the selection travels with the finger's intent.
            val itemWidth = maxWidth / tabs.size.coerceAtLeast(1)
            val lensOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = RyntraDesign.spatialSpec(),
                label = "Tab lens",
            )
            Box(
                modifier = Modifier
                    .offset(x = lensOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(CircleShape)
                    .background(if (RyntraDesign.colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { index, tab ->
                    RyntraTabItem(
                        tab = tab,
                        isSelected = selectedIndex == index,
                        onClick = { onSelect(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.RyntraTabItem(
    tab: RyntraTab,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = RyntraDesign.colors
    val motion = RyntraDesign.motion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedScale by animateFloatAsState(
        targetValue = if (isPressed && !motion.isReduced) 0.92f else 1f,
        animationSpec = RyntraDesign.spatialSpec(),
        label = "Tab press",
    )
    // The chosen tab takes the accent; the others keep the label colour rather than
    // fading to grey, as on iOS 26. The lens behind it is drawn by the bar.
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.labelPrimary,
        animationSpec = RyntraDesign.effectsSpec(),
        label = "Tab content",
    )
    val itemShape = CircleShape
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .weight(1f)
            .height(54.dp)
            .padding(horizontal = 2.dp)
            .graphicsLayer {
                scaleX = pressedScale
                scaleY = pressedScale
            }
            .clip(itemShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { selected = isSelected },
    ) {
        RyntraIcon(
            icon = tab.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        BasicText(
            text = tab.label,
            style = RyntraDesign.tabLabel.copy(
                color = contentColor,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
@OptIn(ExperimentalHazeApi::class)
private fun GlassSurface(
    hazeState: HazeState,
    quality: GlassQuality,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val colors = RyntraDesign.colors
    val shape = CircleShape
    val blurRadius = when (quality) {
        GlassQuality.Performance -> 12.dp
        GlassQuality.Balanced -> 15.dp
        GlassQuality.Quality -> 18.dp
    }
    val inputScale = when (quality) {
        GlassQuality.Performance -> 0.30f
        GlassQuality.Balanced -> 0.40f
        GlassQuality.Quality -> 0.55f
    }
    val glassTint = if (colors.isDark) Color(0x940B0B0D) else Color(0xB8F9F9F9)
    val hazeStyle = remember(colors.background, colors.chrome, glassTint, blurRadius) {
        HazeStyle(
            backgroundColor = colors.background,
            tint = HazeTint(glassTint),
            blurRadius = blurRadius,
            noiseFactor = 0f,
            fallbackTint = HazeTint(colors.chrome),
        )
    }
    Box(
        modifier = modifier
            .shadow(
                elevation = 22.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.48f else 0.12f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.62f else 0.18f),
            )
            .clip(shape)
            .hazeEffect(state = hazeState, style = hazeStyle) {
                this.inputScale = HazeInputScale.Fixed(inputScale)
            }
            .border(0.75.dp, colors.chromeBorder, shape),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(1.dp)
                .border(0.5.dp, colors.chromeHighlight, CircleShape),
        )
        content()
    }
}
