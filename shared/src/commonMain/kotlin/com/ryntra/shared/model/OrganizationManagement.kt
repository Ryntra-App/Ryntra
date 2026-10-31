package com.ryntra.shared.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What labrinth accepts for an organization's own fields, mirrored from
 * `routes/v3/organizations.rs` (`NewOrganization`, `OrganizationEdit`) so a form can
 * refuse a value before the server does.
 */
object OrganizationRules {
    val NAME_LENGTH = 3..64
    val SLUG_LENGTH = 3..64
    val SUMMARY_LENGTH = 3..256

    /** `PATCH /organization/{id}/icon` reads at most 512 KiB. */
    const val ICON_BYTES = 512 * 1024

    private val slugPattern = Regex("^[a-zA-Z0-9._-]+$")

    fun isSlugValid(slug: String): Boolean {
        val trimmed = slug.trim()
        return trimmed.length in SLUG_LENGTH && slugPattern.matches(trimmed)
    }

    /** The website's `generateUrlSlug`: what it fills the URL field with as a name is typed. */
    fun slugFromName(name: String): String = name.trim()
        .lowercase()
        .replace("+", "-plus")
        .replace(Regex("[!\"'`]"), "")
        .replace(Regex("[^a-z0-9._-]+"), "-")
        .replace(Regex("-+"), "-")
        .trim('-')
        .take(SLUG_LENGTH.last)

    fun isNameValid(name: String): Boolean = name.trim().length in NAME_LENGTH

    fun isSummaryValid(summary: String): Boolean = summary.trim().length in SUMMARY_LENGTH

    fun problems(name: String, slug: String, summary: String): List<OrganizationFieldProblem> = buildList {
        if (!isNameValid(name)) add(OrganizationFieldProblem.Name)
        if (!isSlugValid(slug)) add(OrganizationFieldProblem.Slug)
        if (!isSummaryValid(summary)) add(OrganizationFieldProblem.Summary)
    }

    fun iconProblem(file: ProjectFileUpload): OrganizationFieldProblem? = when {
        !file.contentType.startsWith("image/") -> OrganizationFieldProblem.IconNotImage
        file.bytes.size > ICON_BYTES -> OrganizationFieldProblem.IconTooLarge
        else -> null
    }
}

/** A field the form has to point at. The platforms word each one in their own strings. */
enum class OrganizationFieldProblem {
    Name,
    Slug,
    Summary,
    IconNotImage,
    IconTooLarge,
}

@Serializable
data class NewOrganization(
    val name: String,
    val slug: String,
    val description: String,
)

/**
 * A partial edit. Only changed fields are sent: labrinth answers a slug equal to the
 * organization's own with "Slug collides", so resending an unchanged slug fails the save.
 */
@Serializable
data class OrganizationEdit(
    val name: String? = null,
    val slug: String? = null,
    val description: String? = null,
) {
    val isEmpty: Boolean
        get() = name == null && slug == null && description == null

    companion object {
        fun between(organization: Organization, name: String, slug: String, summary: String): OrganizationEdit =
            OrganizationEdit(
                name = name.trim().takeIf { it != organization.name },
                slug = slug.trim().takeIf { it != organization.slug },
                description = summary.trim().takeIf { it != organization.description },
            )
    }
}

/** `GET /v3/limits/organizations`: how many organizations this account may still create. */
@Serializable
data class OrganizationLimits(
    val current: Int,
    val max: Int,
) {
    val isReached: Boolean
        get() = current >= max
}

/** Totals for the organization header, summed over the projects it manages. */
data class OrganizationStats(
    val projectCount: Int,
    val memberCount: Int,
    val downloads: Long,
    val followers: Long,
) {
    companion object {
        fun of(projects: List<Project>, members: List<ProjectMember>): OrganizationStats = OrganizationStats(
            projectCount = projects.size,
            memberCount = members.count { it.accepted },
            downloads = projects.sumOf { it.downloads },
            followers = projects.sumOf { it.followers },
        )
    }
}

/**
 * What the signed-in member may do here, read from their organization permission bits.
 * An owner holds every bit; a pending invite holds none until it is accepted.
 */
data class OrganizationAccess(
    val isMember: Boolean,
    val isOwner: Boolean,
    val isPendingInvite: Boolean,
    val canEditDetails: Boolean,
    val canAddProjects: Boolean,
    val canRemoveProjects: Boolean,
    val canDelete: Boolean,
) {
    /** Owners cannot leave; they transfer ownership or delete the organization. */
    val canLeave: Boolean
        get() = isMember && !isOwner && !isPendingInvite

    companion object {
        fun of(members: List<ProjectMember>, userId: String?): OrganizationAccess {
            val member = members.firstOrNull { it.user.id == userId }
            val isActive = member != null && member.accepted
            fun allows(bit: Int) = isActive && member.hasOrganizationPermission(bit)
            return OrganizationAccess(
                isMember = member != null,
                isOwner = member?.isOwner == true,
                isPendingInvite = member != null && !member.accepted,
                canEditDetails = allows(OrganizationPermissionBits.Edit),
                canAddProjects = allows(OrganizationPermissionBits.AddProject),
                canRemoveProjects = allows(OrganizationPermissionBits.RemoveProject),
                canDelete = allows(OrganizationPermissionBits.DeleteOrganization),
            )
        }
    }
}

@Serializable
internal data class OrganizationProjectAdd(
    @SerialName("project_id") val projectId: String,
)

@Serializable
internal data class OrganizationProjectRemoval(
    @SerialName("new_owner") val newOwner: String,
)
