package com.ryntra.mobile.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.X
import com.ryntra.mobile.ui.theme.RyntraDesign

/** One row of the pane: a destination the user can switch to from anywhere. */
data class PaneDestination(
    val label: String,
    val icon: ImageVector,
    val isSelected: Boolean,
    val onClick: () -> Unit,
    val badgeCount: Int = 0,
)

data class PaneAccount(
    val username: String,
    val caption: String,
    val avatarUrl: String?,
    val avatarDescription: String,
    val isSelected: Boolean,
    val onClick: () -> Unit,
)

/**
 * The pane's way into the Modrinth catalogue. It reads as "Browse Modrinth" with a compass so
 * it is not mistaken for a search of the current screen, and typing goes straight into the
 * catalogue's query.
 */
data class PaneSearch(
    val text: String,
    val placeholder: String,
    val shortcutHint: String,
    val clearDescription: String,
    val focusRequester: FocusRequester,
    val onFocus: () -> Unit,
    val onTextChange: (String) -> Unit,
    val onSubmit: () -> Unit,
)

/**
 * The desktop's navigation: a permanent drawer down the left edge in place of the phone's
 * bottom tab bar. It follows the app's theme, so the platform style reads as Material 3's
 * navigation drawer and the Ryntra style as an Apple sidebar, and it folds into a rail of
 * icons when the window gets too narrow to keep the labels.
 */
@Composable
fun DesktopNavigationPane(
    isExpanded: Boolean,
    account: PaneAccount,
    search: PaneSearch,
    primary: List<PaneDestination>,
    secondary: List<PaneDestination>,
    modifier: Modifier = Modifier,
) {
    val style = paneStyle()
    val width by animateDpAsState(
        targetValue = if (isExpanded) ExpandedPaneWidth else CompactPaneWidth,
        animationSpec = RyntraDesign.spatialSpec(),
        label = "Pane width",
    )
    Column(
        horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(style.itemSpacing),
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .padding(horizontal = if (isExpanded) 12.dp else 8.dp)
            .padding(top = 4.dp, bottom = 12.dp),
    ) {
        AccountHeader(account, isExpanded, style)
        Spacer(Modifier.height(8.dp))
        if (isExpanded) {
            SearchBox(search, style)
        } else {
            PaneItem(
                PaneDestination(search.placeholder, Lucide.Compass, isSelected = false, onClick = search.onFocus),
                isExpanded = false,
                style = style,
            )
        }
        Spacer(Modifier.height(12.dp))
        primary.forEach { PaneItem(it, isExpanded, style) }
        Spacer(Modifier.weight(1f))
        secondary.forEach { PaneItem(it, isExpanded, style) }
    }
}

/** The colour behind the caption and the pane: the window's chrome in either style. */
@Composable
fun desktopChromeColor(): Color = paneStyle().paneColor

@Immutable
private data class PaneStyle(
    val paneColor: Color,
    val itemHeight: Dp,
    val itemSpacing: Dp,
    val itemShape: Shape,
    val selectedContainer: Color,
    val selectedContent: Color,
    val selectedIcon: Color,
    val content: Color,
    val secondaryContent: Color,
    val hoverWash: Color,
    val label: TextStyle,
    val selectedLabel: TextStyle,
    val badgeContainer: Color,
    val badgeContent: Color,
    val searchHeight: Dp,
    val searchShape: Shape,
    val searchContainer: Color,
    val searchBorder: Color,
    val accent: Color,
    // Ryntra has no ripple, so its rows need a hover wash of their own; Material's
    // indication already draws hover, focus and press state layers.
    val drawsOwnHover: Boolean,
)

@Composable
private fun paneStyle(): PaneStyle {
    val colors = RyntraDesign.colors
    if (colors.isPlatformNative) {
        // Material 3's navigation drawer: 56dp pill indicators in secondaryContainer,
        // labelLarge text and a filled search bar.
        val scheme = MaterialTheme.colorScheme
        return PaneStyle(
            paneColor = scheme.surfaceContainer,
            itemHeight = 52.dp,
            itemSpacing = 2.dp,
            itemShape = CircleShape,
            selectedContainer = scheme.secondaryContainer,
            selectedContent = scheme.onSecondaryContainer,
            selectedIcon = scheme.onSecondaryContainer,
            content = scheme.onSurfaceVariant,
            secondaryContent = scheme.onSurfaceVariant,
            hoverWash = Color.Transparent,
            label = MaterialTheme.typography.labelLarge,
            selectedLabel = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            badgeContainer = scheme.primary,
            badgeContent = scheme.onPrimary,
            searchHeight = 48.dp,
            searchShape = CircleShape,
            searchContainer = scheme.surfaceContainerHighest,
            searchBorder = Color.Transparent,
            accent = scheme.primary,
            drawsOwnHover = false,
        )
    }
    // An Apple sidebar: compact rows, a grey selection with the accent on the icon, and
    // a rounded search field on the system fill.
    return PaneStyle(
        paneColor = if (colors.isDark) colors.surface else colors.surfaceRaised.copy(alpha = 0.55f).compositeOver(colors.background),
        itemHeight = 38.dp,
        itemSpacing = 2.dp,
        itemShape = RoundedCornerShape(10.dp),
        selectedContainer = colors.fill,
        selectedContent = colors.labelPrimary,
        selectedIcon = colors.accent,
        content = colors.labelPrimary,
        secondaryContent = colors.labelSecondary,
        hoverWash = colors.pressHighlight,
        label = RyntraDesign.subheadline,
        selectedLabel = RyntraDesign.subheadline.copy(fontWeight = FontWeight.SemiBold),
        badgeContainer = colors.accent,
        badgeContent = colors.onAccent,
        searchHeight = 36.dp,
        searchShape = RoundedCornerShape(10.dp),
        searchContainer = colors.fill,
        searchBorder = Color.Transparent,
        accent = colors.accent,
        drawsOwnHover = true,
    )
}

