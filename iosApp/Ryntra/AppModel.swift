import Foundation
import RyntraShared

@MainActor
final class AppModel: ObservableObject {
    enum ViewState {
        case signedOut
        case loading(Dashboard?)
        case ready(Dashboard)
        case failed(String, Dashboard?)
    }

    @Published private(set) var state: ViewState = .signedOut
    @Published private(set) var oauthError: String?
    @Published private(set) var isProjectSaving = false
    @Published private(set) var projectUpdateSuccess = false
    @Published private(set) var projectUpdateError: String?
    @Published private(set) var isProjectActionRunning = false
    @Published private(set) var projectActionSuccess: String?
    @Published private(set) var projectActionError: String?
    @Published private(set) var analyticsReport: AnalyticsReport?
    @Published private(set) var walletReport: WalletReport?
    @Published private(set) var analyticsRangeDays = 30
    @Published private(set) var isAnalyticsLoading = false
    /// The chart and the wallet are published as each one lands, so a single flag
    /// would switch the wallet to its empty state while it is still in flight.
    @Published private(set) var isWalletLoading = false
    @Published private(set) var analyticsError: String?
    @Published private(set) var walletError: String?
    /// The withdrawal whose cancellation is in flight; one at a time
    @Published private(set) var cancellingPayoutID: String?
    @Published private(set) var walletActionError: String?
    /// Only accounts in Modrinth's affiliate program ever get a report
    @Published private(set) var affiliateReport: AffiliateReport?
    @Published private(set) var isAffiliateLoading = false
    @Published private(set) var affiliateError: String?
    @Published private(set) var notifications: [ModrinthNotification] = []
    @Published private(set) var isNotificationsLoading = false
    @Published private(set) var notificationsError: String?
    @Published private(set) var locallyReadNotificationIDs: Set<String> = []
    @Published private(set) var hasLoadedNotifications = false
    @Published private(set) var cachedUnreadNotificationCount = UserDefaults.standard.integer(forKey: "cachedUnreadNotificationCount")
    @Published private(set) var pendingNotificationProjectReference: String?
    @Published private(set) var instantNotifications = InstantNotificationStatus()
    @Published private(set) var appUpdate: AppUpdate?
    @Published private(set) var recentSearches: [String] =
        UserDefaults.standard.stringArray(forKey: AppModel.recentSearchesKey) ?? []
    /// Followed projects whose updates Ryntra does not alert about; the background refresh
    /// reads the same defaults key.
    @Published private(set) var mutedProjectKeys: Set<String> =
        Set(UserDefaults.standard.stringArray(forKey: AppModel.mutedProjectsKey) ?? [])

    /// Recent catalogue queries. Kept in UserDefaults rather than the keychain: it is
    /// convenience data, and nothing here identifies the account.
    private static let recentSearchesKey = "recentModrinthSearches"
    static let mutedProjectsKey = "mutedProjectNotifications"

    private let controller = AppController()
    private let keychain = KeychainTokenStore()
    private let dashboardCache = DashboardCacheStore()
    private let oauthCoordinator = OAuthCoordinator()
    private let instantNotificationCoordinator = InstantNotificationCoordinator()
    private let updateClient = AppUpdateClient()
    private var observation: Observation?
    private var pendingToken: String?
    private var activeAnalyticsKey: String?
    private var notificationAccountID: String?
    private var lastUpdateCheck: Date?
    /// A release the user said "later" to; it is not offered again until the app restarts.
    private var dismissedUpdateVersion: String?
    // GitHub allows 60 unauthenticated API calls an hour; a few checks a day are plenty
    private static let updateCheckInterval: TimeInterval = 3 * 60 * 60

    var unreadNotificationCount: Int {
        if !hasLoadedNotifications { return cachedUnreadNotificationCount }
        return notifications.filter { !$0.read && !locallyReadNotificationIDs.contains($0.id) }.count
    }

    var currentAccountID: String? {
        switch state {
        case .ready(let dashboard):
            return dashboard.account.id
        case .loading(let dashboard):
            return dashboard?.account.id
        case .failed(_, let dashboard):
            return dashboard?.account.id
        case .signedOut:
            return nil
        }
    }

