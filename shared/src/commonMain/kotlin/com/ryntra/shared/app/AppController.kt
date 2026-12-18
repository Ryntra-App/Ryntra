package com.ryntra.shared.app

import com.ryntra.shared.data.DashboardRepository
import com.ryntra.shared.data.OrganizationDetail
import com.ryntra.shared.model.AccountProfileUpdate
import com.ryntra.shared.model.Account
import com.ryntra.shared.model.AnalyticsQuery
import com.ryntra.shared.model.AnalyticsReport
import com.ryntra.shared.model.AnalyticsStatus
import com.ryntra.shared.model.CreateVersionRequest
import com.ryntra.shared.model.CreateProjectRequest
import com.ryntra.shared.model.ProjectCreationMetadata
import com.ryntra.shared.model.Dashboard
import com.ryntra.shared.model.BrowseHighlights
import com.ryntra.shared.model.BrowseMetadata
import com.ryntra.shared.model.ProjectDisclosure
import com.ryntra.shared.model.ProjectDisclosureDraft
import com.ryntra.shared.model.ProjectSearchPage
import com.ryntra.shared.model.ProjectSearchQuery
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.LiveDownloadCounter
import com.ryntra.shared.model.LiveTotals
import com.ryntra.shared.model.OrganizationRules
import com.ryntra.shared.model.OrganizationLimits
import com.ryntra.shared.model.OrganizationEdit
import com.ryntra.shared.model.NewOrganization
import com.ryntra.shared.model.ModrinthNotification
import com.ryntra.shared.model.ModerationThread
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.ProjectDependency
import com.ryntra.shared.model.ProjectFileUpload
import com.ryntra.shared.model.ProjectUploadLimits
import com.ryntra.shared.model.ProjectMember
import com.ryntra.shared.model.ProjectMemberUpdate
import com.ryntra.shared.model.ProjectTeamRoster
import com.ryntra.shared.model.ProjectVersion
import com.ryntra.shared.model.VersionUpdate
import com.ryntra.shared.model.PersonResult
import com.ryntra.shared.model.UserProfile
import com.ryntra.shared.model.WalletReport
import com.ryntra.shared.model.YearInReview
import com.ryntra.shared.model.YearInReviewCache
import com.ryntra.shared.model.YearInReviewStore
import com.ryntra.shared.model.AffiliateReport
import com.ryntra.shared.network.ModrinthApi
import com.ryntra.shared.network.ApiException
import com.ryntra.shared.network.createPlatformHttpClient
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

