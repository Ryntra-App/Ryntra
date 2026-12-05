package com.ryntra.mobile

import com.ryntra.shared.app.AppController
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.OrganizationLimits
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.ProjectFileUpload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One write to an organization; the screen uses it to know which dialog is waiting. */
enum class OrganizationAction {
    Create,
    Edit,
    Delete,
    Leave,
    AddProjects,
    RemoveProject,
}

data class OrganizationManagementState(
    val limits: OrganizationLimits? = null,
    val transferableProjects: List<Project> = emptyList(),
    val isLoadingTransferable: Boolean = false,
    val running: OrganizationAction? = null,
    // Which action [errorMessage] belongs to, so only its own dialog shows it.
    val failed: OrganizationAction? = null,
    val errorMessage: String? = null,
    // Set once an action lands; the screen closes its dialog and clears it.
    val completed: OrganizationAction? = null,
)

/**
 * Creating, editing and deleting organizations and moving projects in and out of them.
 * Kept apart from [RyntraViewModel], which hands it the detail callbacks: [onChanged]
 * when the open organization's own fields changed, [onProjectsChanged] when its project
 * list did, [onGone] when the user no longer belongs to it, [onCreated] to open a new one.
 */
class OrganizationManagementModel(
    private val controller: AppController,
    private val scope: CoroutineScope,
    private val onChanged: (Organization) -> Unit,
    private val onProjectsChanged: (Organization) -> Unit,
    private val onGone: (Organization) -> Unit,
    private val onCreated: (Organization) -> Unit,
) {
    private val mutableState = MutableStateFlow(OrganizationManagementState())
    val state: StateFlow<OrganizationManagementState> = mutableState.asStateFlow()
    private var actionJob: Job? = null

    fun loadLimits() {
        scope.launch {
            val limits = runCatchingCancellable { controller.loadOrganizationLimits() }.getOrNull()
            mutableState.update { it.copy(limits = limits) }
        }
    }

    fun loadTransferableProjects() {
        mutableState.update { it.copy(isLoadingTransferable = true, transferableProjects = emptyList()) }
        scope.launch {
            val result = runCatchingCancellable { controller.loadTransferableProjects() }
            mutableState.update {
                it.copy(
                    isLoadingTransferable = false,
                    transferableProjects = result.getOrDefault(emptyList()),
                    failed = if (result.isFailure) OrganizationAction.AddProjects else it.failed,
                    errorMessage = result.exceptionOrNull()?.message ?: it.errorMessage,
                )
            }
        }
    }

    fun create(name: String, slug: String, summary: String) = run(OrganizationAction.Create) {
        val created = controller.createOrganization(name, slug, summary)
        mutableState.update { it.copy(limits = it.limits?.let { limits -> limits.copy(current = limits.current + 1) }) }
        onCreated(created)
    }

    /** Saves the fields, then the icon: a new [icon] replaces it, [removeIcon] clears it. */
    fun edit(
        organization: Organization,
        name: String,
        slug: String,
        summary: String,
        icon: ProjectFileUpload?,
        removeIcon: Boolean,
    ) = run(OrganizationAction.Edit) {
        var updated = controller.updateOrganization(organization, name, slug, summary)
        when {
            icon != null -> updated = controller.changeOrganizationIcon(updated, icon)
            removeIcon && updated.iconUrl != null -> updated = controller.deleteOrganizationIcon(updated)
        }
        onChanged(updated.copy(members = organization.members))
    }

    fun delete(organization: Organization) = run(OrganizationAction.Delete) {
        controller.deleteOrganization(organization)
        onGone(organization)
    }

    fun leave(organization: Organization) = run(OrganizationAction.Leave) {
        controller.leaveOrganization(organization)
        onGone(organization)
    }

    fun addProjects(organization: Organization, projectIds: List<String>) = run(OrganizationAction.AddProjects) {
        controller.addProjectsToOrganization(organization, projectIds)
        onProjectsChanged(organization)
    }

    fun removeProject(organization: Organization, projectId: String) = run(OrganizationAction.RemoveProject) {
        controller.removeProjectFromOrganization(organization, projectId)
        onProjectsChanged(organization)
    }

    fun clearStatus() {
        mutableState.update {
            if (it.running != null) it else it.copy(failed = null, errorMessage = null, completed = null)
        }
    }

    fun reset() {
        actionJob?.cancel()
        mutableState.value = OrganizationManagementState()
    }

    private fun run(action: OrganizationAction, block: suspend () -> Unit) {
        if (mutableState.value.running != null) return
        mutableState.update { it.copy(running = action, failed = null, errorMessage = null, completed = null) }
        actionJob = scope.launch {
            val result = runCatchingCancellable { block() }
            mutableState.update {
                it.copy(
                    running = null,
                    completed = action.takeIf { result.isSuccess },
                    failed = action.takeIf { result.isFailure },
                    errorMessage = result.exceptionOrNull()?.let { error ->
                        error.message ?: "The organization could not be updated."
                    },
                )
            }
        }
    }

    private suspend fun <T> runCatchingCancellable(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }
}