    init() {
        controller.yearInReviewStore = YearInReviewFileStore()
        instantNotifications.isConnected = instantNotificationCoordinator.isConnected
        if instantNotifications.isConnected {
            Task { _ = await LocalNotificationManager.shared.setEnabled(false) }
        }
        observation = controller.observe { [weak self] sharedState in
            DispatchQueue.main.async {
                self?.receive(sharedState)
            }
        }
        if let token = keychain.read() {
            pendingToken = token
            controller.signIn(token: token, cachedDashboard: dashboardCache.read())
        }
    }

    func signIn(token: String) {
        oauthError = nil
        pendingToken = token.trimmingCharacters(in: .whitespacesAndNewlines)
        dashboardCache.clear()
        controller.signIn(token: token, cachedDashboard: nil)
    }

    func startOAuth() -> URL? {
        oauthError = nil
        return oauthCoordinator.createAuthorizationURL()
    }

    func handleOAuthCallback(_ url: URL) {
        switch instantNotificationCoordinator.consumeCallback(url) {
        case .success:
            instantNotifications = InstantNotificationStatus(isConnected: true)
            Task { _ = await LocalNotificationManager.shared.setEnabled(false) }
            return
        case .failure(let message):
            instantNotifications.isLoading = false
            instantNotifications.errorMessage = message
            return
        case .ignored:
            break
        }
        switch oauthCoordinator.consumeCallback(url) {
        case .ignored:
            break
        case .success(let token):
            signIn(token: token)
        case .failure(let message):
            oauthError = message
        }
    }

    func handleOpenURL(_ url: URL) {
        if url.scheme == "ryntra", url.host == "modrinth" {
            let segments = url.pathComponents.filter { $0 != "/" }
            let projectRoutes = Set(["mod", "plugin", "datapack", "shader", "resourcepack", "project"])
            if segments.count >= 2, projectRoutes.contains(segments[0]) {
                pendingNotificationProjectReference = segments[1]
                return
            }
        }
        handleOAuthCallback(url)
    }

    func consumeNotificationProjectReference() {
        pendingNotificationProjectReference = nil
    }

    func refresh() {
        controller.refresh()
    }

    /// At launch and whenever the app comes back to the front, at most every few hours: the
    /// app usually resumes rather than starts, so the launch check alone missed releases.
    func checkForUpdates() {
        if let lastUpdateCheck, Date().timeIntervalSince(lastUpdateCheck) < Self.updateCheckInterval { return }
        lastUpdateCheck = Date()
        Task {
#if os(macOS)
            let assetExtension = "dmg"
#else
            let assetExtension = "ipa"
#endif
            guard let update = try? await updateClient.latestRelease(assetExtension: assetExtension),
                  isNewerVersion(update.version),
                  update.version != dismissedUpdateVersion else { return }
            appUpdate = update
        }
    }

    func dismissAppUpdate() {
        dismissedUpdateVersion = appUpdate?.version
        appUpdate = nil
    }

    func startInstantNotifications() async {
        guard !instantNotifications.isLoading else { return }
        instantNotifications.isLoading = true
        instantNotifications.errorMessage = nil
        do {
            let url = try await instantNotificationCoordinator.createAuthorizationURL()
            instantNotifications.isLoading = false
            ryntraOpenExternalURL(url)
        } catch {
            instantNotifications.isLoading = false
            instantNotifications.errorMessage = error.localizedDescription
        }
    }

    func disconnectInstantNotifications() async {
        guard !instantNotifications.isLoading else { return }
        instantNotifications.isLoading = true
        instantNotifications.errorMessage = nil
        do {
            try await instantNotificationCoordinator.disconnect()
            instantNotifications = InstantNotificationStatus()
        } catch {
            instantNotifications.isLoading = false
            instantNotifications.errorMessage = error.localizedDescription
        }
    }

    func updateInstantNotificationLocale() async {
        guard instantNotifications.isConnected else { return }
        await instantNotificationCoordinator.updateLocale()
    }

    func updateInstantNotificationToken(_ token: String) async {
        await instantNotificationCoordinator.updatePushToken(token)
    }

    /// The account the app is showing, including while it reloads or after a failed refresh
    private var currentDashboard: Dashboard? {
        switch state {
        case .ready(let dashboard): return dashboard
        case .loading(let dashboard), .failed(_, let dashboard): return dashboard
        case .signedOut: return nil
        }
    }

