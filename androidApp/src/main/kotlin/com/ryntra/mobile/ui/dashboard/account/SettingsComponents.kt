package com.ryntra.mobile.ui.dashboard.account

import com.ryntra.mobile.ui.components.RyntraChoiceGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.ryntra.mobile.ui.components.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.composables.icons.lucide.Globe
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Surface
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import com.ryntra.mobile.preferences.AppLanguage
import com.ryntra.mobile.preferences.GlassQuality
import com.ryntra.mobile.preferences.AppearanceMode
import com.ryntra.mobile.preferences.ThemeStyle
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.ui.components.RyntraSegmentedControl
import com.ryntra.mobile.ui.components.RyntraSectionLabel
import com.ryntra.mobile.ui.components.ryntraCard
import com.ryntra.mobile.ui.theme.RyntraDesign

@Composable
internal fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // iOS sets a section header in line with the text inside its cells.
        val headerInset = if (RyntraDesign.isPlatformNative) 4.dp else 16.dp
        RyntraSectionLabel(title, modifier = Modifier.padding(start = headerInset, bottom = 7.dp))
        if (RyntraDesign.isPlatformNative) {
            // Material's segmented list: every row is its own tile with a thin seam of
            // background between them. The group clips to a large shape and each tile
            // to a small one, so the ends of the group round off generously while the
            // seams inside stay tight.
            Column(
                verticalArrangement = Arrangement.spacedBy(SettingsTileSeam),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge),
            ) {
                content()
            }
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ryntraCard(RyntraDesign.contentShape),
        ) {
            content()
        }
    }
}

@Composable
internal fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    isDestructive: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    // A control that belongs to this row — a picker under its heading. It sits in the
    // row's own tile so the two read as one setting rather than two.
    below: (@Composable () -> Unit)? = null,
) {
    if (RyntraDesign.isPlatformNative) {
        PlatformSettingsRow(
            icon = icon,
            title = title,
            subtitle = subtitle,
            onClick = onClick,
            isDestructive = isDestructive,
            trailing = trailing,
            below = below,
        )
        return
    }
    RyntraSettingsRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        isDestructive = isDestructive,
        trailing = trailing,
    )
    below?.invoke()
}

