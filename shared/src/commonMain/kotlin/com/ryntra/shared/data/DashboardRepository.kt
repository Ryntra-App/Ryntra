package com.ryntra.shared.data

import com.ryntra.shared.model.BookedRevenueDay
import com.ryntra.shared.model.AnalyticsStatus
import com.ryntra.shared.model.AnalyticsRange
import com.ryntra.shared.model.Dashboard
import com.ryntra.shared.model.AccountProfileUpdate
import com.ryntra.shared.model.AffiliateReport
import com.ryntra.shared.model.Account
import com.ryntra.shared.model.AnalyticsQuery
import com.ryntra.shared.model.AnalyticsReport
import com.ryntra.shared.model.CreateVersionRequest
import com.ryntra.shared.model.BrowseHighlights
import com.ryntra.shared.model.BrowseMetadata
import com.ryntra.shared.model.CreateProjectRequest
import com.ryntra.shared.model.DisclosureChangeSet
import com.ryntra.shared.model.ProjectCreationMetadata
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.ProjectDependency
import com.ryntra.shared.model.ProjectDisclosure
import com.ryntra.shared.model.ProjectSearchPage
import com.ryntra.shared.model.ProjectSearchQuery
import com.ryntra.shared.model.ProjectSearchSort
import com.ryntra.shared.model.ProjectFileUpload
import com.ryntra.shared.model.NewOrganization
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.OrganizationEdit
import com.ryntra.shared.model.OrganizationLimits
import com.ryntra.shared.model.ModrinthNotification
import com.ryntra.shared.model.ModerationThread
import com.ryntra.shared.model.PeopleSearch
import com.ryntra.shared.model.PersonResult
import com.ryntra.shared.model.UserProfile
import com.ryntra.shared.model.ProjectMember
import com.ryntra.shared.model.ProjectMemberUpdate
import com.ryntra.shared.model.ProjectTeamRoster
import com.ryntra.shared.model.ProjectVersion
import com.ryntra.shared.model.VersionUpdate
import com.ryntra.shared.model.WalletReport
import com.ryntra.shared.network.ApiException
import com.ryntra.shared.network.ModrinthApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime

class DashboardRepository(
    private val api: ModrinthApi,
) {
    suspend fun load(token: String): Dashboard = coroutineScope {
        val account = api.getCurrentAccount(token)
        val projects = async { api.getProjects(account.id, token) }
        val organizations = async { api.getOrganizations(account.id, token) }

        Dashboard(
            account = account,
            projects = projects.await().sortedByDescending { it.updated.orEmpty() },
            organizations = organizations.await().sortedBy { it.name.lowercase() },
        )
    }

    suspend fun loadProject(projectIdOrSlug: String, token: String): Project =
        api.getProject(projectIdOrSlug, token)

    suspend fun updateAccountProfile(userId: String, update: AccountProfileUpdate, token: String) =
        api.updateAccountProfile(userId, update, token)

    suspend fun changeUserAvatar(userId: String, file: ProjectFileUpload, token: String) =
        api.changeUserAvatar(userId, file, token)

    suspend fun deleteUserAvatar(userId: String, token: String) =
        api.deleteUserAvatar(userId, token)

    suspend fun loadCurrentAccount(token: String): Account = api.getCurrentAccount(token)

    suspend fun loadNotifications(userId: String, token: String): List<ModrinthNotification> =
        api.getNotifications(userId, token)

    suspend fun markNotificationsRead(notificationIds: List<String>, token: String) =
        api.markNotificationsRead(notificationIds, token)

    suspend fun loadModerationThread(threadId: String, token: String): ModerationThread =
        api.getModerationThread(threadId, token)

    suspend fun replyToModerationThread(
        threadId: String,
        body: String,
        replyingTo: String?,
        token: String,
    ) = api.replyToModerationThread(threadId, body, replyingTo, token)

    suspend fun deleteModerationMessage(messageId: String, token: String) =
        api.deleteModerationMessage(messageId, token)

    suspend fun updateProject(projectIdOrSlug: String, update: com.ryntra.shared.model.ProjectUpdate, token: String) =
        api.updateProject(projectIdOrSlug, update, token)

    suspend fun deleteProject(projectIdOrSlug: String, token: String) =
        api.deleteProject(projectIdOrSlug, token)

    suspend fun searchProjects(query: ProjectSearchQuery, token: String?): ProjectSearchPage =
        api.searchProjects(query, token)

    /** Filter options come from two independent tag routes, so they are fetched together. */
    suspend fun loadBrowseMetadata(): BrowseMetadata = coroutineScope {
        val versions = async { api.getGameVersions() }
        val loaders = async { api.getLoaders() }
        BrowseMetadata(gameVersions = versions.await(), loaders = loaders.await())
    }

    /**
     * Shown before anything is typed. Both lists are the same route with a different sort, so
     * they run in parallel and a failure of one does not blank the other.
     */
    suspend fun loadBrowseHighlights(token: String?): BrowseHighlights = coroutineScope {
        val popular = async {
            runCatching {
                api.searchProjects(
                    ProjectSearchQuery(sort = ProjectSearchSort.Downloads, limit = HIGHLIGHT_COUNT),
                    token,
                ).hits
            }.getOrDefault(emptyList())
        }
        val updated = async {
            runCatching {
                api.searchProjects(
                    ProjectSearchQuery(sort = ProjectSearchSort.Updated, limit = HIGHLIGHT_COUNT),
                    token,
                ).hits
            }.getOrDefault(emptyList())
        }
        BrowseHighlights(popular = popular.await(), recentlyUpdated = updated.await())
    }

    suspend fun loadProjectDisclosures(
        projectIdOrSlug: String,
        token: String,
    ): List<ProjectDisclosure> = api.getProjectDisclosures(projectIdOrSlug, token)

    suspend fun modifyProjectDisclosures(
        projectIdOrSlug: String,
        changes: DisclosureChangeSet,
        token: String,
    ) = api.modifyProjectDisclosures(projectIdOrSlug, changes, token)

    suspend fun loadProjectCreationMetadata(): ProjectCreationMetadata = coroutineScope {
        val types = async { api.getProjectTypes() }
        val categories = async { api.getProjectCategories() }
        val licenses = async { api.getLicenses() }
        ProjectCreationMetadata(types.await(), categories.await(), licenses.await())
    }

    suspend fun createProject(request: CreateProjectRequest, token: String): Project = api.createProject(request, token)

    suspend fun loadProjectVersions(projectIdOrSlug: String, token: String): List<ProjectVersion> =
        api.getProjectVersions(projectIdOrSlug, token)

    /**
     * The comparison period and the current one are independent windows, so they are
     * fetched as two requests in parallel rather than one over both. Each then covers half
     * the span — 180 days apiece for the longest range instead of 360 — and Modrinth, which
     * computes analytics on request, answers each well inside the time the single request
     * could take on its own.
     */
    suspend fun loadAnalytics(query: AnalyticsQuery, token: String): AnalyticsReport = coroutineScope {
        val current = query.copy(startTime = query.currentStartTime, slices = query.currentSlices)
        val previousSlices = (query.slices - query.currentSlices).coerceAtLeast(0)
        val previous = when {
            previousSlices == 0 -> null
            AnalyticsRange.isHourly(query.periodDays) -> current.weekEarlier()
            else -> query.copy(
                endTime = query.currentStartTime,
                currentStartTime = query.startTime,
                slices = previousSlices,
                currentSlices = previousSlices,
            )
        }

        // Revenue is booked daily, so an hourly range would only ever get zeros back.
        val hasRevenue = !AnalyticsRange.isHourly(query.periodDays)
        val coreCurrent = async { fetchAnalytics(current, includeRevenue = false, token) }
        val corePrevious = previous?.let { async { fetchAnalytics(it, includeRevenue = false, token) } }
        val revenueCurrent = if (hasRevenue) async { fetchAnalytics(current, includeRevenue = true, token) } else null
        val bookedRevenue = if (hasRevenue) null else async { loadLatestBookedRevenue(query, token) }
        val revenuePrevious = if (hasRevenue) previous?.let { async { fetchAnalytics(it, includeRevenue = true, token) } } else null

        val coreResponses = listOfNotNull(coreCurrent.await(), corePrevious?.await())
        val revenueResponses = listOfNotNull(revenueCurrent?.await(), revenuePrevious?.await())
        AnalyticsReport(
            points = coreResponses.first().points,
            revenuePoints = revenueResponses.firstOrNull()?.points.orEmpty(),
            previousPoints = coreResponses.getOrNull(1)?.points.orEmpty(),
            previousRevenuePoints = revenueResponses.getOrNull(1)?.points.orEmpty(),
            events = coreResponses.first().events,
            periodStartTime = query.currentStartTime,
            periodEndTime = query.endTime,
            // A comparison against a period that failed to load would be meaningless, so
            // either window failing marks the whole report as failed.
            coreStatus = coreResponses.firstFailedStatusOrSuccess(),
            revenueStatus = if (hasRevenue) revenueResponses.firstFailedStatusOrSuccess() else AnalyticsStatus.DAILY_ONLY,
            latestBookedRevenue = bookedRevenue?.await(),
        )
    }

    suspend fun loadUserProjects(userId: String, token: String): List<Project> = api.getProjects(userId, token)

    /**
     * The same hours a week back. Downloads follow the day of the week, so the last 24
     * hours compared with the 24 before them mostly showed a weekend against a weekday;
     * against the same day last week the shape matches and only real growth stands out.
     */
    @OptIn(ExperimentalTime::class)
    private fun AnalyticsQuery.weekEarlier(): AnalyticsQuery {
        val start = (Instant.parse(startTime) - 7.days).toString()
        return copy(
            startTime = start,
            endTime = (Instant.parse(endTime) - 7.days).toString(),
            currentStartTime = start,
        )
    }

    /**
     * Downloads over the last [hours], one point per hour, without the revenue and previous
     * period a full report fetches. The live counter only needs the recent rate.
     */
    @OptIn(ExperimentalTime::class)
    suspend fun loadHourlyDownloads(projectIds: List<String>, hours: Int, token: String): AnalyticsReport {
        val end = Clock.System.now()
        val query = AnalyticsQuery(
            startTime = (end - hours.hours).toString(),
            endTime = end.toString(),
            slices = hours,
            projectIds = projectIds,
            periodDays = 1,
        )
        val response = fetchAnalytics(query, includeRevenue = false, token)
        return AnalyticsReport(points = response.points, coreStatus = listOf(response).firstFailedStatusOrSuccess())
    }

    private suspend fun fetchAnalytics(
        query: AnalyticsQuery,
        includeRevenue: Boolean,
        token: String,
    ): com.ryntra.shared.network.AnalyticsResponse = coroutineScope {
        query.batchedByProjectIds()
            .map { batchedQuery -> async { getAnalyticsRetryingDrops(batchedQuery, includeRevenue, token) } }
            .awaitAll()
            .merge()
    }

    /**
     * A dropped connection or a 5xx is usually gone a moment later, and showing "could not
     * reach Modrinth" for it made people press Retry by hand. Such a request is sent once
     * more before the failure is reported. Timeouts are not retried: a range that took a
     * minute to time out would only keep the screen waiting another minute.
     */
    private suspend fun getAnalyticsRetryingDrops(
        query: AnalyticsQuery,
        includeRevenue: Boolean,
        token: String,
    ): com.ryntra.shared.network.AnalyticsResponse {
        val first = api.getAnalytics(query, includeRevenue, token)
        val isDrop = first.status == AnalyticsStatus.UNREACHABLE || first.status in 500..599
        if (!isDrop) return first
        delay(DROPPED_REQUEST_RETRY_DELAY)
        return api.getAnalytics(query, includeRevenue, token)
    }

    /**
     * Revenue is booked a day at a time and arrives late, so the last 24 hours never have
     * any. The hourly range shows the most recent booked day instead, looked up over the
     * past week in daily slices.
     */
    @OptIn(ExperimentalTime::class)
    private suspend fun loadLatestBookedRevenue(query: AnalyticsQuery, token: String): BookedRevenueDay? {
        val end = runCatching { Instant.parse(query.endTime) }.getOrNull() ?: return null
        val start = (end - BOOKED_REVENUE_LOOKBACK_DAYS.days).toString()
        val week = query.copy(
            startTime = start,
            currentStartTime = start,
            slices = BOOKED_REVENUE_LOOKBACK_DAYS,
            currentSlices = BOOKED_REVENUE_LOOKBACK_DAYS,
            periodDays = BOOKED_REVENUE_LOOKBACK_DAYS,
        )
        val response = fetchAnalytics(week, includeRevenue = true, token)
        if (response.status !in 200..299) return null
        val day = response.points.lastOrNull { it.metrics.revenue > 0.0 } ?: return null
        return BookedRevenueDay(
            startTime = day.startTime,
            total = day.metrics.revenue,
            projects = day.projects.mapValues { (_, metrics) -> metrics.revenue },
        )
    }

    @OptIn(ExperimentalTime::class)
    suspend fun loadWallet(token: String): WalletReport = coroutineScope {
        val balance = async { api.getPayoutBalance(token) }
        val history = async { api.getPayoutHistory(token) }
        val thresholds = async { api.getTaxFormThresholds() }
        buildWalletReport(
            balance = balance.await(),
            history = history.await(),
            taxFormThresholds = thresholds.await(),
            nowEpochMillis = Clock.System.now().toEpochMilliseconds(),
        )
    }

    suspend fun cancelPayout(payoutId: String, token: String) = api.cancelPayout(payoutId, token)

    @OptIn(ExperimentalTime::class)
    suspend fun loadAffiliateReport(rangeDays: Int, token: String): AffiliateReport {
        val end = Clock.System.now()
        val start = end - rangeDays.days
        return api.getAffiliateReport(start.toString(), end.toString(), rangeDays, token)
    }

    suspend fun enrichDependencies(dependencies: List<ProjectDependency>, token: String): List<ProjectDependency> = coroutineScope {
        val unresolvedVersionIds = dependencies
            .filter { it.projectId.isNullOrBlank() }
            .mapNotNull(ProjectDependency::versionId)
            .distinct()
        val versionsById = runCatching { api.getVersionsByIds(unresolvedVersionIds, token) }
            .getOrDefault(emptyList())
            .associateBy(ProjectVersion::id)
        val resolvedProjectIds = dependencies.mapNotNull { dependency ->
            dependency.projectId?.takeIf(String::isNotBlank)
                ?: dependency.versionId?.let(versionsById::get)?.projectId
        }.distinct()
        val projectsById = runCatching { api.getProjectsByIds(resolvedProjectIds, token) }
            .getOrDefault(emptyList())
            .associateBy(Project::id)

        dependencies.map { dependency ->
            val resolvedProjectId = dependency.projectId?.takeIf(String::isNotBlank)
                ?: dependency.versionId?.let(versionsById::get)?.projectId
            val project = resolvedProjectId?.let(projectsById::get)
            dependency.copy(title = project?.title, iconUrl = project?.iconUrl)
        }
    }

    suspend fun createVersion(projectId: String, request: CreateVersionRequest, token: String): ProjectVersion =
        api.createVersion(projectId, request, token)

    suspend fun updateVersion(versionId: String, update: VersionUpdate, token: String) =
        api.updateVersion(versionId, update, token)

    suspend fun deleteVersion(versionId: String, token: String) = api.deleteVersion(versionId, token)

    suspend fun loadProjectMembers(projectIdOrSlug: String, teamId: String?, token: String): List<ProjectMember> =
        api.getProjectMembers(projectIdOrSlug, teamId, token)

    /**
     * Project team + organization members (when the project belongs to an org).
     * Org members inherit access on Modrinth; they are listed separately so creators
     * can see who manages the project through the organization.
     */
    suspend fun loadProjectTeamRoster(project: Project, token: String): ProjectTeamRoster {
        val projectKey = project.slug?.takeIf { it.isNotBlank() } ?: project.id
        val projectMembers = runCatching {
            api.getProjectMembers(projectKey, project.team, token)
        }.getOrDefault(emptyList())

        val orgKey = project.organization?.trim().orEmpty()
        if (orgKey.isEmpty()) {
            return ProjectTeamRoster(projectMembers = projectMembers)
        }

        val organization = runCatching { api.getOrganization(orgKey, token) }.getOrNull()
        val organizationMembers = runCatching {
            val lookup = organization?.slug?.takeIf { it.isNotBlank() }
                ?: organization?.id?.takeIf { it.isNotBlank() }
                ?: orgKey
            api.getOrganizationMembers(
                organizationIdOrSlug = lookup,
                teamId = organization?.teamId,
                token = token,
            )
        }.getOrDefault(emptyList())

        return ProjectTeamRoster(
            projectMembers = projectMembers,
            organizationMembers = organizationMembers,
            organization = organization,
        )
    }

    suspend fun loadOrganizationMembers(
        organizationIdOrSlug: String,
        teamId: String?,
        token: String,
    ): List<ProjectMember> = api.getOrganizationMembers(organizationIdOrSlug, teamId, token)

    suspend fun findUser(username: String, token: String): Account? = api.findUser(username, token)

    /** The profile's three parts are independent requests, so they go out together. */
    suspend fun loadUserProfile(idOrUsername: String, token: String): UserProfile? = coroutineScope {
        val account = api.findUser(idOrUsername, token) ?: return@coroutineScope null
        val projects = async { api.getProjects(account.id, token) }
        val organizations = async { api.getOrganizations(account.id, token) }
        UserProfile(
            account = account,
            projects = projects.await().sortedByDescending { it.downloads },
            organizations = organizations.await(),
        )
    }

    /**
     * People for a Browse query: the exact username and the authors of matching projects.
     * Project search carries only author names, so each candidate is looked up for its
     * avatar; a name that no longer resolves is dropped.
     */
    suspend fun searchPeople(text: String, token: String): List<PersonResult> = coroutineScope {
        val query = text.trim()
        if (query.length < MIN_PEOPLE_QUERY) return@coroutineScope emptyList()
        val exact = async { api.findUser(query, token) }
        val hits = api.searchProjects(ProjectSearchQuery(text = query, limit = PEOPLE_SEARCH_HITS), token).hits
        val authors = PeopleSearch.candidateAuthors(query, hits)
            .map { name -> async { api.findUser(name, token) } }
            .awaitAll()
            .filterNotNull()
        PeopleSearch.merge(exact.await(), authors, PeopleSearch.matchingProjectCounts(hits))
    }

    /** Rosters of several teams in one request, in the order Modrinth returns them. */
    suspend fun loadTeams(teamIds: List<String>, token: String): List<List<ProjectMember>> =
        teamIds.distinct().chunked(TEAMS_PER_REQUEST).flatMap { api.getTeams(it, token) }

    suspend fun loadFollowedProjects(userId: String, token: String): List<Project> =
        api.getFollowedProjects(userId, token).sortedByDescending { it.updated ?: "" }

    suspend fun followProject(projectId: String, token: String) = api.followProject(projectId, token)

    suspend fun unfollowProject(projectId: String, token: String) = api.unfollowProject(projectId, token)

    suspend fun addTeamMember(teamId: String, userId: String, token: String) = api.addTeamMember(teamId, userId, token)

    suspend fun updateTeamMember(teamId: String, userId: String, update: ProjectMemberUpdate, token: String) =
        api.updateTeamMember(teamId, userId, update, token)

    suspend fun deleteTeamMember(teamId: String, userId: String, token: String) = api.deleteTeamMember(teamId, userId, token)

    suspend fun joinTeam(teamId: String, token: String) = api.joinTeam(teamId, token)

    suspend fun transferTeamOwnership(teamId: String, userId: String, token: String) =
        api.transferTeamOwnership(teamId, userId, token)

    suspend fun changeProjectIcon(projectIdOrSlug: String, file: ProjectFileUpload, token: String) =
        api.changeProjectIcon(projectIdOrSlug, file, token)

    suspend fun deleteProjectIcon(projectIdOrSlug: String, token: String) = api.deleteProjectIcon(projectIdOrSlug, token)

    suspend fun addGalleryImage(
        projectIdOrSlug: String,
        file: ProjectFileUpload,
        featured: Boolean,
        title: String,
        description: String,
        token: String,
    ) = api.addGalleryImage(projectIdOrSlug, file, featured, title, description, token)

    suspend fun deleteGalleryImage(projectIdOrSlug: String, imageUrl: String, token: String) =
        api.deleteGalleryImage(projectIdOrSlug, imageUrl, token)

    suspend fun modifyGalleryImage(
        projectIdOrSlug: String,
        imageUrl: String,
        featured: Boolean? = null,
        title: String? = null,
        description: String? = null,
        ordering: Int? = null,
        token: String,
    ) = api.modifyGalleryImage(
        projectIdOrSlug = projectIdOrSlug,
        imageUrl = imageUrl,
        featured = featured,
        title = title,
        description = description,
        ordering = ordering,
        token = token,
    )

    suspend fun createOrganization(organization: NewOrganization, token: String): Organization =
        api.createOrganization(organization, token)

    suspend fun editOrganization(organizationId: String, edit: OrganizationEdit, token: String) =
        api.editOrganization(organizationId, edit, token)

    suspend fun deleteOrganization(organizationId: String, token: String) = api.deleteOrganization(organizationId, token)

    suspend fun changeOrganizationIcon(organizationId: String, file: ProjectFileUpload, token: String) =
        api.changeOrganizationIcon(organizationId, file, token)

    suspend fun deleteOrganizationIcon(organizationId: String, token: String) =
        api.deleteOrganizationIcon(organizationId, token)

    /** Adds each project in turn, as the website does; the first refusal stops the rest. */
    suspend fun addOrganizationProjects(organizationId: String, projectIds: List<String>, token: String) {
        projectIds.distinct().forEach { api.addOrganizationProject(organizationId, it, token) }
    }

    suspend fun removeOrganizationProject(organizationId: String, projectId: String, newOwnerId: String, token: String) =
        api.removeOrganizationProject(organizationId, projectId, newOwnerId, token)

    suspend fun loadOrganizationLimits(token: String): OrganizationLimits = api.getOrganizationLimits(token)

    suspend fun loadOrganization(organizationIdOrSlug: String, token: String): Organization =
        api.getOrganization(organizationIdOrSlug, token)

    /**
     * Projects the user could hand to an organization: those in no organization yet whose
     * team lists the user as owner, the same filter the website's transfer picker uses.
     */
    suspend fun loadTransferableProjects(userId: String, token: String): List<Project> {
        val candidates = api.getProjects(userId, token).filter { it.organization.isNullOrBlank() }
        val teamIds = candidates.mapNotNull { it.team?.takeIf(String::isNotBlank) }
        if (teamIds.isEmpty()) return emptyList()
        val ownedTeams = api.getTeams(teamIds, token)
            .flatten()
            .filter { it.user.id == userId && it.isOwner }
            .map { it.teamId }
            .toSet()
        return candidates
            .filter { it.team in ownedTeams }
            .sortedBy { it.title.lowercase() }
    }

    suspend fun loadOrganizationProjects(organizationIdOrSlug: String, token: String): List<Project> =
        api.getOrganizationProjects(organizationIdOrSlug, token)

    /**
     * Loads full organization detail: prefer v3 org payload (with members), then projects,
     * then fall back to dedicated members endpoint / team members.
     *
     * Project sources (merged, de-duplicated):
     * 1. GET `/v3/organization/{slug|id}/projects` (primary — only real org projects route)
     * 2. [knownProjects] already on the dashboard (instant / offline-friendly seed)
     * 3. Fresh user portfolio, filtered by organization id / slug / name
     */
    suspend fun loadOrganizationDetail(
        organization: Organization,
        token: String,
        knownProjects: List<Project> = emptyList(),
    ): OrganizationDetail = coroutineScope {
        val slugKey = organization.slug.trim()
        val idKey = organization.id.trim()
        val lookupKeys = listOf(slugKey, idKey).filter { it.isNotEmpty() }.distinct()

        val detailDeferred = async {
            var loaded: Organization? = null
            for (key in lookupKeys) {
                loaded = runCatching { api.getOrganization(key, token) }.getOrNull()
                if (loaded != null) break
            }
            loaded ?: organization
        }
        val projectsByRouteDeferred = async {
            var authError: Exception? = null
            var found: List<Project> = emptyList()
            for (key in lookupKeys) {
                try {
                    val list = api.getOrganizationProjects(key, token)
                    if (list.isNotEmpty()) {
                        found = list
                        break
                    }
                    // Successful empty — keep trying alternate key (slug vs id).
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    // 401/403 are meaningful; remember and rethrow if every key fails.
                    if (error is ApiException && (error.statusCode == 401 || error.statusCode == 403)) {
                        authError = error
                    }
                }
            }
            if (found.isEmpty() && authError != null) throw authError
            found
        }
        val userProjectsDeferred = async {
            runCatching {
                val userId = api.getCurrentAccount(token).id
                api.getProjects(userId, token)
            }.getOrDefault(emptyList())
        }

        val detail = detailDeferred.await()
        val fromRoute = projectsByRouteDeferred.await()
        val orgMatchers = organizationMatchers(detail, organization)
        val fromKnown = knownProjects.filter { it.belongsToOrganization(orgMatchers) }
        val fromPortfolio = userProjectsDeferred.await().filter { it.belongsToOrganization(orgMatchers) }

        val projects = (fromRoute + fromKnown + fromPortfolio)
            .distinctBy { it.id }
            .sortedByDescending { it.downloads }

        val members = detail.members.ifEmpty {
            var loaded = emptyList<ProjectMember>()
            for (key in lookupKeys) {
                loaded = runCatching {
                    api.getOrganizationMembers(key, detail.teamId ?: organization.teamId, token)
                }.getOrDefault(emptyList())
                if (loaded.isNotEmpty()) break
            }
            loaded
        }
        OrganizationDetail(
            organization = detail.copy(members = members),
            projects = projects,
            members = members.sortedWith(
                compareByDescending<ProjectMember> { it.isOwner }
                    .thenBy { it.ordering }
                    .thenBy { it.user.username.lowercase() },
            ),
        )
    }

    /** id / slug / display name keys used to match [Project.organization]. */
    private fun organizationMatchers(detail: Organization, fallback: Organization): Set<String> =
        setOf(
            detail.id,
            detail.slug,
            detail.name,
            fallback.id,
            fallback.slug,
            fallback.name,
        )
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    private fun Project.belongsToOrganization(matchers: Set<String>): Boolean {
        val org = organization?.trim()?.lowercase() ?: return false
        return org in matchers
    }

    fun close() = api.close()

    private companion object {
        /** Enough to fill a horizontal strip without paying for a full page of results. */
        const val HIGHLIGHT_COUNT = 10

        /** How far back the hourly range looks for a day with booked revenue. */
        const val BOOKED_REVENUE_LOOKBACK_DAYS = 7

        // One or two letters match half of Modrinth; people search waits for a real name.
        const val MIN_PEOPLE_QUERY = 3

        // Authors are drawn from the top matches only; deeper hits rarely name new people.
        const val PEOPLE_SEARCH_HITS = 40

        // Keeps the ids query string well inside URL length limits
        const val TEAMS_PER_REQUEST = 100

        val DROPPED_REQUEST_RETRY_DELAY = 1.5.seconds
    }
}