    func refreshNotifications() async {
        // A dashboard refresh in flight still has the account; skipping here left the
        // notifications screen empty whenever it was opened during one
        guard currentDashboard != nil else { return }
        guard !isNotificationsLoading else { return }
        isNotificationsLoading = true
        notificationsError = nil
        defer { isNotificationsLoading = false }
        do {
            notifications = try await controller.loadNotifications()
            let currentIDs = Set(notifications.map(\.id))
            locallyReadNotificationIDs.formIntersection(currentIDs)
            hasLoadedNotifications = true
            persistUnreadNotificationCount()
        } catch {
            notificationsError = error.localizedDescription
        }
    }

    func markNotificationRead(_ notification: ModrinthNotification) async {
        guard !notification.read && !locallyReadNotificationIDs.contains(notification.id) else { return }
        await markNotificationsRead([notification.id])
    }

    func markAllNotificationsRead() async {
        let ids = notifications
            .filter { !$0.read && !locallyReadNotificationIDs.contains($0.id) }
            .map(\.id)
        await markNotificationsRead(ids)
    }

    private func markNotificationsRead(_ ids: [String]) async {
        guard !ids.isEmpty else { return }
        locallyReadNotificationIDs.formUnion(ids)
        persistUnreadNotificationCount()
        notificationsError = nil
        do {
            try await controller.markNotificationsRead(notificationIds: ids)
        } catch {
            locallyReadNotificationIDs.subtract(ids)
            persistUnreadNotificationCount()
            notificationsError = error.localizedDescription
        }
    }

    func loadAnalytics(projects: [Project], rangeDays: Int) async {
        guard AnalyticsRange.shared.isSupported(rangeDays: Int32(rangeDays)) else { return }
        let projectIDs = projects.map(\.id)
        let requestKey = "\(rangeDays):\(projectIDs.joined(separator: ","))"
        analyticsRangeDays = rangeDays
        // A failed report is still a report; treating it as loaded meant picking the same
        // range again never retried it.
        if activeAnalyticsKey == requestKey, analyticsReport?.isCoreAvailable == true, walletReport != nil { return }
        activeAnalyticsKey = requestKey
        isAnalyticsLoading = true
        isWalletLoading = walletReport == nil
        analyticsError = nil
        if walletReport == nil { walletError = nil }
        let end = Date()
        let currentStart = Calendar(identifier: .gregorian).date(byAdding: .day, value: -rangeDays, to: end) ?? end
        let comparisonStart = Calendar(identifier: .gregorian).date(byAdding: .day, value: -(rangeDays * 2), to: end) ?? end
        let formatter = ISO8601DateFormatter()
        let slicesPerPeriod = AnalyticsResolution.shared.slicesPerPeriod(rangeDays: Int32(rangeDays))

        if projectIDs.isEmpty {
            isWalletLoading = true
            let walletResult = await fetchWalletResult()
            guard activeAnalyticsKey == requestKey else { return }
            analyticsReport = nil
            applyWalletResult(walletResult)
            isWalletLoading = false
            isAnalyticsLoading = false
            return
        }

        let query = AnalyticsQuery(
            startTime: formatter.string(from: comparisonStart),
            endTime: formatter.string(from: end),
            slices: slicesPerPeriod * 2,
            projectIds: projectIDs,
            currentStartTime: formatter.string(from: currentStart),
            currentSlices: slicesPerPeriod,
            periodDays: Int32(rangeDays)
        )
        guard walletReport == nil else {
            let analyticsResult = await fetchAnalyticsResult(query: query)
            guard activeAnalyticsKey == requestKey else { return }
            applyAnalyticsResult(analyticsResult)
            isAnalyticsLoading = false
            return
        }
        // Both requests run together, but the chart is published the moment its own
        // result lands. The payout endpoint is the slower of the two, and the chart
        // has no reason to wait behind it.
        async let walletResult = fetchWalletResult()
        let analyticsResult = await fetchAnalyticsResult(query: query)
        guard activeAnalyticsKey == requestKey else { return }
        applyAnalyticsResult(analyticsResult)
        isAnalyticsLoading = false
        let wallet = await walletResult
        guard activeAnalyticsKey == requestKey else { return }
        applyWalletResult(wallet)
        isWalletLoading = false
    }

