package com.ryntra.mobile.ui.dashboard.project

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.material3.Icon
import androidx.compose.material3.LeadingIconTab
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.LayoutGrid
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessageSquareText
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.ShieldCheck
import com.composables.icons.lucide.UsersRound
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.RyntraSegmentedControl
import com.ryntra.mobile.ui.theme.RyntraDesign

internal enum class ProjectDetailTab(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Overview(R.string.project_tab_overview, Lucide.LayoutGrid),
    Versions(R.string.project_tab_versions, Lucide.Download),
    Edit(R.string.project_tab_edit, Lucide.Pencil),
    Disclosures(R.string.project_tab_disclosures, Lucide.ShieldCheck),
    Members(R.string.project_tab_members, Lucide.UsersRound),
    Moderation(R.string.project_tab_moderation, Lucide.MessageSquareText),
    ;

    companion object {
        /** What anyone can see on someone else's project: no editing, disclosures or moderation. */
        val publicTabs = setOf(Overview, Versions, Members)
    }
}

@Composable
internal fun ProjectDetailTabs(
    selected: ProjectDetailTab,
    isReadOnly: Boolean,
    onSelect: (ProjectDetailTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val availableTabs = ProjectDetailTab.entries.filter { tab ->
        !isReadOnly || tab in ProjectDetailTab.publicTabs
    }
    // A desktop window usually has room for every tab, so the row only scrolls when
    // the tabs would be squeezed below a readable width; otherwise they share it.
    BoxWithConstraints(modifier) {
        val isScrollable = maxWidth < MinTabWidth * availableTabs.size
        if (RyntraDesign.isPlatformNative) {
            PlatformDetailTabs(
                selected = selected,
                availableTabs = availableTabs,
                isScrollable = isScrollable,
                onSelect = onSelect,
                modifier = Modifier,
            )
            return@BoxWithConstraints
        }
        RyntraSegmentedControl(
            options = availableTabs,
            selected = selected,
            label = { tab -> stringResource(tab.labelRes) },
            onSelect = onSelect,
            icon = { tab -> tab.icon },
            segmentWidth = if (isScrollable) 112.dp else null,
            modifier = Modifier,
        )
    }
}

private val MinTabWidth = 132.dp

// Material navigates between views inside a screen with a tab row, not with a
// segmented button — the row owns the sliding indicator, the ripple and the
// selected-tab semantics that a hand-built strip has to reimplement.
@Composable
private fun PlatformDetailTabs(
    selected: ProjectDetailTab,
    availableTabs: List<ProjectDetailTab>,
    isScrollable: Boolean,
    onSelect: (ProjectDetailTab) -> Unit,
    modifier: Modifier,
) {
    val selectedIndex = availableTabs.indexOf(selected).coerceAtLeast(0)
    if (isScrollable) {
        // The row already sits inside the list's 16dp gutter; the 52dp default would
        // add a second inset and leave the first tab stranded.
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedIndex,
            edgePadding = 0.dp,
            modifier = modifier,
        ) {
            availableTabs.forEach { tab -> DetailTab(tab = tab, isSelected = tab == selected, onSelect = onSelect) }
        }
    } else {
        PrimaryTabRow(selectedTabIndex = selectedIndex, modifier = modifier) {
            availableTabs.forEach { tab -> DetailTab(tab = tab, isSelected = tab == selected, onSelect = onSelect) }
        }
    }
}

@Composable
private fun DetailTab(
    tab: ProjectDetailTab,
    isSelected: Boolean,
    onSelect: (ProjectDetailTab) -> Unit,
) {
    LeadingIconTab(
        selected = isSelected,
        onClick = { onSelect(tab) },
        text = {
            Text(
                text = stringResource(tab.labelRes),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        icon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
    )
}