@Composable
private fun AccountHeader(account: PaneAccount, isExpanded: Boolean, style: PaneStyle) {
    PaneRow(
        isSelected = account.isSelected,
        onClick = account.onClick,
        height = 60.dp,
        style = style,
        isExpanded = isExpanded,
    ) {
        AsyncImage(
            model = account.avatarUrl,
            contentDescription = account.avatarDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .padding(start = if (isExpanded) 10.dp else 0.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(RyntraDesign.colors.fill),
        )
        if (isExpanded) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp).weight(1f)) {
                Text(
                    text = account.username,
                    style = style.selectedLabel,
                    color = if (account.isSelected) style.selectedContent else RyntraDesign.colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = account.caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = style.secondaryContent,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SearchBox(search: PaneSearch, style: PaneStyle) {
    val colors = RyntraDesign.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val border by animateColorAsState(
        targetValue = if (isFocused) style.accent else style.searchBorder,
        animationSpec = RyntraDesign.effectsSpec(),
        label = "Search border",
    )
    BasicTextField(
        value = search.text,
        onValueChange = search.onTextChange,
        singleLine = true,
        interactionSource = interactionSource,
        textStyle = style.label.copy(color = colors.labelPrimary, fontWeight = FontWeight.Normal),
        cursorBrush = SolidColor(style.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { search.onSubmit() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(search.focusRequester)
            .onFocusChanged { if (it.isFocused) search.onFocus() },
        decorationBox = { field ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(style.searchHeight)
                    .clip(style.searchShape)
                    .background(style.searchContainer)
                    .border(if (isFocused) 1.5.dp else 0.dp, border, style.searchShape)
                    .padding(start = 14.dp, end = 6.dp),
            ) {
                Icon(
                    imageVector = Lucide.Compass,
                    contentDescription = null,
                    tint = if (isFocused) style.accent else style.secondaryContent,
                    modifier = Modifier.size(18.dp),
                )
                Box(Modifier.weight(1f).padding(start = 10.dp), contentAlignment = Alignment.CenterStart) {
                    if (search.text.isEmpty()) {
                        Text(
                            text = search.placeholder,
                            style = style.label.copy(fontWeight = FontWeight.Normal),
                            color = style.secondaryContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
                if (search.text.isNotEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = search.clearDescription) { search.onTextChange("") },
                    ) {
                        Icon(Lucide.X, contentDescription = search.clearDescription, tint = style.secondaryContent, modifier = Modifier.size(16.dp))
                    }
                } else if (!isFocused) {
                    ShortcutHint(search.shortcutHint, style)
                }
            }
        },
    )
}

@Composable
private fun ShortcutHint(text: String, style: PaneStyle) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = style.secondaryContent,
        modifier = Modifier
            .padding(end = 6.dp)
            .border(1.dp, style.secondaryContent.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun PaneItem(destination: PaneDestination, isExpanded: Boolean, style: PaneStyle) {
    PaneRow(
        isSelected = destination.isSelected,
        onClick = destination.onClick,
        height = style.itemHeight,
        style = style,
        isExpanded = isExpanded,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(start = if (isExpanded) 16.dp else 0.dp).size(24.dp),
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = if (isExpanded) null else destination.label,
                tint = if (destination.isSelected) style.selectedIcon else style.content,
                modifier = Modifier.size(20.dp),
            )
            if (!isExpanded && destination.badgeCount > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .background(style.badgeContainer, CircleShape),
                )
            }
        }
        AnimatedVisibility(visible = isExpanded, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = destination.label,
                    style = if (destination.isSelected) style.selectedLabel else style.label,
                    color = if (destination.isSelected) style.selectedContent else style.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp).weight(1f),
                )
                if (destination.badgeCount > 0) {
                    CountBadge(destination.badgeCount, style)
                }
            }
        }
    }
}

@Composable
private fun CountBadge(count: Int, style: PaneStyle) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 16.dp)
            .widthIn(min = 20.dp)
            .height(20.dp)
            .background(style.badgeContainer, CircleShape)
            .padding(horizontal = 6.dp),
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
            color = style.badgeContent,
        )
    }
}

/** The shared row: indicator fill when selected, the theme's own hover and press feedback. */
@Composable
private fun PaneRow(
    isSelected: Boolean,
    onClick: () -> Unit,
    height: Dp,
    style: PaneStyle,
    isExpanded: Boolean,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val container by animateColorAsState(
        targetValue = when {
            isSelected -> style.selectedContainer
            style.drawsOwnHover && isHovered -> style.hoverWash
            else -> Color.Transparent
        },
        animationSpec = RyntraDesign.effectsSpec(),
        label = "Pane row container",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isExpanded) Arrangement.Start else Arrangement.Center,
        modifier = Modifier
            .then(if (isExpanded) Modifier.fillMaxWidth() else Modifier.width(CompactItemWidth))
            .height(height)
            .clip(style.itemShape)
            .background(container)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onClick,
            ),
        content = content,
    )
}

val ExpandedPaneWidth = 300.dp
val CompactPaneWidth = 80.dp
private val CompactItemWidth = 56.dp