class AppController internal constructor(
    private val repository: DashboardRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutableState = MutableStateFlow<AppState>(AppState.SignedOut)
    private var accessToken: String? = null
    private var loadJob: Job? = null

    private val analyticsCache = AnalyticsCache()
    private val yearInReviewLoader = YearInReviewLoader(repository)

    // About forty requests go into one story, so the finished one is kept for the session.
    private var yearInReview: YearInReview? = null

    /** Set by each platform to keep finished stories on disk; without it they last a session. */
    var yearInReviewStore: YearInReviewStore? = null

    // Bumped on every sign-in and sign-out so entries written by a request still in
    // flight when the account changed can never be read back by the next account.
    private var analyticsGeneration = 0

    val state: StateFlow<AppState> = mutableState.asStateFlow()

    constructor() : this(
        DashboardRepository(ModrinthApi(createPlatformHttpClient())),
    )

    /**
     * [cachedDashboard] is what this account looked like at the end of the last session.
     * It is shown at once, marked as refreshing, while the fresh copy loads, so a restart
     * opens on real content instead of a spinner.
     */
    fun signIn(token: String, cachedDashboard: Dashboard? = null) {
        val normalizedToken = token.trim()
        if (normalizedToken.isEmpty()) {
            mutableState.value = AppState.Failed("Enter a Modrinth access token.")
            return
        }
        accessToken = normalizedToken
        discardCachedAnalytics()
        load(previousDashboard = cachedDashboard)
    }

    fun refresh() {
        val dashboard = currentDashboard() ?: return
        load(previousDashboard = dashboard)
    }

    suspend fun loadProjectDetails(projectIdOrSlug: String): Project {
        val token = accessToken ?: error("Sign in before loading project details.")
        return repository.loadProject(projectIdOrSlug, token)
    }

    suspend fun loadProjectVersions(projectIdOrSlug: String): List<ProjectVersion> {
        val token = accessToken ?: error("Sign in before loading project versions.")
        return repository.loadProjectVersions(projectIdOrSlug, token)
    }

    /**
     * Returns a recent report for this range, joins a request for it that is already
     * running, or starts one. Switching back to a range is instant, and opening the tab
     * while its prefetch is still in flight waits on that request instead of sending a
     * second one. Use [refreshAnalytics] to force a round trip.
     *
     * The request runs in the controller's own scope, on [Dispatchers.Default]: the
     * response for a long range is tens of thousands of JSON objects, and parsing it
     * on the caller's dispatcher put that work on the main thread of both apps.
     */
    suspend fun loadAnalytics(query: AnalyticsQuery): AnalyticsReport {
        val token = requireToken("loading analytics")
        val key = query.analyticsCacheKey(analyticsGeneration)
        return analyticsCache.getOrLoad(key, scope) { loadCheckedAnalytics(query, token) }
    }

    /**
     * Modrinth sometimes answers an analytics request with success and nothing in it,
     * which looked like a real zero and then sat in the cache. Such an answer is asked
     * for once more; if it is still empty it is marked [AnalyticsStatus.NO_DATA], which
     * keeps it out of the cache and lets the screen offer a retry.
     */
    private suspend fun loadCheckedAnalytics(query: AnalyticsQuery, token: String): AnalyticsReport {
        val lifetimeDownloads = currentDashboard()?.projects
            ?.filter { it.id in query.projectIds }
            ?.sumOf { it.downloads } ?: 0L
        val first = repository.loadAnalytics(query, token)
        if (!first.looksLikeMissingData(query.periodDays, lifetimeDownloads)) return first
        delay(MISSING_DATA_RETRY_DELAY)
        val second = repository.loadAnalytics(query, token)
        return if (second.looksLikeMissingData(query.periodDays, lifetimeDownloads)) {
            second.copy(coreStatus = AnalyticsStatus.NO_DATA)
        } else {
            second
        }
    }

    /** Drops what was cached for this range and fetches it again. */
    suspend fun refreshAnalytics(query: AnalyticsQuery): AnalyticsReport {
        analyticsCache.invalidate(query.analyticsCacheKey(analyticsGeneration))
        return loadAnalytics(query)
    }

    /** The story for [year]; fails when any month's analytics could not be read. */
    suspend fun loadYearInReview(year: Int): YearInReview {
        yearInReview?.takeIf { it.year == year }?.let { return it }
        val dashboard = currentDashboard() ?: error("Sign in before loading the year in review.")
        val key = YearInReviewCache.key(dashboard.account.id, year)
        val store = yearInReviewStore
        if (store != null) {
            val stored = withContext(Dispatchers.Default) {
                store.read(key)?.let { YearInReviewCache.decode(it, dashboard.account.id, nowMillis()) }
            }
            if (stored != null) {
                yearInReview = stored
                return stored
            }
        }
        val generation = analyticsGeneration
        val story = yearInReviewLoader.load(year, dashboard, requireToken("loading the year in review"))
        if (generation == analyticsGeneration) {
            yearInReview = story
            store?.let { withContext(Dispatchers.Default) { it.write(key, YearInReviewCache.encode(story, dashboard.account.id, nowMillis())) } }
        }
        return story
    }

    @OptIn(ExperimentalTime::class)
    private fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

    private fun discardCachedAnalytics() {
        analyticsGeneration++
        yearInReview = null
        scope.launch { analyticsCache.clear() }
    }

    suspend fun loadWallet(): WalletReport {
        return repository.loadWallet(requireToken("loading wallet"))
    }

    /** Null for an account outside Modrinth's affiliate program, which has no codes. */
    suspend fun loadAffiliateReport(rangeDays: Int): AffiliateReport? {
        val account = currentDashboard()?.account ?: return null
        if (!account.isAffiliate) return null
        return repository.loadAffiliateReport(rangeDays, requireToken("loading affiliate links"))
    }

    suspend fun cancelPayout(payoutId: String) {
        repository.cancelPayout(payoutId, requireToken("cancelling a withdrawal"))
    }

    suspend fun loadNotifications(): List<ModrinthNotification> {
        val token = requireToken("loading notifications")
        val account = currentDashboard()?.account ?: error("Load the dashboard before loading notifications.")
        return repository.loadNotifications(account.id, token)
    }

    suspend fun markNotificationsRead(notificationIds: List<String>) {
        val token = requireToken("updating notifications")
        repository.markNotificationsRead(notificationIds, token)
    }

    suspend fun acceptNotificationInvitation(notification: ModrinthNotification) {
        val teamId = notification.actions.firstNotNullOfOrNull { it.teamJoinId }
            ?: throw IllegalArgumentException("This notification does not contain a supported invitation action.")
        repository.joinTeam(teamId, requireToken("accepting an invitation"))
        repository.markNotificationsRead(listOf(notification.id), requireToken("updating notifications"))
    }

    fun updateCachedProject(project: Project) {
        mutableState.value = when (val current = mutableState.value) {
            is AppState.Ready -> AppState.Ready(current.dashboard.withFreshProject(project))
            is AppState.Loading -> current.copy(
                previousDashboard = current.previousDashboard?.withFreshProject(project),
            )
            is AppState.Failed -> current.copy(
                previousDashboard = current.previousDashboard?.withFreshProject(project),
            )
            AppState.SignedOut -> AppState.SignedOut
        }
    }

    suspend fun loadModerationThread(threadId: String): ModerationThread =
        repository.loadModerationThread(threadId, requireToken("loading project moderation"))

    suspend fun replyToModerationThread(threadId: String, body: String, replyingTo: String?) {
        val normalizedBody = body.trim()
        require(normalizedBody.isNotEmpty()) { "Write a reply before sending it." }
        require(normalizedBody.length <= MAX_MODERATION_REPLY_LENGTH) {
            "Moderation replies must be $MAX_MODERATION_REPLY_LENGTH characters or fewer."
        }
        repository.replyToModerationThread(
            threadId = threadId,
            body = normalizedBody,
            replyingTo = replyingTo,
            token = requireToken("replying to project moderation"),
        )
    }

    suspend fun deleteModerationMessage(messageId: String) {
        repository.deleteModerationMessage(messageId, requireToken("deleting a moderation reply"))
    }

    suspend fun loadProjectDependencies(versions: List<ProjectVersion>): List<ProjectDependency> {
        val token = requireToken("loading project dependencies")
        val latestDependencies = versions.maxByOrNull { it.datePublished.orEmpty() }?.dependencies.orEmpty()
        return repository.enrichDependencies(latestDependencies, token)
    }

    suspend fun loadProjectMembers(projectIdOrSlug: String, teamId: String?): List<ProjectMember> {
        val token = accessToken ?: error("Sign in before loading project members.")
        return repository.loadProjectMembers(projectIdOrSlug, teamId, token)
    }

    suspend fun loadProjectTeamRoster(project: Project): ProjectTeamRoster {
        val token = accessToken ?: error("Sign in before loading project members.")
        return repository.loadProjectTeamRoster(project, token)
    }

    suspend fun loadOrganizationMembers(organizationIdOrSlug: String, teamId: String?): List<ProjectMember> {
        val token = accessToken ?: error("Sign in before loading organization members.")
        return repository.loadOrganizationMembers(organizationIdOrSlug, teamId, token)
    }

    suspend fun loadOrganizationProjects(organizationIdOrSlug: String): List<Project> {
        val token = accessToken ?: error("Sign in before loading organization projects.")
        return repository.loadOrganizationProjects(organizationIdOrSlug, token)
    }

    suspend fun loadOrganizationDetail(organization: Organization): OrganizationDetail {
        val token = accessToken ?: error("Sign in before loading organization details.")
        val knownProjects = when (val current = mutableState.value) {
            is AppState.Ready -> current.dashboard.projects
            is AppState.Loading -> current.previousDashboard?.projects.orEmpty()
            is AppState.Failed -> current.previousDashboard?.projects.orEmpty()
            AppState.SignedOut -> emptyList()
        }
        return repository.loadOrganizationDetail(
            organization = organization,
            token = token,
            knownProjects = knownProjects,
        )
    }

    /**
     * Fresh totals for the live download screen, all projects or just [projectId]. Read from
     * the projects themselves rather than the dashboard, which may be minutes old.
     */
    suspend fun loadLiveTotals(projectId: String?): LiveTotals {
        val userId = requireNotNull(currentDashboard()?.account?.id) { "Sign in before opening the live counter." }
        val projects = repository.loadUserProjects(userId, requireToken("loading live totals"))
            .filter { projectId == null || it.id == projectId }
        return LiveTotals(downloads = projects.sumOf { it.downloads }, followers = projects.sumOf { it.followers })
    }

    /** Downloads per second for the live counter's estimate, from the last day of hourly analytics. */
    suspend fun loadLiveDownloadRate(projectId: String?): Double {
        val projectIds = projectId?.let(::listOf) ?: currentDashboard()?.projects?.map { it.id }.orEmpty()
        if (projectIds.isEmpty()) return 0.0
        val report = repository.loadHourlyDownloads(projectIds, LIVE_RATE_HOURS, requireToken("loading the download rate"))
        if (!report.isCoreAvailable) return 0.0
        return LiveDownloadCounter.rateFrom(report, projectId)
    }

    suspend fun loadOrganizationLimits(): OrganizationLimits =
        repository.loadOrganizationLimits(requireToken("checking organization limits"))

    /** Creates the organization with the user as its owner and lists it on the dashboard. */
    suspend fun createOrganization(name: String, slug: String, summary: String): Organization {
        require(OrganizationRules.problems(name, slug, summary).isEmpty()) { "Check the organization's name, URL and summary." }
        val token = requireToken("creating an organization")
        val created = repository.createOrganization(
            NewOrganization(name = name.trim(), slug = slug.trim(), description = summary.trim()),
            token,
        )
        if (accessToken == token) updateOrganizations { it + created }
        return created
    }

    /** Sends only the fields that changed and returns the organization as Modrinth now has it. */
    suspend fun updateOrganization(organization: Organization, name: String, slug: String, summary: String): Organization {
        require(OrganizationRules.problems(name, slug, summary).isEmpty()) { "Check the organization's name, URL and summary." }
        val token = requireToken("editing an organization")
        val edit = OrganizationEdit.between(organization, name, slug, summary)
        if (!edit.isEmpty) repository.editOrganization(organization.id, edit, token)
        return reloadOrganization(organization, token)
    }

    suspend fun changeOrganizationIcon(organization: Organization, file: ProjectFileUpload): Organization {
        require(OrganizationRules.iconProblem(file) == null) { "Organization icons must be images of 512 KiB or smaller." }
        val token = requireToken("changing an organization icon")
        repository.changeOrganizationIcon(organization.id, file, token)
        return reloadOrganization(organization, token)
    }

    suspend fun deleteOrganizationIcon(organization: Organization): Organization {
        val token = requireToken("removing an organization icon")
        repository.deleteOrganizationIcon(organization.id, token)
        return reloadOrganization(organization, token)
    }

    /** Its projects stay on Modrinth, passed to the organization's owner. */
    suspend fun deleteOrganization(organization: Organization) {
        val token = requireToken("deleting an organization")
        repository.deleteOrganization(organization.id, token)
        if (accessToken != token) return
        updateOrganizations { list -> list.filterNot { it.id == organization.id } }
        refresh()
    }

    /** Leaves the organization, or declines its invite, by removing the user from its team. */
    suspend fun leaveOrganization(organization: Organization) {
        val teamId = requireNotNull(organization.teamId?.takeIf(String::isNotBlank)) { "This organization has no team to leave." }
        val userId = requireNotNull(currentDashboard()?.account?.id) { "Sign in before leaving an organization." }
        val token = requireToken("leaving an organization")
        repository.deleteTeamMember(teamId, userId, token)
        if (accessToken == token) updateOrganizations { list -> list.filterNot { it.id == organization.id } }
    }

    suspend fun loadTransferableProjects(): List<Project> {
        val userId = requireNotNull(currentDashboard()?.account?.id) { "Sign in before moving projects." }
        return repository.loadTransferableProjects(userId, requireToken("loading your projects"))
    }

    suspend fun addProjectsToOrganization(organization: Organization, projectIds: List<String>) {
        val token = requireToken("adding projects to an organization")
        repository.addOrganizationProjects(organization.id, projectIds, token)
        if (accessToken == token) refresh()
    }

    /** The project leaves the organization owned by the signed-in user, as on the website. */
    suspend fun removeProjectFromOrganization(organization: Organization, projectId: String) {
        val userId = requireNotNull(currentDashboard()?.account?.id) { "Sign in before moving projects." }
        val token = requireToken("removing a project from an organization")
        repository.removeOrganizationProject(organization.id, projectId, userId, token)
        if (accessToken == token) refresh()
    }

    private suspend fun reloadOrganization(organization: Organization, token: String): Organization {
        val reloaded = repository.loadOrganization(organization.id, token)
        if (accessToken == token) {
            updateOrganizations { list -> list.map { if (it.id == reloaded.id) reloaded else it } }
        }
        return reloaded
    }

    private fun updateOrganizations(transform: (List<Organization>) -> List<Organization>) {
        fun Dashboard.updated() = copy(organizations = transform(organizations).sortedBy { it.name.lowercase() })
        mutableState.value = when (val current = mutableState.value) {
            is AppState.Ready -> AppState.Ready(current.dashboard.updated())
            is AppState.Loading -> current.copy(previousDashboard = current.previousDashboard?.updated())
            is AppState.Failed -> current.copy(previousDashboard = current.previousDashboard?.updated())
            AppState.SignedOut -> AppState.SignedOut
        }
    }

    suspend fun updateAccountProfile(userId: String, username: String, bio: String) {
        val token = accessToken ?: error("Sign in before updating your profile.")
        val normalizedUsername = username.trim()
        require(normalizedUsername.isNotEmpty()) { "Username cannot be empty." }
        val normalizedBio = bio.trim()

        repository.updateAccountProfile(
            userId = userId,
            update = AccountProfileUpdate(username = normalizedUsername, bio = normalizedBio),
            token = token,
        )
        if (accessToken != token) return

        mutableState.value = when (val current = mutableState.value) {
            is AppState.Ready -> AppState.Ready(current.dashboard.withUpdatedAccount(normalizedUsername, normalizedBio))
            is AppState.Loading -> current.copy(
                previousDashboard = current.previousDashboard?.withUpdatedAccount(normalizedUsername, normalizedBio),
            )
            is AppState.Failed -> current.copy(
                previousDashboard = current.previousDashboard?.withUpdatedAccount(normalizedUsername, normalizedBio),
            )
            AppState.SignedOut -> AppState.SignedOut
        }
    }

    suspend fun changeUserAvatar(userId: String, file: ProjectFileUpload) {
        require(file.bytes.size <= ProjectUploadLimits.USER_AVATAR_BYTES) {
            "Avatar images must be 2 MiB or smaller."
        }
        val token = requireToken("updating your avatar")
        repository.changeUserAvatar(userId, file, token)
        if (accessToken != token) return
        // Refresh account so avatar_url points at the new CDN asset.
        val account = repository.loadCurrentAccount(token)
        mutableState.value = when (val current = mutableState.value) {
            is AppState.Ready -> AppState.Ready(current.dashboard.copy(account = account))
            is AppState.Loading -> current.copy(
                previousDashboard = current.previousDashboard?.copy(account = account),
            )
            is AppState.Failed -> current.copy(
                previousDashboard = current.previousDashboard?.copy(account = account),
            )
            AppState.SignedOut -> AppState.SignedOut
        }
    }

    suspend fun deleteUserAvatar(userId: String) {
        val token = requireToken("removing your avatar")
        repository.deleteUserAvatar(userId, token)
        if (accessToken != token) return
        mutableState.value = when (val current = mutableState.value) {
            is AppState.Ready -> AppState.Ready(
                current.dashboard.copy(account = current.dashboard.account.copy(avatarUrl = null)),
            )
            is AppState.Loading -> current.copy(
                previousDashboard = current.previousDashboard?.let {
                    it.copy(account = it.account.copy(avatarUrl = null))
                },
            )
            is AppState.Failed -> current.copy(
                previousDashboard = current.previousDashboard?.let {
                    it.copy(account = it.account.copy(avatarUrl = null))
                },
            )
            AppState.SignedOut -> AppState.SignedOut
        }
    }

    fun signOut() {
        loadJob?.cancel()
        accessToken = null
        discardCachedAnalytics()
        mutableState.value = AppState.SignedOut
    }

    suspend fun updateProject(projectIdOrSlug: String, update: com.ryntra.shared.model.ProjectUpdate) {
        val token = accessToken ?: error("Sign in before updating a project.")
        repository.updateProject(projectIdOrSlug, update, token)
        if (accessToken != token) return

        mutableState.value = when (val current = mutableState.value) {
            is AppState.Ready -> AppState.Ready(current.dashboard.withUpdatedProject(projectIdOrSlug, update))
            is AppState.Loading -> current.copy(
                previousDashboard = current.previousDashboard?.withUpdatedProject(projectIdOrSlug, update),
            )
            is AppState.Failed -> current.copy(
                previousDashboard = current.previousDashboard?.withUpdatedProject(projectIdOrSlug, update),
            )
            AppState.SignedOut -> AppState.SignedOut
        }
    }

    suspend fun submitProjectForModeration(projectIdOrSlug: String) {
        updateProject(
            projectIdOrSlug,
            com.ryntra.shared.model.ProjectUpdate(status = "processing"),
        )
    }

    suspend fun deleteProject(projectIdOrSlug: String) {
        val token = requireToken("deleting a project")
        repository.deleteProject(projectIdOrSlug, token)
        if (accessToken != token) return

        mutableState.value = when (val current = mutableState.value) {
            is AppState.Ready -> AppState.Ready(current.dashboard.withoutProject(projectIdOrSlug))
            is AppState.Loading -> current.copy(
                previousDashboard = current.previousDashboard?.withoutProject(projectIdOrSlug),
            )
            is AppState.Failed -> current.copy(
                previousDashboard = current.previousDashboard?.withoutProject(projectIdOrSlug),
            )
            AppState.SignedOut -> AppState.SignedOut
        }
    }

    /**
     * Public catalogue search. The route needs no authentication, so a signed-out state still
     * returns results — the token is passed only to bill the request to the user's own quota.
     */
    suspend fun searchProjects(query: ProjectSearchQuery): ProjectSearchPage =
        repository.searchProjects(query, accessToken)

    suspend fun loadBrowseMetadata(): BrowseMetadata = repository.loadBrowseMetadata()

    suspend fun loadBrowseHighlights(): BrowseHighlights = repository.loadBrowseHighlights(accessToken)

    suspend fun loadProjectDisclosures(projectIdOrSlug: String): List<ProjectDisclosure> {
        val token = requireToken("loading content disclosures")
        return repository.loadProjectDisclosures(projectIdOrSlug, token)
    }

    /**
     * Sends only what the creator actually changed, then returns the disclosures as Modrinth now
     * stores them so the editor rebaselines on the server's own view rather than on the draft.
     */
    suspend fun saveProjectDisclosures(
        projectIdOrSlug: String,
        draft: ProjectDisclosureDraft,
        baseline: ProjectDisclosureDraft,
    ): List<ProjectDisclosure> {
        val issues = draft.issues()
        require(issues.isEmpty()) { "Complete every enabled disclosure before saving." }
        val token = requireToken("saving content disclosures")
        val changes = draft.changesFrom(baseline)
        if (changes.isEmpty) return baseline.entries.filter { it.enabled }
        repository.modifyProjectDisclosures(projectIdOrSlug, changes, token)
        return repository.loadProjectDisclosures(projectIdOrSlug, token)
    }

    suspend fun loadProjectCreationMetadata(): ProjectCreationMetadata = repository.loadProjectCreationMetadata()

    suspend fun createProject(request: CreateProjectRequest): Project {
        val token = requireToken("creating a project")
        val project = try {
            repository.createProject(request, token)
        } catch (error: ApiException) {
            if (error.statusCode == 401 || error.statusCode == 403) {
                throw IllegalStateException(
                    "Your Modrinth token cannot create projects. Sign in again and grant the PROJECT_CREATE permission.",
                    error,
                )
            }
            throw error
        }
        if (accessToken == token) {
            mutableState.value = when (val current = mutableState.value) {
                is AppState.Ready -> AppState.Ready(current.dashboard.copy(projects = listOf(project) + current.dashboard.projects))
                is AppState.Loading -> current.copy(previousDashboard = current.previousDashboard?.let {
                    it.copy(projects = listOf(project) + it.projects)
                })
                is AppState.Failed -> current.copy(previousDashboard = current.previousDashboard?.let {
                    it.copy(projects = listOf(project) + it.projects)
                })
                AppState.SignedOut -> AppState.SignedOut
            }
        }
        return project
    }

    suspend fun changeProjectIcon(projectIdOrSlug: String, file: ProjectFileUpload) {
        require(file.bytes.isNotEmpty()) { "Select an image to upload." }
        require(file.bytes.size <= ProjectUploadLimits.PROJECT_ICON_BYTES) {
            "Project icons must be 256 KiB or smaller."
        }
        repository.changeProjectIcon(projectIdOrSlug, file, requireToken("changing a project icon"))
    }

    suspend fun deleteProjectIcon(projectIdOrSlug: String) {
        repository.deleteProjectIcon(projectIdOrSlug, requireToken("deleting a project icon"))
    }

    suspend fun addGalleryImage(
        projectIdOrSlug: String,
        file: ProjectFileUpload,
        featured: Boolean = false,
        title: String = "Gallery image",
        description: String = "",
    ) {
        require(file.bytes.isNotEmpty()) { "Select an image to upload." }
        require(file.contentType.startsWith("image/")) { "Gallery uploads must be images." }
        require(file.bytes.size <= ProjectUploadLimits.GALLERY_IMAGE_BYTES) {
            "Gallery images must be 5 MiB or smaller."
        }
        repository.addGalleryImage(
            projectIdOrSlug,
            file,
            featured,
            title.trim(),
            description.trim(),
            requireToken("adding a gallery image"),
        )
    }

    suspend fun deleteGalleryImage(projectIdOrSlug: String, imageUrl: String) {
        repository.deleteGalleryImage(projectIdOrSlug, imageUrl, requireToken("deleting a gallery image"))
    }

    suspend fun modifyGalleryImage(
        projectIdOrSlug: String,
        imageUrl: String,
        featured: Boolean? = null,
        title: String? = null,
        description: String? = null,
        ordering: Int? = null,
    ) {
        repository.modifyGalleryImage(
            projectIdOrSlug = projectIdOrSlug,
            imageUrl = imageUrl,
            featured = featured,
            title = title,
            description = description,
            ordering = ordering,
            token = requireToken("updating a gallery image"),
        )
    }

    suspend fun setGalleryImageAsBanner(projectIdOrSlug: String, imageUrl: String) {
        modifyGalleryImage(projectIdOrSlug = projectIdOrSlug, imageUrl = imageUrl, featured = true)
    }

    suspend fun createVersion(projectId: String, request: CreateVersionRequest): ProjectVersion {
        require(request.files.sumOf { it.bytes.size.toLong() } <= ProjectUploadLimits.VERSION_FILES_BYTES) {
            "Version files must be 128 MiB or smaller in total."
        }
        return repository.createVersion(projectId, request, requireToken("creating a version"))
    }

    suspend fun updateVersion(versionId: String, update: VersionUpdate) {
        repository.updateVersion(versionId, update, requireToken("updating a version"))
    }

    suspend fun deleteVersion(versionId: String) {
        repository.deleteVersion(versionId, requireToken("deleting a version"))
    }

    suspend fun findUser(username: String): Account? = repository.findUser(username, requireToken("searching for a user"))

    /** Null when no Modrinth user has that id or username. */
    suspend fun loadUserProfile(idOrUsername: String): UserProfile? =
        repository.loadUserProfile(idOrUsername, requireToken("loading a profile"))

    suspend fun searchPeople(text: String): List<PersonResult> =
        repository.searchPeople(text, requireToken("searching for people"))

    suspend fun loadFollowedProjects(): List<Project> {
        val account = currentDashboard()?.account ?: error("Sign in before loading followed projects.")
        return repository.loadFollowedProjects(account.id, requireToken("loading followed projects"))
    }

    suspend fun followProject(projectId: String) {
        repository.followProject(projectId, requireToken("following a project"))
    }

    suspend fun unfollowProject(projectId: String) {
        repository.unfollowProject(projectId, requireToken("unfollowing a project"))
    }

    suspend fun addTeamMember(teamId: String, userId: String) {
        repository.addTeamMember(teamId, userId, requireToken("inviting a team member"))
    }

    suspend fun updateTeamMember(teamId: String, userId: String, update: ProjectMemberUpdate) {
        repository.updateTeamMember(teamId, userId, update, requireToken("updating a team member"))
    }

    suspend fun deleteTeamMember(teamId: String, userId: String) {
        repository.deleteTeamMember(teamId, userId, requireToken("removing a team member"))
    }

    suspend fun joinTeam(teamId: String) {
        repository.joinTeam(teamId, requireToken("joining a team"))
    }

    suspend fun transferTeamOwnership(teamId: String, userId: String) {
        repository.transferTeamOwnership(teamId, userId, requireToken("transferring team ownership"))
    }

    fun observe(listener: (AppState) -> Unit): Observation {
        val job = scope.launch {
            state.collect(listener)
        }
        return Observation(job)
    }

    fun close() {
        loadJob?.cancel()
        scope.cancel()
        repository.close()
    }

    private fun load(previousDashboard: Dashboard?) {
        val token = accessToken ?: return
        loadJob?.cancel()
        mutableState.value = AppState.Loading(previousDashboard)
        loadJob = scope.launch {
            mutableState.value = try {
                AppState.Ready(repository.load(token))
            } catch (error: CancellationException) {
                throw error
            } catch (error: ApiException) {
                AppState.Failed(
                    message = error.message,
                    previousDashboard = previousDashboard,
                    isAuthenticationFailure = error.statusCode == 401,
                )
            } catch (error: Exception) {
                AppState.Failed(
                    message = error.message ?: "Unable to reach Modrinth.",
                    previousDashboard = previousDashboard,
                )
            }
        }
    }

    private fun currentDashboard() = when (val current = state.value) {
        is AppState.Ready -> current.dashboard
        is AppState.Loading -> current.previousDashboard
        is AppState.Failed -> current.previousDashboard
        AppState.SignedOut -> null
    }

    private fun requireToken(action: String): String = accessToken ?: error("Sign in before $action.")

    private companion object {
        const val MAX_MODERATION_REPLY_LENGTH = 10_000
        const val LIVE_RATE_HOURS = 24

        // Long enough for Modrinth's analytics to settle, short enough to feel like one load.
        val MISSING_DATA_RETRY_DELAY = 2.seconds
    }

    private fun Dashboard.withUpdatedAccount(username: String, bio: String): Dashboard =
        copy(account = account.copy(username = username, bio = bio.ifEmpty { null }))

    private fun Dashboard.withoutProject(projectIdOrSlug: String): Dashboard =
        copy(projects = projects.filterNot { project ->
            project.id == projectIdOrSlug || project.slug == projectIdOrSlug
        })

}

