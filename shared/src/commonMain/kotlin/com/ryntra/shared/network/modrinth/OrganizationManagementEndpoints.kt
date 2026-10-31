package com.ryntra.shared.network.modrinth

import com.ryntra.shared.model.NewOrganization
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.OrganizationEdit
import com.ryntra.shared.model.OrganizationLimits
import com.ryntra.shared.model.OrganizationProjectAdd
import com.ryntra.shared.model.OrganizationProjectRemoval
import com.ryntra.shared.model.ProjectFileUpload
import com.ryntra.shared.model.ProjectMember
import com.ryntra.shared.network.apiJson
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * Writes to an organization. Every route here exists on v3 only
 * (labrinth `routes/v3/organizations.rs` and `routes/v3/limits.rs`).
 */
internal class OrganizationManagementEndpoints(
    private val client: HttpClient,
) {
    suspend fun create(organization: NewOrganization, token: String): Organization =
        client.post("$V3/organization") {
            authorize(token)
            contentType(ContentType.Application.Json)
            setBody(organization)
        }.decode()

    suspend fun edit(organizationId: String, edit: OrganizationEdit, token: String) {
        client.patch("$V3/organization/$organizationId") {
            authorize(token)
            contentType(ContentType.Application.Json)
            setBody(edit)
        }.ensureSuccess()
    }

    /** The organization's projects pass to its owner as "Inherited Owner"; nothing is deleted with it. */
    suspend fun delete(organizationId: String, token: String) {
        client.delete("$V3/organization/$organizationId") { authorize(token) }.ensureSuccess()
    }

    suspend fun changeIcon(organizationId: String, file: ProjectFileUpload, token: String) {
        client.patch("$V3/organization/$organizationId/icon") {
            authorize(token)
            parameter("ext", file.imageExtension())
            contentType(ContentType.parse(file.contentType))
            setBody(file.bytes)
        }.ensureSuccess()
    }

    suspend fun deleteIcon(organizationId: String, token: String) {
        client.delete("$V3/organization/$organizationId/icon") { authorize(token) }.ensureSuccess()
    }

    /** Only a project's owner can hand it to an organization. */
    suspend fun addProject(organizationId: String, projectId: String, token: String) {
        client.post("$V3/organization/$organizationId/projects") {
            authorize(token)
            contentType(ContentType.Application.Json)
            setBody(OrganizationProjectAdd(projectId))
        }.ensureSuccess()
    }

    /** The project leaves the organization owned by [newOwnerId], who must be a member. */
    suspend fun removeProject(organizationId: String, projectId: String, newOwnerId: String, token: String) {
        client.delete("$V3/organization/$organizationId/projects/$projectId") {
            authorize(token)
            contentType(ContentType.Application.Json)
            setBody(OrganizationProjectRemoval(newOwnerId))
        }.ensureSuccess()
    }

    suspend fun limits(token: String): OrganizationLimits =
        client.get("$V3/limits/organizations") { authorize(token) }.decode()

    /** Members of several teams at once, grouped by team in no promised order. */
    suspend fun teams(teamIds: List<String>, token: String): List<List<ProjectMember>> {
        val ids = teamIds.filter(String::isNotBlank).distinct()
        if (ids.isEmpty()) return emptyList()
        return client.get("$V3/teams") {
            authorize(token)
            parameter("ids", apiJson.encodeToString(ids))
        }.decode()
    }

    private companion object {
        const val V3 = "https://api.modrinth.com/v3"
    }
}
