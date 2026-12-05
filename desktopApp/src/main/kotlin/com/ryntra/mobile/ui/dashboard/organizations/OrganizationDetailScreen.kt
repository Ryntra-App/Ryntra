package com.ryntra.mobile.ui.dashboard.organizations

import com.ryntra.mobile.ui.components.DesktopScrollPage
import androidx.compose.foundation.lazy.rememberLazyListState
import com.ryntra.mobile.ui.components.RyntraContentLoading
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import com.ryntra.mobile.strings.pluralStringResource
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Package
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.UsersRound
import com.ryntra.mobile.MemberSearchState
import com.ryntra.mobile.OrganizationAction
import com.ryntra.mobile.OrganizationManagementState
import com.ryntra.mobile.ProjectActionState
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.RyntraEmptyState
import com.ryntra.mobile.ui.components.ExpressiveStatTile
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.ui.components.StatTone
import com.ryntra.mobile.ui.components.RyntraSecondaryButton
import com.ryntra.mobile.ui.components.TextButton
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.mobile.ui.dashboard.project.members.InviteMemberDialog
import com.ryntra.mobile.ui.dashboard.project.members.MemberEditorDialog
import com.ryntra.mobile.ui.dashboard.project.members.MembersHeader
import com.ryntra.mobile.ui.dashboard.project.members.ProjectMemberCard
import com.ryntra.mobile.ui.dashboard.project.DestructiveConfirmationDialog
import com.ryntra.mobile.ui.dashboard.projects.ProjectBannerCard
import com.ryntra.mobile.ui.dashboard.projects.DeleteProjectDialog
import com.ryntra.mobile.ui.dashboard.projects.ProjectActionsSheet
import com.ryntra.mobile.ui.dashboard.projects.modrinthPageUrl
import com.ryntra.mobile.ui.dashboard.projects.toProjectRowModel
import com.ryntra.mobile.ui.components.ryntraCard
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.OrganizationAccess
import com.ryntra.shared.model.OrganizationStats
import com.ryntra.shared.model.OrganizationPermissionBits
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.ProjectMember
import com.ryntra.shared.model.ProjectMemberUpdate
import com.ryntra.shared.model.ProjectPermissionBits
import com.ryntra.shared.model.canManageOrganizationMembers
import com.ryntra.shared.model.hasOrganizationPermission
import com.ryntra.shared.model.hasProjectPermission