    private func fetchAnalyticsResult(query: AnalyticsQuery) async -> Result<AnalyticsReport, Error> {
        do {
            return .success(try await controller.loadAnalytics(query: query))
        } catch {
            return .failure(error)
        }
    }

    private func fetchWalletResult() async -> Result<WalletReport, Error> {
        do {
            return .success(try await controller.loadWallet())
        } catch {
            return .failure(error)
        }
    }

    private func applyAnalyticsResult(_ result: Result<AnalyticsReport, Error>) {
        switch result {
        case .success(let report):
            analyticsReport = report
        case .failure(let error):
            analyticsError = error.localizedDescription
        }
    }

    /// Reloads only the wallet; a failed refresh keeps the last balance on screen
    func refreshWallet() async {
        Task { await loadAffiliateReport() }
        isWalletLoading = true
        walletError = nil
        applyWalletResult(await fetchWalletResult())
        isWalletLoading = false
    }

    func loadAffiliateReport() async {
        guard case .ready(let dashboard) = state, dashboard.account.isAffiliate, !isAffiliateLoading else { return }
        isAffiliateLoading = true
        affiliateError = nil
        do {
            affiliateReport = try await controller.loadAffiliateReport(rangeDays: 30)
        } catch {
            affiliateError = error.localizedDescription
        }
        isAffiliateLoading = false
    }

    func cancelPayout(id: String) async {
        guard cancellingPayoutID == nil, !id.isEmpty else { return }
        cancellingPayoutID = id
        walletActionError = nil
        do {
            try await controller.cancelPayout(payoutId: id)
            cancellingPayoutID = nil
            await refreshWallet()
        } catch {
            cancellingPayoutID = nil
            walletActionError = error.localizedDescription
        }
    }

    private func applyWalletResult(_ result: Result<WalletReport, Error>) {
        switch result {
        case .success(let wallet):
            walletReport = wallet
        case .failure(let error):
            walletError = error.localizedDescription
        }
    }

    func loadProjectDetails(project: Project) async throws -> Project {
        try await controller.loadProjectDetails(projectIdOrSlug: project.slug ?? project.id)
    }

    func loadProjectDetails(projectIdOrSlug: String) async throws -> Project {
        try await controller.loadProjectDetails(projectIdOrSlug: projectIdOrSlug)
    }

    func loadProjectVersions(project: Project) async throws -> [ProjectVersion] {
        try await controller.loadProjectVersions(projectIdOrSlug: project.slug ?? project.id)
    }

    func loadProjectDependencies(versions: [ProjectVersion]) async throws -> [ProjectDependency] {
        try await controller.loadProjectDependencies(versions: versions)
    }

    func loadModerationThread(threadID: String) async throws -> ModerationThread {
        try await controller.loadModerationThread(threadId: threadID)
    }

    func sendModerationReply(threadID: String, body: String, replyingTo: String?) async throws {
        try await controller.replyToModerationThread(threadId: threadID, body: body, replyingTo: replyingTo)
    }

    func deleteModerationMessage(messageID: String) async throws {
        try await controller.deleteModerationMessage(messageId: messageID)
    }

    func searchProjects(query: ProjectSearchQuery) async throws -> ProjectSearchPage {
        try await controller.searchProjects(query: query)
    }

    func loadBrowseMetadata() async throws -> BrowseMetadata {
        try await controller.loadBrowseMetadata()
    }

    func loadBrowseHighlights() async throws -> BrowseHighlights {
        try await controller.loadBrowseHighlights()
    }

    func rememberSearch(_ query: String) {
        storeRecentSearches(ProjectSearchHistory.shared.adding(history: recentSearches, query: query))
    }

    func forgetSearch(_ query: String) {
        storeRecentSearches(ProjectSearchHistory.shared.removing(history: recentSearches, query: query))
    }

    func clearRecentSearches() {
        storeRecentSearches([])
    }

    private func storeRecentSearches(_ queries: [String]) {
        guard queries != recentSearches else { return }
        recentSearches = queries
        UserDefaults.standard.set(queries, forKey: Self.recentSearchesKey)
    }