internal fun Dashboard.withUpdatedProject(
    projectIdOrSlug: String,
    update: com.ryntra.shared.model.ProjectUpdate,
): Dashboard = copy(projects = projects.map { project ->
    if (project.id == projectIdOrSlug || project.slug == projectIdOrSlug) {
        project.copy(
            title = update.title ?: project.title,
            description = update.description ?: project.description,
            body = update.body ?: project.body,
            sourceUrl = update.sourceUrl?.ifBlank { null } ?: if (update.sourceUrl != null) null else project.sourceUrl,
            issuesUrl = update.issuesUrl?.ifBlank { null } ?: if (update.issuesUrl != null) null else project.issuesUrl,
            wikiUrl = update.wikiUrl?.ifBlank { null } ?: if (update.wikiUrl != null) null else project.wikiUrl,
            discordUrl = update.discordUrl?.ifBlank { null } ?: if (update.discordUrl != null) null else project.discordUrl,
            status = update.status ?: project.status,
            requestedStatus = when {
                update.requestedStatus != null -> update.requestedStatus.ifBlank { null }
                update.status != null -> null
                else -> project.requestedStatus
            },
            license = when {
                update.licenseId != null -> com.ryntra.shared.model.ProjectLicense(
                    id = update.licenseId,
                    url = update.licenseUrl?.ifBlank { null },
                )
                update.licenseUrl != null -> project.license?.copy(url = update.licenseUrl.ifBlank { null })
                else -> project.license
            },
        )
    } else {
        project
    }
})

internal fun Dashboard.withFreshProject(project: Project): Dashboard = copy(
    projects = projects.map { cached ->
        if (cached.id == project.id || cached.slug != null && cached.slug == project.slug) project else cached
    },
)

class Observation internal constructor(
    private val job: Job,
) {
    fun cancel() = job.cancel()
}