@Composable
fun OrganizationDetailScreen(
    organization: Organization,
    projects: List<Project>,
    members: List<ProjectMember> = organization.members,
    currentUserId: String? = null,
    isLoading: Boolean,
    errorMessage: String?,
    projectAction: ProjectActionState = ProjectActionState(),
    memberSearch: MemberSearchState = MemberSearchState(),
    onProjectClick: (Project) -> Unit,
    onDeleteProject: (String) -> Unit = {},
    onSearchMember: (String) -> Unit = {},
    onInviteMember: (String, String) -> Unit = { _, _ -> },
    onUpdateMember: (String, String, ProjectMemberUpdate) -> Unit = { _, _, _ -> },
    onRemoveMember: (String, String) -> Unit = { _, _ -> },
    onJoinTeam: (String) -> Unit = {},
    onTransferOwnership: (String, String) -> Unit = { _, _ -> },
    onClearProjectActionStatus: () -> Unit = {},
    onRetry: () -> Unit = {},
    management: OrganizationManagementState = OrganizationManagementState(),
    onEditOrganization: (OrganizationFormResult) -> Unit = {},
    onLoadTransferableProjects: () -> Unit = {},
    onAddProjects: (List<String>) -> Unit = {},
    onRemoveProject: (String) -> Unit = {},
    onLeave: () -> Unit = {},
    onDelete: () -> Unit = {},
    onClearManagementStatus: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val displayMembers = members.ifEmpty { organization.acceptedMembers }
    val shape = RoundedCornerShape(12.dp)
    val teamId = organization.teamId
    val currentMember = remember(displayMembers, currentUserId) {
        displayMembers.firstOrNull { it.user.id == currentUserId }
    }
    val canManage = currentMember.canManageOrganizationMembers() || currentMember?.isOwner == true
    val canInvite = canManage &&
        (currentMember?.isOwner == true || currentMember.hasOrganizationPermission(OrganizationPermissionBits.ManageInvites))
    var isInviting by remember(organization.id) { mutableStateOf(false) }
    var editingMember by remember(organization.id) { mutableStateOf<ProjectMember?>(null) }
    var memberPendingRemoval by remember(organization.id) { mutableStateOf<ProjectMember?>(null) }
    var actionProject by remember(organization.id) { mutableStateOf<Project?>(null) }
    var deletingProject by remember(organization.id) { mutableStateOf<Project?>(null) }
    val canDeleteProjects = currentMember.hasProjectPermission(ProjectPermissionBits.DeleteProject)
    val access = remember(displayMembers, currentUserId) { OrganizationAccess.of(displayMembers, currentUserId) }
    val stats = remember(projects, displayMembers) { OrganizationStats.of(projects, displayMembers) }
    var isEditing by remember(organization.id) { mutableStateOf(false) }
    var isAddingProjects by remember(organization.id) { mutableStateOf(false) }
    var projectPendingRemoval by remember(organization.id) { mutableStateOf<Project?>(null) }
    var isLeaving by remember(organization.id) { mutableStateOf(false) }
    var isDeletingOrganization by remember(organization.id) { mutableStateOf(false) }
    fun managementError(action: OrganizationAction) = management.errorMessage.takeIf { management.failed == action }
    val projectAccess = when {
        currentMember?.isOwner == true -> stringResource(R.string.organizations_access_owner)
        currentMember == null -> stringResource(R.string.organizations_access_view)
        else -> buildList {
            if (currentMember.hasProjectPermission(ProjectPermissionBits.EditDetails) ||
                currentMember.hasProjectPermission(ProjectPermissionBits.EditBody)
            ) {
                add(stringResource(R.string.organizations_access_edit))
            }
            if (currentMember.hasProjectPermission(ProjectPermissionBits.UploadVersion)) {
                add(stringResource(R.string.organizations_access_releases))
            }
            if (currentMember.hasProjectPermission(ProjectPermissionBits.DeleteProject)) {
                add(stringResource(R.string.organizations_access_delete))
            }
        }.ifEmpty { listOf(stringResource(R.string.organizations_access_view)) }.joinToString()
    }

    LaunchedEffect(projectAction.successMessage) {
        if (projectAction.successMessage != null) {
            isInviting = false
            editingMember = null
            memberPendingRemoval = null
            deletingProject = null
            onClearProjectActionStatus()
        }
    }

    LaunchedEffect(management.completed) {
        if (management.completed != null) {
            isEditing = false
            isAddingProjects = false
            projectPendingRemoval = null
            isLeaving = false
            isDeletingOrganization = false
            onClearManagementStatus()
        }
    }

    val pageListState = rememberLazyListState()
    DesktopScrollPage(pageListState) {
        LazyColumn(
            state = pageListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = RyntraDesign.pageGutter,
                top = 12.dp,
                end = RyntraDesign.pageGutter,
                bottom = RyntraDesign.bottomContentPadding,
            ),
        ) {
            if (access.isPendingInvite) {
                item(key = "org-invite", contentType = "invite") {
                    OrganizationInviteCard(
                        organization = organization,
                        isAccepting = projectAction.isRunning && projectAction.targetId == teamId,
                        isDeclining = management.running == OrganizationAction.Leave,
                        onAccept = { teamId?.let(onJoinTeam) },
                        onDecline = onLeave,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            }
    
            item(key = "org-header", contentType = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ryntraCard(shape)
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OrganizationIcon(organization.iconUrl, organization.name, Modifier.size(72.dp))
                        Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
                            Text(
                                organization.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "@${organization.slug}",
                                color = RyntraDesign.colors.accent,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                    if (organization.description.isNotBlank()) {
                        Text(
                            organization.description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                    val pendingFigure = isLoading && projects.isEmpty()
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 14.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OrgMetricChip(
                                icon = Lucide.Download,
                                tone = StatTone.Primary,
                                label = stringResource(R.string.organizations_stat_downloads),
                                value = if (pendingFigure) "—" else formatExactCount(stats.downloads),
                                modifier = Modifier.weight(1f),
                            )
                            OrgMetricChip(
                                icon = Lucide.Heart,
                                tone = StatTone.Tertiary,
                                label = stringResource(R.string.organizations_stat_followers),
                                value = if (pendingFigure) "—" else formatExactCount(stats.followers),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OrgMetricChip(
                                icon = Lucide.Package,
                                tone = StatTone.Secondary,
                                label = stringResource(R.string.analytics_projects),
                                value = if (pendingFigure) "—" else stats.projectCount.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            OrgMetricChip(
                                icon = Lucide.UsersRound,
                                tone = StatTone.Secondary,
                                label = stringResource(R.string.organizations_members),
                                value = stats.memberCount.toString(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 14.dp),
                    ) {
                        if (access.canEditDetails) {
                            RyntraSecondaryButton(
                                text = stringResource(R.string.organizations_edit),
                                icon = Lucide.Pencil,
                                onClick = { isEditing = true },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        RyntraSecondaryButton(
                            text = stringResource(R.string.organizations_open_page),
                            icon = Lucide.ExternalLink,
                            onClick = { uriHandler.openUri("https://modrinth.com/organization/${organization.slug}") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
    
            item(key = "org-members-heading", contentType = "heading") {
                MembersHeader(
                    title = stringResource(R.string.organizations_members),
                    canInvite = canInvite && teamId != null,
                    onInvite = { isInviting = true },
                )
                Text(
                    text = stringResource(R.string.organizations_members_manage_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
    
            projectAction.errorMessage?.let { message ->
                item(key = "org-members-action-error", contentType = "error") {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
            }
    
            when {
                isLoading && displayMembers.isEmpty() -> {
                    item(key = "org-members-loading", contentType = "loading") {
                        LoadingRow(stringResource(R.string.organizations_loading_members))
                    }
                }
                displayMembers.isEmpty() -> {
                    item(key = "org-members-empty", contentType = "empty") {
                        RyntraEmptyState(
                            title = stringResource(R.string.organizations_members_empty),
                            message = if (teamId == null) {
                                stringResource(R.string.organizations_members_no_team)
                            } else {
                                stringResource(R.string.organizations_members_empty_hint)
                            },
                        )
                    }
                }
                else -> {
                    items(displayMembers, key = { it.user.id }, contentType = { "member" }) { member ->
                        Box(modifier = Modifier.animateItem()) {
                            ProjectMemberCard(
                                member = member,
                                canManage = canManage && teamId != null,
                                isCurrentUser = member.user.id == currentUserId,
                                isBusy = projectAction.isRunning && projectAction.targetId == member.user.id,
                                onEdit = { editingMember = member },
                                onRemove = { memberPendingRemoval = member },
                                onJoin = { teamId?.let(onJoinTeam) },
                            )
                        }
                    }
                }
            }
    
            item(key = "org-projects-heading", contentType = "heading") {
                OrganizationSectionHeader(
                    title = pluralStringResource(
                        R.plurals.overview_project_count,
                        projects.size.coerceAtLeast(1),
                        projects.size,
                    ),
                    modifier = Modifier.padding(top = 22.dp, bottom = 6.dp),
                    action = if (access.canAddProjects) {
                        {
                            TextButton(onClick = {
                                onClearManagementStatus()
                                onLoadTransferableProjects()
                                isAddingProjects = true
                            }) {
                                Text(stringResource(R.string.organizations_add_projects))
                            }
                        }
                    } else {
                        null
                    },
                )
                Text(
                    text = stringResource(R.string.organizations_project_context, organization.name),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.organizations_project_access, currentMember?.role.orEmpty(), projectAccess),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
            }
    
            when {
                isLoading && projects.isEmpty() -> {
                    item(key = "org-projects-loading", contentType = "loading") {
                        LoadingRow(stringResource(R.string.organizations_loading_projects))
                    }
                }
                errorMessage != null && projects.isEmpty() -> {
                    item(key = "org-projects-error", contentType = "empty") {
                        RyntraEmptyState(
                            title = stringResource(R.string.organizations_projects_failed),
                            message = errorMessage,
                            actionLabel = stringResource(R.string.common_retry),
                            onAction = onRetry,
                        )
                    }
                }
                projects.isEmpty() -> {
                    item(key = "org-projects-empty", contentType = "empty") {
                        RyntraEmptyState(
                            title = stringResource(R.string.organizations_projects_empty),
                            message = stringResource(R.string.organizations_projects_empty_hint),
                            actionLabel = stringResource(R.string.organizations_add_projects).takeIf { access.canAddProjects },
                            onAction = {
                                onClearManagementStatus()
                                onLoadTransferableProjects()
                                isAddingProjects = true
                            },
                        )
                    }
                }
                else -> {
                    items(projects, key = Project::id, contentType = { "project" }) { project ->
                        Box(
                            modifier = Modifier
                                .animateItem()
                                .padding(bottom = 10.dp),
                        ) {
                            ProjectBannerCard(
                                model = project.toProjectRowModel(),
                                isFavorite = false,
                                isSelected = actionProject?.id == project.id,
                                onFavoriteClick = null,
                                onClick = { onProjectClick(project) },
                                onLongClick = { actionProject = project },
                            )
                        }
                    }
                }
            }
    
            item(key = "org-danger-zone", contentType = "danger") {
                OrganizationDangerZone(
                    access = access,
                    onLeave = {
                        onClearManagementStatus()
                        isLeaving = true
                    },
                    onDelete = {
                        onClearManagementStatus()
                        isDeletingOrganization = true
                    },
                    modifier = Modifier.padding(top = 26.dp),
                )
            }
        }
    }

    if (isEditing) {
        OrganizationFormSheet(
            organization = organization,
            isSaving = management.running == OrganizationAction.Edit,
            errorMessage = managementError(OrganizationAction.Edit),
            onSave = onEditOrganization,
            onDismiss = {
                isEditing = false
                onClearManagementStatus()
            },
        )
    }
    if (isAddingProjects) {
        OrganizationProjectPicker(
            projects = management.transferableProjects,
            isLoading = management.isLoadingTransferable,
            isSaving = management.running == OrganizationAction.AddProjects,
            errorMessage = managementError(OrganizationAction.AddProjects),
            onAdd = onAddProjects,
            onDismiss = {
                isAddingProjects = false
                onClearManagementStatus()
            },
        )
    }
    projectPendingRemoval?.let { project ->
        DestructiveConfirmationDialog(
            title = stringResource(R.string.organizations_project_remove_title, project.title),
            message = stringResource(R.string.organizations_project_remove_message),
            confirmLabel = stringResource(R.string.organizations_project_remove_action),
            isRunning = management.running == OrganizationAction.RemoveProject,
            errorMessage = managementError(OrganizationAction.RemoveProject),
            onDismiss = {
                projectPendingRemoval = null
                onClearManagementStatus()
            },
            onConfirm = { onRemoveProject(project.id) },
        )
    }
    if (isLeaving) {
        DestructiveConfirmationDialog(
            title = stringResource(R.string.organizations_leave_title, organization.name),
            message = stringResource(R.string.organizations_leave_message),
            confirmLabel = stringResource(R.string.organizations_leave_action),
            isRunning = management.running == OrganizationAction.Leave,
            errorMessage = managementError(OrganizationAction.Leave),
            onDismiss = {
                isLeaving = false
                onClearManagementStatus()
            },
            onConfirm = onLeave,
        )
    }
    if (isDeletingOrganization) {
        DeleteOrganizationDialog(
            organization = organization,
            isDeleting = management.running == OrganizationAction.Delete,
            errorMessage = managementError(OrganizationAction.Delete),
            onDismiss = {
                isDeletingOrganization = false
                onClearManagementStatus()
            },
            onConfirm = onDelete,
        )
    }

    if (isInviting && teamId != null) {
        InviteMemberDialog(
            search = memberSearch,
            isSaving = projectAction.isRunning,
            errorMessage = projectAction.errorMessage,
            onQueryChange = onSearchMember,
            onInvite = { onInviteMember(teamId, it) },
            onDismiss = {
                isInviting = false
                onClearProjectActionStatus()
            },
        )
    }

    editingMember?.let { member ->
        teamId?.let { resolvedTeamId ->
            MemberEditorDialog(
                member = member,
                isSaving = projectAction.isRunning,
                errorMessage = projectAction.errorMessage,
                showOrganizationPermissions = true,
                onSave = { update -> onUpdateMember(resolvedTeamId, member.user.id, update) },
                onTransferOwnership = { onTransferOwnership(resolvedTeamId, member.user.id) },
                onDismiss = {
                    editingMember = null
                    onClearProjectActionStatus()
                },
            )
        }
    }
    memberPendingRemoval?.let { member ->
        teamId?.let { resolvedTeamId ->
            DestructiveConfirmationDialog(
                title = stringResource(R.string.member_remove_title),
                message = stringResource(R.string.member_remove_message, member.user.username),
                confirmLabel = stringResource(R.string.member_remove_action),
                isRunning = projectAction.isRunning && projectAction.targetId == member.user.id,
                errorMessage = projectAction.errorMessage.takeIf { projectAction.targetId == member.user.id },
                onDismiss = {
                    memberPendingRemoval = null
                    onClearProjectActionStatus()
                },
                onConfirm = { onRemoveMember(resolvedTeamId, member.user.id) },
            )
        }
    }
    actionProject?.let { project ->
        ProjectActionsSheet(
            project = project,
            canDelete = canDeleteProjects,
            onDismiss = { actionProject = null },
            onOpen = {
                actionProject = null
                onProjectClick(project)
            },
            onOpenInBrowser = {
                actionProject = null
                uriHandler.openUri(project.modrinthPageUrl())
            },
            onDeleteRequest = {
                actionProject = null
                deletingProject = project
                onClearProjectActionStatus()
            },
            onRemoveFromOrganization = if (access.canRemoveProjects) {
                {
                    actionProject = null
                    onClearManagementStatus()
                    projectPendingRemoval = project
                }
            } else {
                null
            },
        )
    }
    deletingProject?.let { project ->
        DeleteProjectDialog(
            project = project,
            isDeleting = projectAction.isRunning && projectAction.targetId == project.id,
            errorMessage = projectAction.errorMessage.takeIf { projectAction.targetId == project.id },
            onDismiss = {
                deletingProject = null
                onClearProjectActionStatus()
            },
            onConfirm = { onDeleteProject(project.id) },
        )
    }
}

@Composable
private fun OrgMetricChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tone: StatTone,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    // Material leads with the figure on a tonal container, as the Teams and profile totals do.
    if (RyntraDesign.isPlatformNative) {
        ExpressiveStatTile(icon = icon, label = label, value = value, tone = tone, modifier = modifier)
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(RyntraDesign.colors.surfaceRaised)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        RyntraIcon(icon, null, RyntraDesign.colors.accent, Modifier.size(16.dp))
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(value, fontWeight = FontWeight.Bold)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun LoadingRow(text: String) {
    RyntraContentLoading(label = text)
}