data class OrganizationDetail(
    val organization: Organization,
    val projects: List<Project>,
    val members: List<ProjectMember>,
)

private const val analyticsProjectBatchSize = 40

private fun AnalyticsQuery.batchedByProjectIds(): List<AnalyticsQuery> =
    projectIds
        .chunked(analyticsProjectBatchSize)
        .ifEmpty { listOf(emptyList()) }
        .map { projectBatch -> copy(projectIds = projectBatch) }

private fun List<com.ryntra.shared.network.AnalyticsResponse>.merge(): com.ryntra.shared.network.AnalyticsResponse {
    if (isEmpty()) return com.ryntra.shared.network.AnalyticsResponse(status = 200)
    return com.ryntra.shared.network.AnalyticsResponse(
        status = firstFailedStatusOrSuccess(),
        points = mergeAnalyticsPoints(map { it.points }),
        events = flatMap { it.events }.distinctBy { event ->
            listOf(
                event.projectId,
                event.timestamp,
                event.kind,
                event.versionId,
                event.statusFrom,
                event.statusTo,
            ).joinToString("|")
        }.sortedBy { it.timestamp },
    )
}

private fun List<com.ryntra.shared.network.AnalyticsResponse>.firstFailedStatusOrSuccess(): Int =
    firstOrNull { it.status !in 200..299 }?.status ?: firstOrNull()?.status ?: 200

private fun mergeAnalyticsPoints(
    groups: List<List<com.ryntra.shared.model.AnalyticsPoint>>,
): List<com.ryntra.shared.model.AnalyticsPoint> {
    val maxSize = groups.maxOfOrNull { it.size } ?: return emptyList()
    return List(maxSize) { index ->
        val pointsAtIndex = groups.mapNotNull { it.getOrNull(index) }
        val mergedProjects = mutableMapOf<String, com.ryntra.shared.model.AnalyticsMetrics>()
        pointsAtIndex.forEach { point ->
            point.projects.forEach { (projectId, metrics) ->
                mergedProjects[projectId] =
                    mergedProjects.getOrElse(projectId) { com.ryntra.shared.model.AnalyticsMetrics() } + metrics
            }
        }
        com.ryntra.shared.model.AnalyticsPoint(
            startTime = pointsAtIndex.firstOrNull()?.startTime.orEmpty(),
            metrics = pointsAtIndex.fold(com.ryntra.shared.model.AnalyticsMetrics()) { total, point ->
                total + point.metrics
            },
            projects = mergedProjects,
        )
    }
}