    func loadProjectDisclosures(project: Project) async throws -> [ProjectDisclosure] {
        try await controller.loadProjectDisclosures(projectIdOrSlug: project.slug ?? project.id)
    }

    func saveProjectDisclosures(
        project: Project,
        draft: ProjectDisclosureDraft,
        baseline: ProjectDisclosureDraft
    ) async throws -> [ProjectDisclosure] {
        try await controller.saveProjectDisclosures(
            projectIdOrSlug: project.slug ?? project.id,
            draft: draft,
            baseline: baseline
        )
    }

    func loadProjectMembers(project: Project) async throws -> [ProjectMember] {
        try await controller.loadProjectMembers(projectIdOrSlug: project.slug ?? project.id, teamId: project.team)
    }

    func loadProjectTeamRoster(project: Project) async throws -> ProjectTeamRoster {
        try await controller.loadProjectTeamRoster(project: project)
    }

    func loadOrganizationMembers(organization: Organization) async throws -> [ProjectMember] {
        let key = organization.slug.isEmpty ? organization.id : organization.slug
        return try await controller.loadOrganizationMembers(
            organizationIdOrSlug: key,
            teamId: organization.teamId
        )
    }

    func loadOrganizationProjects(organization: Organization) async throws -> [Project] {
        try await controller.loadOrganizationProjects(organizationIdOrSlug: organization.slug.isEmpty ? organization.id : organization.slug)
    }

    func loadOrganizationDetail(organization: Organization) async throws -> OrganizationDetail {
        try await controller.loadOrganizationDetail(organization: organization)
    }

    func loadLiveTotals(projectID: String?) async throws -> LiveTotals {
        try await controller.loadLiveTotals(projectId: projectID)
    }

    func loadLiveDownloadRate(projectID: String?) async throws -> Double {
        try await controller.loadLiveDownloadRate(projectId: projectID).doubleValue
    }

    /// Nil when Modrinth has no user with that id or username.
    func loadUserProfile(reference: String) async throws -> UserProfile? {
        try await controller.loadUserProfile(idOrUsername: reference)
    }

    /// People for a Browse query. A failed lookup only hides the row, so it reads as none.
    func searchPeople(text: String) async -> [PersonResult] {
        (try? await controller.searchPeople(text: text)) ?? []
    }

    func loadFollowedProjects() async throws -> [Project] {
        try await controller.loadFollowedProjects()
    }

    func followProject(_ project: Project) async throws {
        try await controller.followProject(projectId: project.id)
    }

    func unfollowProject(_ project: Project) async throws {
        try await controller.unfollowProject(projectId: project.id)
    }

    func isProjectMuted(_ project: Project) -> Bool {
        mutedProjectKeys.contains(project.id)
    }

    func setProjectMuted(_ project: Project, muted: Bool) {
        let keys = NotificationMutes.shared.keysFor(project: project)
        mutedProjectKeys = muted ? mutedProjectKeys.union(keys) : mutedProjectKeys.subtracting(keys)
        UserDefaults.standard.set(Array(mutedProjectKeys), forKey: AppModel.mutedProjectsKey)
    }

    func loadYearInReview(year: Int) async throws -> YearInReview {
        try await controller.loadYearInReview(year: Int32(year))
    }

    func loadOrganizationLimits() async throws -> OrganizationLimits {
        try await controller.loadOrganizationLimits()
    }

    func createOrganization(name: String, slug: String, summary: String) async throws -> Organization {
        try await controller.createOrganization(name: name, slug: slug, summary: summary)
    }

    /// Saves the fields, then the icon: a new `icon` replaces it, `removeIcon` clears it.
    func updateOrganization(
        _ organization: Organization,
        name: String,
        slug: String,
        summary: String,
        icon: ProjectFileUpload?,
        removeIcon: Bool
    ) async throws -> Organization {
        var updated = try await controller.updateOrganization(
            organization: organization,
            name: name,
            slug: slug,
            summary: summary
        )
        if let icon {
            updated = try await controller.changeOrganizationIcon(organization: updated, file: icon)
        } else if removeIcon, updated.iconUrl != nil {
            updated = try await controller.deleteOrganizationIcon(organization: updated)
        }
        return updated
    }