@Composable
private fun RyntraSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    isDestructive: Boolean,
    trailing: (@Composable RowScope.() -> Unit)?,
) {
    // A row of iOS Settings: a white glyph on a filled rounded square, a regular-weight
    // title, a disclosure chevron, and the whole row washed grey while pressed.
    val colors = RyntraDesign.colors
    val badgeColor = if (isDestructive) colors.destructive else colors.accent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(RyntraRowBadgeSize)
                .background(color = badgeColor, shape = RoundedCornerShape(7.dp)),
        ) {
            RyntraIcon(
                icon = icon,
                contentDescription = null,
                tint = if (isDestructive) Color.White else colors.onAccent,
                modifier = Modifier.size(17.dp),
            )
        }
        Column(modifier = Modifier.weight(1f).padding(start = RyntraRowBadgeGap, end = 10.dp)) {
            Text(
                text = title,
                color = if (isDestructive) colors.destructive else colors.labelPrimary,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(
                    text = it,
                    color = colors.labelSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            RyntraIcon(
                icon = Lucide.ChevronRight,
                contentDescription = null,
                tint = colors.labelSecondary.copy(alpha = colors.labelSecondary.alpha * 0.6f),
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

// Where a Ryntra row's text starts, so dividers and pickers inside the row line up with it.
private val RyntraRowBadgeSize = 30.dp
private val RyntraRowBadgeGap = 14.dp
private val RyntraRowTextInset = 16.dp + RyntraRowBadgeSize + RyntraRowBadgeGap

@Composable
private fun PlatformSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    isDestructive: Boolean,
    trailing: (@Composable RowScope.() -> Unit)?,
    below: (@Composable () -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val titleColor = if (isDestructive) colors.error else colors.onSurface
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraSmall)
            .background(colors.surfaceContainer)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)),
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = title,
                    color = titleColor,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingContent = subtitle?.let { supportingText ->
                {
                    Text(
                        text = supportingText,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            leadingContent = { SettingsIconBadge(icon = icon, isDestructive = isDestructive) },
            trailingContent = {
                when {
                    trailing != null -> Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
                    onClick != null -> Icon(
                        imageVector = Lucide.ChevronRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        below?.invoke()
    }
}

// The glyph sits in a tonal circle, as Android's own settings draw it, so a column of
// rows reads as a set of distinct places rather than a list of lines.
@Composable
private fun SettingsIconBadge(icon: ImageVector, isDestructive: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .background(
                color = if (isDestructive) colors.errorContainer else colors.secondaryContainer,
                shape = CircleShape,
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDestructive) colors.onErrorContainer else colors.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

private val SettingsTileSeam = 2.dp

@Composable
internal fun SettingsDivider() {
    // Platform rows are separate tiles; the seam between them is the divider.
    if (RyntraDesign.isPlatformNative) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = RyntraRowTextInset)
            .height(0.5.dp)
            .background(RyntraDesign.colors.separator),
    )
}

@Composable
internal fun GlassQualityPicker(
    selected: GlassQuality,
    onSelect: (GlassQuality) -> Unit,
) {
    SettingsSegmentedPicker(
        options = GlassQuality.entries,
        selected = selected,
        label = { quality ->
            stringResource(
                when (quality) {
                    GlassQuality.Performance -> R.string.settings_glass_fast
                    GlassQuality.Balanced -> R.string.settings_glass_balanced
                    GlassQuality.Quality -> R.string.settings_glass_best
                },
            )
        },
        onSelect = onSelect,
    )
}

@Composable
internal fun ThemeStylePicker(
    selected: ThemeStyle,
    onSelect: (ThemeStyle) -> Unit,
) {
    SettingsSegmentedPicker(
        options = ThemeStyle.entries,
        selected = selected,
        label = { style ->
            stringResource(
                if (style == ThemeStyle.Platform) R.string.settings_theme_platform else R.string.settings_theme_ryntra,
            )
        },
        onSelect = onSelect,
    )
}

@Composable
internal fun AppearanceModePicker(
    selected: AppearanceMode,
    onSelect: (AppearanceMode) -> Unit,
) {
    SettingsSegmentedPicker(
        options = AppearanceMode.entries,
        selected = selected,
        label = { mode ->
            stringResource(
                when (mode) {
                    AppearanceMode.System -> R.string.settings_mode_system
                    AppearanceMode.Light -> R.string.settings_mode_light
                    AppearanceMode.Dark -> R.string.settings_mode_dark
                },
            )
        },
        onSelect = onSelect,
    )
}

@Composable
internal fun AppLanguagePicker(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        PlatformLanguageMenu(selected = selected, onSelect = onSelect)
        return
    }
    var isExpanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isExpanded = true }
                .padding(start = RyntraRowTextInset, end = 16.dp, top = 10.dp, bottom = 12.dp),
        ) {
            Text(
                text = selected.displayName(),
                color = RyntraDesign.colors.labelPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            RyntraIcon(
                icon = Lucide.ChevronDown,
                contentDescription = null,
                tint = RyntraDesign.colors.labelSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            AppLanguage.entries.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language.displayName()) },
                    onClick = {
                        isExpanded = false
                        onSelect(language)
                    },
                    trailingIcon = if (language == selected) {
                        {
                            RyntraIcon(
                                icon = Lucide.Check,
                                contentDescription = null,
                                tint = RyntraDesign.colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/**
 * Material 3 Expressive's menu for a single choice: a tonal field that names the current
 * language, opening a popup of rounded items where the chosen one takes the selected shape
 * and colour. A plain dropdown of text rows was the 2021 menu and sat oddly next to the
 * button groups above it. A menu rather than another button group because the language
 * list grows with every translation.
 */
@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun PlatformLanguageMenu(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = RyntraDesign.spatialSpec(),
        label = "Language menu arrow",
    )
    val languages = AppLanguage.entries
    Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Surface(
            onClick = { isExpanded = true },
            shape = MaterialTheme.shapes.large,
            color = colors.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { role = Role.DropdownList },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            ) {
                Icon(Lucide.Globe, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                Text(
                    text = selected.displayName(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                Icon(
                    Lucide.ChevronDown,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = arrowRotation },
                )
            }
        }
        DropdownMenuPopup(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
        ) {
            languages.forEachIndexed { index, language ->
                SelectableDropdownMenuItem(
                    selected = language == selected,
                    onClick = {
                        isExpanded = false
                        onSelect(language)
                    },
                    text = { Text(language.displayName()) },
                    shapes = MenuDefaults.itemShape(index, languages.size),
                    selectedLeadingIcon = {
                        Icon(Lucide.Check, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize))
                    },
                )
            }
        }
    }
}

@Composable
private fun AppLanguage.displayName(): String =
    if (this == AppLanguage.System) stringResource(R.string.settings_language_system) else label

@Composable
private fun <T> SettingsSegmentedPicker(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        PlatformChoiceGroup(options = options, selected = selected, label = label, onSelect = onSelect)
        return
    }

    RyntraSegmentedControl(
        options = options,
        selected = selected,
        label = label,
        onSelect = onSelect,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    )
}

// Expressive replaces the segmented button with a connected button group: the chosen
// option morphs to a full pill while its neighbours keep their squared inner edges.
@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun <T> PlatformChoiceGroup(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    RyntraChoiceGroup(
        options = options,
        isChecked = { it == selected },
        onToggle = onSelect,
        label = label,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
    )
}
