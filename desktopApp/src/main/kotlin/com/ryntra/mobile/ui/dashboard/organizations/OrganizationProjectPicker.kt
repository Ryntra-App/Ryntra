package com.ryntra.mobile.ui.dashboard.organizations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ryntra.mobile.strings.pluralStringResource
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Circle
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.FolderInput
import com.composables.icons.lucide.Lucide
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.ModalBottomSheet
import com.ryntra.mobile.ui.components.RyntraContentLoading
import com.ryntra.mobile.ui.components.RyntraEmptyState
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.ui.components.RyntraPrimaryButton
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.mobile.ui.dashboard.projects.ProjectArtwork
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Project

/** Picks the user's own projects to hand to an organization, several at once as on the website. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun OrganizationProjectPicker(
    projects: List<Project>,
    isLoading: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        ) {
            Text(
                stringResource(R.string.organizations_add_projects),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.organizations_add_projects_hint),
                color = RyntraDesign.colors.labelSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            when {
                isLoading -> RyntraContentLoading(label = stringResource(R.string.organizations_add_projects_loading))
                projects.isEmpty() -> RyntraEmptyState(
                    title = stringResource(R.string.organizations_add_projects_empty),
                    message = stringResource(R.string.organizations_add_projects_empty_hint),
                )
                else -> LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(projects, key = Project::id) { project ->
                        val isSelected = project.id in selectedIds
                        PickerRow(
                            project = project,
                            isSelected = isSelected,
                            enabled = !isSaving,
                            onToggle = {
                                selectedIds = if (isSelected) selectedIds - project.id else selectedIds + project.id
                            },
                        )
                    }
                }
            }
            errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (projects.isNotEmpty()) {
                RyntraPrimaryButton(
                    text = pluralStringResource(
                        R.plurals.organizations_add_projects_action,
                        selectedIds.size.coerceAtLeast(1),
                        selectedIds.size,
                    ),
                    icon = Lucide.FolderInput,
                    onClick = { onAdd(selectedIds) },
                    enabled = selectedIds.isNotEmpty(),
                    isLoading = isSaving,
                )
            }
        }
    }
}

@Composable
private fun PickerRow(
    project: Project,
    isSelected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val colors = RyntraDesign.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onToggle)
            .padding(vertical = 8.dp),
    ) {
        ProjectArtwork(project, Modifier.size(44.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                project.title,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                formatExactCount(project.downloads),
                color = colors.labelSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        RyntraIcon(
            icon = if (isSelected) Lucide.CircleCheck else Lucide.Circle,
            contentDescription = null,
            tint = if (isSelected) colors.accent else colors.labelSecondary,
            modifier = Modifier.size(24.dp),
        )
    }
}