    func deleteOrganization(_ organization: Organization) async throws {
        try await controller.deleteOrganization(organization: organization)
    }

    func leaveOrganization(_ organization: Organization) async throws {
        try await controller.leaveOrganization(organization: organization)
    }

    func loadTransferableProjects() async throws -> [Project] {
        try await controller.loadTransferableProjects()
    }

    func addProjects(_ projectIDs: [String], to organization: Organization) async throws {
        try await controller.addProjectsToOrganization(organization: organization, projectIds: projectIDs)
    }

    func removeProject(_ project: Project, from organization: Organization) async throws {
        try await controller.removeProjectFromOrganization(organization: organization, projectId: project.id)
    }

    func updateProfile(userId: String, username: String, bio: String) async throws {
        try await controller.updateAccountProfile(
            userId: userId,
            username: username,
            bio: bio
        )
    }

    func changeAvatar(userID: String, file: ProjectFileUpload) async throws {
        try await controller.changeUserAvatar(userId: userID, file: file)
    }

    func deleteAvatar(userID: String) async throws {
        try await controller.deleteUserAvatar(userId: userID)
    }

    func updateProject(projectId: String, update: ProjectUpdate) async {
        projectUpdateError = nil
        isProjectSaving = true
        projectUpdateSuccess = false
        do {
            try await controller.updateProject(projectIdOrSlug: projectId, update: update)
            projectUpdateSuccess = true
        } catch {
            projectUpdateError = error.localizedDescription
        }
        isProjectSaving = false
    }

    func loadProjectCreationMetadata() async throws -> ProjectCreationMetadata {
        try await controller.loadProjectCreationMetadata()
    }

    func createProject(request: CreateProjectRequest) async throws -> Project {
        try await controller.createProject(request: request)
    }

    func clearProjectUpdateStatus() {
        projectUpdateError = nil
        projectUpdateSuccess = false
    }

    func changeProjectIcon(project: Project, file: ProjectFileUpload) async throws {
        try await performProjectAction(success: NSLocalizedString("Icon updated", comment: "Project action result")) {
            try await controller.changeProjectIcon(projectIdOrSlug: project.id, file: file)
        }
    }

    func deleteProjectIcon(project: Project) async throws {
        try await performProjectAction(success: NSLocalizedString("Icon removed", comment: "Project action result")) {
            try await controller.deleteProjectIcon(projectIdOrSlug: project.id)
        }
    }

    func submitProjectForModeration(project: Project) async throws {
        try await performProjectAction(
            success: NSLocalizedString("Project submitted for review", comment: "Project action result")
        ) {
            try await controller.submitProjectForModeration(projectIdOrSlug: project.id)
        }
    }

    func deleteProject(project: Project) async throws {
        try await performProjectAction(
            success: NSLocalizedString("Project deleted", comment: "Project action result")
        ) {
            try await controller.deleteProject(projectIdOrSlug: project.id)
        }
    }

    func addGalleryImage(
        project: Project,
        file: ProjectFileUpload,
        featured: Bool,
        title: String,
        description: String
    ) async throws {
        try await performProjectAction(success: NSLocalizedString("Gallery image added", comment: "Project action result")) {
            try await controller.addGalleryImage(
                projectIdOrSlug: project.id,
                file: file,
                featured: featured,
                title: title,
                description: description
            )
        }
    }

    func deleteGalleryImage(project: Project, imageURL: String) async throws {
        try await performProjectAction(success: NSLocalizedString("Gallery image removed", comment: "Project action result")) {
            try await controller.deleteGalleryImage(projectIdOrSlug: project.id, imageUrl: imageURL)
        }
    }

    func modifyGalleryImage(
        project: Project,
        imageURL: String,
        featured: Bool?,
        title: String?,
        description: String?,
        ordering: Int32?
    ) async throws {
        try await performProjectAction(success: NSLocalizedString("Gallery image updated", comment: "Project action result")) {
            try await controller.modifyGalleryImage(
                projectIdOrSlug: project.id,
                imageUrl: imageURL,
                featured: featured.map { KotlinBoolean(bool: $0) },
                title: title,
                description: description,
                ordering: ordering.map { KotlinInt(int: $0) }
            )
        }
    }

    func setGalleryImageAsBanner(project: Project, imageURL: String) async throws {
        try await performProjectAction(success: NSLocalizedString("Banner updated", comment: "Project action result")) {
            try await controller.setGalleryImageAsBanner(projectIdOrSlug: project.id, imageUrl: imageURL)
        }
    }

    func createVersion(project: Project, request: CreateVersionRequest) async throws {
        try await performProjectAction(success: NSLocalizedString("Version created", comment: "Project action result")) {
            _ = try await controller.createVersion(projectId: project.id, request: request)
        }
    }

    func updateVersion(versionID: String, update: VersionUpdate) async throws {
        try await performProjectAction(success: NSLocalizedString("Version updated", comment: "Project action result")) {
            try await controller.updateVersion(versionId: versionID, update: update)
        }
    }

    func deleteVersion(versionID: String) async throws {
        try await performProjectAction(success: NSLocalizedString("Version deleted", comment: "Project action result")) {
            try await controller.deleteVersion(versionId: versionID)
        }
    }

    func findUser(username: String) async throws -> Account? {
        try await controller.findUser(username: username)
    }

    func inviteMember(teamID: String, userID: String) async throws {
        try await performProjectAction(success: NSLocalizedString("Invitation sent", comment: "Project action result")) {
            try await controller.addTeamMember(teamId: teamID, userId: userID)
        }
    }

    func updateMember(teamID: String, userID: String, update: ProjectMemberUpdate) async throws {
        try await performProjectAction(success: NSLocalizedString("Member updated", comment: "Project action result")) {
            try await controller.updateTeamMember(teamId: teamID, userId: userID, update: update)
        }
    }

    func removeMember(teamID: String, userID: String) async throws {
        try await performProjectAction(success: NSLocalizedString("Member removed", comment: "Project action result")) {
            try await controller.deleteTeamMember(teamId: teamID, userId: userID)
        }
    }

    func joinTeam(teamID: String) async throws {
        try await performProjectAction(success: NSLocalizedString("Invitation accepted", comment: "Project action result")) {
            try await controller.joinTeam(teamId: teamID)
        }
    }

    func transferOwnership(teamID: String, userID: String) async throws {
        try await performProjectAction(success: NSLocalizedString("Ownership transferred", comment: "Project action result")) {
            try await controller.transferTeamOwnership(teamId: teamID, userId: userID)
        }
    }

    func clearProjectActionStatus() {
        projectActionSuccess = nil
        projectActionError = nil
    }

    func signOut() {
        pendingToken = nil
        oauthError = nil
        oauthCoordinator.clear()
        clearProjectActionStatus()
        analyticsReport = nil
        walletReport = nil
        walletError = nil
        cancellingPayoutID = nil
        walletActionError = nil
        affiliateReport = nil
        affiliateError = nil
        isAffiliateLoading = false
        analyticsError = nil
        activeAnalyticsKey = nil
        isAnalyticsLoading = false
        isWalletLoading = false
        notifications = []
        hasLoadedNotifications = false
        cachedUnreadNotificationCount = 0
        UserDefaults.standard.removeObject(forKey: "cachedUnreadNotificationCount")
        LocalNotificationManager.shared.forgetCreatorActivity()
        notificationsError = nil
        locallyReadNotificationIDs = []
        notificationAccountID = nil
        pendingNotificationProjectReference = nil
        keychain.clear()
        dashboardCache.clear()
        controller.signOut()
    }

    private func persistUnreadNotificationCount() {
        let count = notifications.filter { !$0.read && !locallyReadNotificationIDs.contains($0.id) }.count
        cachedUnreadNotificationCount = count
        UserDefaults.standard.set(count, forKey: "cachedUnreadNotificationCount")
    }

    private func isNewerVersion(_ candidate: String) -> Bool {
        func components(_ value: String) -> [Int]? {
            let parts = value.trimmingCharacters(in: CharacterSet(charactersIn: "vV")).split(separator: ".")
            guard !parts.isEmpty, parts.count <= 3 else { return nil }
            return parts.map(String.init).compactMap(Int.init)
        }
        guard let candidate = components(candidate), let current = components("3.6.0") else { return false }
        let left = candidate + Array(repeating: 0, count: max(0, 3 - candidate.count))
        let right = current + Array(repeating: 0, count: max(0, 3 - current.count))
        return zip(left, right).first { $0 != $1 }.map { $0.0 > $0.1 } ?? false
    }

    private func performProjectAction(
        success: String,
        operation: () async throws -> Void
    ) async throws {
        projectActionError = nil
        projectActionSuccess = nil
        isProjectActionRunning = true
        defer { isProjectActionRunning = false }
        do {
            try await operation()
            projectActionSuccess = success
        } catch {
            projectActionError = error.localizedDescription
            throw error
        }
    }

    private func receive(_ sharedState: AppState) {
        switch sharedState {
        case _ as AppStateSignedOut:
            state = .signedOut
        case let loading as AppStateLoading:
            state = .loading(loading.previousDashboard)
        case let ready as AppStateReady:
            if let token = pendingToken {
                keychain.write(token)
                pendingToken = nil
            }
            state = .ready(ready.dashboard)
            dashboardCache.write(ready.dashboard)
            if notificationAccountID != ready.dashboard.account.id {
                notificationAccountID = ready.dashboard.account.id
                Task { await refreshNotifications() }
            }
            // Modrinth takes seconds to answer an analytics request, so it starts as
            // soon as the dashboard is known rather than when the tab opens. The shared
            // controller joins the tab's own request to this one instead of sending two.
            let projects = ready.dashboard.projects
            let rangeDays = analyticsRangeDays
            Task { await loadAnalytics(projects: projects, rangeDays: rangeDays) }
        case let failed as AppStateFailed:
            if failed.isAuthenticationFailure {
                keychain.clear()
                dashboardCache.clear()
                pendingToken = nil
            }
            state = .failed(failed.message, failed.previousDashboard)
        default:
            state = .failed("Unsupported application state.", nil)
        }
    }

    deinit {
        observation?.cancel()
        controller.close()
    }
}

/// The last dashboard this account saw, so a relaunch opens on real content while the
/// fresh copy loads. It is a head start only: a missing or unreadable file means no cache.
/// On iOS the file stays encrypted until the first unlock, like the keychain token.
/// Finished year-in-review stories, one JSON file each under Application Support. The
/// cache is a shortcut: a file that cannot be read or written means the story is rebuilt.
private final class YearInReviewFileStore: NSObject, YearInReviewStore {
    private let directory: URL? = FileManager.default
        .urls(for: .applicationSupportDirectory, in: .userDomainMask)
        .first?
        .appendingPathComponent("year-in-review", isDirectory: true)

    func read(key: String) -> String? {
        guard let url = directory?.appendingPathComponent("\(key).json"),
              let data = try? Data(contentsOf: url) else { return nil }
        return String(decoding: data, as: UTF8.self)
    }

    func write(key: String, value: String) {
        guard let directory else { return }
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        try? Data(value.utf8).write(to: directory.appendingPathComponent("\(key).json"), options: [.atomic])
    }
}

private final class DashboardCacheStore {
    private let queue = DispatchQueue(label: "com.ryntra.dashboard-cache", qos: .utility)
    private let url: URL? = FileManager.default
        .urls(for: .applicationSupportDirectory, in: .userDomainMask)
        .first?
        .appendingPathComponent("dashboard-cache.json")

    func read() -> Dashboard? {
        guard let url, let data = try? Data(contentsOf: url) else { return nil }
        return DashboardCacheCodec.shared.decode(text: String(decoding: data, as: UTF8.self))
    }

    func write(_ dashboard: Dashboard) {
        guard let url else { return }
        let text = DashboardCacheCodec.shared.encode(dashboard: dashboard)
        queue.async {
            try? FileManager.default.createDirectory(
                at: url.deletingLastPathComponent(),
                withIntermediateDirectories: true
            )
#if os(iOS)
            let options: Data.WritingOptions = [.atomic, .completeFileProtectionUntilFirstUserAuthentication]
#else
            let options: Data.WritingOptions = [.atomic]
#endif
            try? Data(text.utf8).write(to: url, options: options)
        }
    }

    func clear() {
        guard let url else { return }
        queue.async { try? FileManager.default.removeItem(at: url) }
    }
}
