package com.ryntra.mobile.ui.dashboard

import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.rememberCoroutineScope
import com.ryntra.mobile.AppScreenRequest
import androidx.annotation.StringRes
import com.ryntra.mobile.FollowedProjectsState
import com.ryntra.mobile.UserProfileState
import com.ryntra.mobile.platform.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import com.ryntra.mobile.platform.DesktopShortcut
import com.ryntra.mobile.platform.KeyboardShortcut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import com.ryntra.mobile.ui.components.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import com.ryntra.mobile.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.preferredFrameRate
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.ChartNoAxesColumnIncreasing
import com.composables.icons.lucide.LayoutGrid
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Package
import com.composables.icons.lucide.UsersRound
import com.composables.icons.lucide.Wallet
import com.ryntra.mobile.OrganizationDetailState
import com.ryntra.mobile.OrganizationManagementModel
import com.ryntra.mobile.OrganizationManagementState
import com.ryntra.mobile.R
import com.ryntra.mobile.MemberSearchState
import com.ryntra.mobile.AnalyticsState
import com.ryntra.mobile.ProfileUpdateState
import com.ryntra.mobile.NotificationState
import com.ryntra.mobile.InstantNotificationState
import com.ryntra.mobile.ProjectActionState
import com.ryntra.mobile.BrowseState
import com.ryntra.mobile.ProjectDisclosuresState
import com.ryntra.mobile.ProjectModerationState
import com.ryntra.mobile.ProjectDetailState
import com.ryntra.mobile.preferences.AppLanguage
import com.ryntra.mobile.preferences.GlassQuality
import com.ryntra.mobile.preferences.AppearanceMode
import com.ryntra.mobile.preferences.RyntraPreferences
import com.ryntra.mobile.preferences.ThemeStyle
import com.ryntra.mobile.ui.components.ryntraNavigationTransition
import com.ryntra.mobile.ui.components.ryntraTabTransition
import com.ryntra.mobile.ui.dashboard.people.FollowedProjectsScreen
import com.ryntra.mobile.ui.dashboard.people.LocalOpenUserProfile
import com.ryntra.mobile.ui.dashboard.people.UserProfileScreen
import com.ryntra.mobile.ui.theme.LocalPageGutter
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.mobile.ui.dashboard.account.AccountScreen
import com.ryntra.mobile.ui.dashboard.browse.BrowseScreen
import com.ryntra.mobile.ui.dashboard.notifications.NotificationsScreen
import com.ryntra.mobile.ui.dashboard.wallet.WalletAffiliateState
import com.ryntra.mobile.ui.dashboard.wallet.WalletScreen
import com.ryntra.mobile.ui.dashboard.analytics.AnalyticsScreen
import com.ryntra.mobile.ui.dashboard.organizations.OrganizationDetailScreen
import com.ryntra.mobile.ui.dashboard.organizations.OrganizationsScreen
import com.ryntra.mobile.ui.dashboard.live.LiveDownloadsScreen
import com.ryntra.mobile.ui.dashboard.recap.YearInReviewScreen
import com.ryntra.mobile.ui.dashboard.recap.currentRecapYear
import com.ryntra.mobile.ui.dashboard.overview.OverviewScreen
import com.ryntra.mobile.ui.dashboard.project.ProjectDetailScreen
import com.ryntra.mobile.ui.dashboard.projects.ProjectsScreen
import com.ryntra.mobile.ui.dashboard.project.create.CreateProjectDialog
import com.ryntra.shared.model.Account
import com.ryntra.shared.model.YearInReview
import com.ryntra.shared.model.Dashboard
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.LiveTotals
import com.ryntra.shared.model.ModrinthNotification
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.CreateVersionRequest
import com.ryntra.shared.model.ProjectDisclosureDraft
import com.ryntra.shared.model.ProjectSearchHit
import com.ryntra.shared.model.ProjectSearchQuery
import com.ryntra.shared.model.ProjectFileUpload
import com.ryntra.shared.model.ProjectMemberUpdate
import com.ryntra.shared.model.ProjectSortMode
import com.ryntra.shared.model.VersionUpdate
import com.ryntra.shared.model.CreateProjectRequest
import com.ryntra.shared.model.ProjectCreationMetadata
import kotlinx.coroutines.launch

private enum class DashboardDestination(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Overview(R.string.nav_dashboard, Lucide.LayoutGrid),
    Projects(R.string.nav_projects, Lucide.Package),
    Organizations(R.string.nav_teams, Lucide.UsersRound),
    Analytics(R.string.nav_analytics, Lucide.ChartNoAxesColumnIncreasing),
}

private enum class DashboardLayer {
    Tabs,
    Profile,
    UserProfile,
    Followed,
    Project,
    Organization,
    Notifications,
    Browse,
    Wallet,
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun DashboardScreen(
    dashboard: Dashboard,
    isRefreshing: Boolean = false,
    errorMessage: String? = null,
    onRetryDashboard: () -> Unit = {},
    projectDetail: ProjectDetailState? = null,
    organizationDetail: OrganizationDetailState? = null,
    onProjectClick: (Project) -> Unit = {},
    onNotificationProjectClick: (String) -> Unit = {},
    onCloseProject: () -> Unit = {},
    onOrganizationClick: (Organization) -> Unit = {},
    onCloseOrganization: () -> Unit = {},
    // Null in previews; the screens then render read-only.
    organizationManagement: OrganizationManagementModel? = null,
    organizationManagementState: OrganizationManagementState = OrganizationManagementState(),
    onLoadLiveTotals: (suspend (String?) -> LiveTotals)? = null,
    onLoadYearInReview: (suspend (Int) -> YearInReview)? = null,
    onLoadLiveDownloadRate: suspend (String?) -> Double = { 0.0 },
    profileUpdate: ProfileUpdateState = ProfileUpdateState(),
    onUpdateProfile: (String, String, String) -> Unit = { _, _, _ -> },
    onChangeAvatar: (String, ProjectFileUpload) -> Unit = { _, _ -> },
    onDeleteAvatar: (String) -> Unit = {},
    projectUpdate: com.ryntra.mobile.ProjectUpdateState = com.ryntra.mobile.ProjectUpdateState(),
    onUpdateProject: (String, com.ryntra.shared.model.ProjectUpdate) -> Unit = { _, _ -> },
    onClearProjectUpdateStatus: () -> Unit = {},
    projectAction: ProjectActionState = ProjectActionState(),
    moderation: ProjectModerationState = ProjectModerationState(),
    disclosures: ProjectDisclosuresState = ProjectDisclosuresState(),
    browse: BrowseState = BrowseState(),
    memberSearch: MemberSearchState = MemberSearchState(),
    analytics: AnalyticsState = AnalyticsState(),
    notifications: NotificationState = NotificationState(),
    instantNotifications: InstantNotificationState = InstantNotificationState(),
    preferences: RyntraPreferences = RyntraPreferences(),
    onLoadAnalytics: (Int) -> Unit = {},
    onRetryAnalytics: (Int) -> Unit = {},
    onRefreshWallet: () -> Unit = {},
    requestedScreen: AppScreenRequest? = null,
    onRequestedScreenShown: () -> Unit = {},
    onCancelPayout: (String) -> Unit = {},
    onChangeProjectIcon: (String, ProjectFileUpload) -> Unit = { _, _ -> },
    onDeleteProjectIcon: (String) -> Unit = {},
    onSubmitProjectForModeration: (String) -> Unit = {},
    onDeleteProject: (String) -> Unit = {},
    onAddGalleryImage: (String, ProjectFileUpload, Boolean, String, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteGalleryImage: (String, String) -> Unit = { _, _ -> },
    onSetGalleryBanner: (String, String) -> Unit = { _, _ -> },
    onModifyGalleryImage: (String, String, String, String, Int?) -> Unit = { _, _, _, _, _ -> },
    onCreateVersion: (String, CreateVersionRequest) -> Unit = { _, _ -> },
    onLoadProjectCreationMetadata: suspend () -> ProjectCreationMetadata = { error("Unavailable") },
    onCreateProject: suspend (CreateProjectRequest) -> Result<Project> = { Result.failure(IllegalStateException("Unavailable")) },
    onUpdateVersion: (String, VersionUpdate) -> Unit = { _, _ -> },
    onDeleteVersion: (String) -> Unit = {},
    onSearchMember: (String) -> Unit = {},
    onInviteMember: (String, String) -> Unit = { _, _ -> },
    onUpdateMember: (String, String, ProjectMemberUpdate) -> Unit = { _, _, _ -> },
    onRemoveMember: (String, String) -> Unit = { _, _ -> },
    onJoinTeam: (String) -> Unit = {},
    onTransferOwnership: (String, String) -> Unit = { _, _ -> },
    onClearProjectActionStatus: () -> Unit = {},
    onOpenBrowse: () -> Unit = {},
    onCloseBrowse: () -> Unit = {},
    onBrowseTextChange: (String) -> Unit = {},
    onBrowseSubmit: () -> Unit = {},
    onBrowseQueryChange: (ProjectSearchQuery) -> Unit = {},
    onBrowseLoadMore: () -> Unit = {},
    onOpenSearchHit: (ProjectSearchHit) -> Unit = {},
    onForgetRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onLoadProjectDisclosures: (String, Boolean) -> Unit = { _, _ -> },
    onSaveProjectDisclosures: (String, ProjectDisclosureDraft) -> Unit = { _, _ -> },
    onLoadProjectModeration: (String, Boolean) -> Unit = { _, _ -> },
    onSendModerationReply: (String, String, String?) -> Unit = { _, _, _ -> },
    onDeleteModerationMessage: (String, String) -> Unit = { _, _ -> },
    onThemeStyleChange: (ThemeStyle) -> Unit = {},
    onAppearanceModeChange: (AppearanceMode) -> Unit = {},
    onAppLanguageChange: (AppLanguage) -> Unit = {},
    onShowFavoriteProjectsChange: (Boolean) -> Unit = {},
    onShowProjectBannersChange: (Boolean) -> Unit = {},
    onShowLiveDownloadsButtonChange: (Boolean) -> Unit = {},
    userProfile: UserProfileState? = null,
    onOpenUserProfile: (Account) -> Unit = {},
    onCloseUserProfile: () -> Unit = {},
    onRetryUserProfile: () -> Unit = {},
    followed: FollowedProjectsState = FollowedProjectsState(),
    mutedProjectKeys: Set<String> = emptySet(),
    onLoadFollowed: () -> Unit = {},
    onUnfollowProject: (Project) -> Unit = {},
    onFollowProject: (Project) -> Unit = {},
    onSetProjectMuted: (Project, Boolean) -> Unit = { _, _ -> },
    onReduceMotionChange: (Boolean) -> Unit = {},
    onGlassQualityChange: (GlassQuality) -> Unit = {},
    onSortModeChange: (ProjectSortMode) -> Unit = {},
    onToggleFavoriteProject: (String) -> Unit = {},
    onLocalNotificationsChange: (Boolean) -> Unit = {},
    onStartInstantNotifications: () -> Unit = {},
    onDisconnectInstantNotifications: () -> Unit = {},
    onRefreshNotifications: () -> Unit = {},
    onMarkNotificationsRead: (List<String>) -> Unit = {},
    onAcceptNotificationInvitation: (ModrinthNotification) -> Unit = {},
    onResetAppearance: () -> Unit = {},
    onExportPreferences: (String) -> String = { "" },
    onImportPreferences: (String) -> Result<Unit> = { Result.failure(IllegalArgumentException("Import unavailable.")) },
    onSignOut: () -> Unit,
) {
    var destination by rememberSaveable { mutableStateOf(DashboardDestination.Overview) }
    var isProfileVisible by rememberSaveable { mutableStateOf(false) }
    var isNotificationsVisible by rememberSaveable { mutableStateOf(false) }
    var isBrowseVisible by rememberSaveable { mutableStateOf(false) }
    var isWalletVisible by rememberSaveable { mutableStateOf(false) }
    var isCreatingProject by rememberSaveable { mutableStateOf(false) }
    var isLiveCounterOpen by rememberSaveable { mutableStateOf(false) }
    var isFollowedVisible by rememberSaveable { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    var openRecapYear by rememberSaveable { mutableStateOf<Int?>(null) }
    val recapYear = remember { currentRecapYear() }.takeIf { onLoadYearInReview != null && dashboard.projects.isNotEmpty() }
    val snackbarHostState = remember { SnackbarHostState() }
    var retainedProjectDetail by remember { mutableStateOf<ProjectDetailState?>(null) }
    var retainedOrganizationDetail by remember { mutableStateOf<OrganizationDetailState?>(null) }
    var hasUnsavedProjectChanges by remember { mutableStateOf(false) }
    var isConfirmingProjectClose by remember { mutableStateOf(false) }
    // Where the pane was asked to go while a project with unsaved edits was open; it runs
    // once the user agrees to discard them.
    var pendingNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    val searchFocus = remember { FocusRequester() }
    val tabStateHolder = rememberSaveableStateHolder()
    val colors = RyntraDesign.colors
    // Read outside the transition lambdas below, which are not composable scopes.
    val slideSpec = RyntraDesign.spatialSpec<IntOffset>()
    val scaleSpec = RyntraDesign.spatialSpec<Float>()
    val fadeSpec = RyntraDesign.effectsSpec<Float>()
    val isReducedMotion = RyntraDesign.motion.isReduced
    // Screens inside a transition must be opaque: they are laid over each other while they
    // move, and transparent ones showed the old screen through the new one. Material's
    // fade-through clears the old screen first, so only the Ryntra style needs this.
    val screenBackdrop = if (RyntraDesign.isPlatformNative) Modifier else Modifier.background(RyntraDesign.colors.background)
    val retryLabel = stringResource(R.string.common_retry)
    val undoLabel = stringResource(R.string.common_undo)
    val unfollowedMessage = stringResource(R.string.followed_unfollowed)
    val isPlatformNative = RyntraDesign.isPlatformNative
    // A profile opened from a team roster sits above that project; a project opened from a
    // profile sits above the profile. Whichever came last is the one shown and closed first.
    val isUserProfileOnTop = userProfile != null &&
        (userProfile.isAboveDetail || (projectDetail == null && organizationDetail == null))
    val detailTitle = when {
        isUserProfileOnTop -> userProfile?.account?.username ?: userProfile?.reference
        else -> projectDetail?.project?.title ?: organizationDetail?.organization?.name
    }
    val isDetailVisible = isProfileVisible || isNotificationsVisible || isBrowseVisible || isWalletVisible ||
        projectDetail != null || organizationDetail != null || userProfile != null || isFollowedVisible
    val contentLayer = when {
        isUserProfileOnTop -> DashboardLayer.UserProfile
        projectDetail != null -> DashboardLayer.Project
        organizationDetail != null -> DashboardLayer.Organization
        isFollowedVisible -> DashboardLayer.Followed
        isProfileVisible -> DashboardLayer.Profile
        isNotificationsVisible -> DashboardLayer.Notifications
        isBrowseVisible -> DashboardLayer.Browse
        isWalletVisible -> DashboardLayer.Wallet
        else -> DashboardLayer.Tabs
    }
    val shownRecapYear = openRecapYear
    if (shownRecapYear != null && onLoadYearInReview != null) {
        YearInReviewScreen(
            year = shownRecapYear,
            load = onLoadYearInReview,
            onClose = { openRecapYear = null },
        )
    }
    if (isLiveCounterOpen && onLoadLiveTotals != null) {
        LiveDownloadsScreen(
            projects = dashboard.projects,
            loadTotals = onLoadLiveTotals,
            loadRate = onLoadLiveDownloadRate,
            onClose = { isLiveCounterOpen = false },
        )
    }
    val requestCloseProject = {
        if (hasUnsavedProjectChanges) {
            isConfirmingProjectClose = true
        } else {
            onCloseProject()
        }
    }

    // A widget tap names a screen; it opens over whatever tab was last shown.
    LaunchedEffect(requestedScreen) {
        val screen = requestedScreen ?: return@LaunchedEffect
        isProfileVisible = false
        isBrowseVisible = false
        isNotificationsVisible = false
        isWalletVisible = false
        when (screen) {
            AppScreenRequest.Wallet -> {
                isWalletVisible = true
                onRefreshWallet()
            }
            AppScreenRequest.Analytics -> destination = DashboardDestination.Analytics
            AppScreenRequest.Notifications -> {
                isNotificationsVisible = true
                onRefreshNotifications()
            }
        }
        onRequestedScreenShown()
    }

    LaunchedEffect(projectDetail?.project?.id) {
        hasUnsavedProjectChanges = false
        isConfirmingProjectClose = false
    }

    LaunchedEffect(projectDetail) {
        projectDetail?.let { retainedProjectDetail = it }
    }
    LaunchedEffect(organizationDetail) {
        organizationDetail?.let { retainedOrganizationDetail = it }
    }

    LaunchedEffect(errorMessage) {
        val message = errorMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = retryLabel,
            withDismissAction = true,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onRetryDashboard()
        }
    }

    val destinations = DashboardDestination.entries
    val destinationLabels = destinations.map { stringResource(it.labelRes) }
    // Shows one pushed screen (or none, for the tab roots). Leaving the browser drops its
    // query, as the phone's back button does.
    fun showLayer(
        profile: Boolean = false,
        notifications: Boolean = false,
        browse: Boolean = false,
        wallet: Boolean = false,
    ) {
        if (isBrowseVisible && !browse) onCloseBrowse()
        isFollowedVisible = false
        isProfileVisible = profile
        isNotificationsVisible = notifications
        isBrowseVisible = browse
        isWalletVisible = wallet
    }
    // The pane jumps between sections from anywhere, so an open project or team has to
    // close first: the detail layers sit above every other screen and would hide the
    // target. A project with unsaved edits asks before it lets go.
    fun leaveDetailThen(show: () -> Unit) {
        if (projectDetail != null && hasUnsavedProjectChanges) {
            pendingNavigation = show
            isConfirmingProjectClose = true
            return
        }
        if (projectDetail != null) onCloseProject()
        if (organizationDetail != null) onCloseOrganization()
        if (userProfile != null) onCloseUserProfile()
        show()
    }
    val selectDestination = { target: DashboardDestination ->
        leaveDetailThen {
            destination = target
            showLayer()
        }
    }
    val openBrowse = {
        if (contentLayer != DashboardLayer.Browse) {
            leaveDetailThen {
                showLayer(browse = true)
                onOpenBrowse()
            }
        }
    }
    val openNotifications = {
        leaveDetailThen {
            showLayer(notifications = true)
            onRefreshNotifications()
        }
    }
    val openWallet = {
        leaveDetailThen {
            showLayer(wallet = true)
            onRefreshWallet()
        }
    }
    val openProfile = { leaveDetailThen { showLayer(profile = true) } }
    val goBack = {
        when {
            isUserProfileOnTop -> onCloseUserProfile()
            projectDetail != null -> requestCloseProject()
            organizationDetail != null -> onCloseOrganization()
            isFollowedVisible -> isFollowedVisible = false
            isProfileVisible -> isProfileVisible = false
            isNotificationsVisible -> isNotificationsVisible = false
            isWalletVisible -> isWalletVisible = false
            isBrowseVisible -> {
                isBrowseVisible = false
                onCloseBrowse()
            }
        }
    }
    BackHandler(enabled = isDetailVisible, onBack = goBack)

    CompositionLocalProvider(LocalOpenUserProfile provides onOpenUserProfile) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val isPaneExpanded = maxWidth >= PaneCollapseWidth
    val isOnTabs = contentLayer == DashboardLayer.Tabs ||
        contentLayer == DashboardLayer.Project ||
        contentLayer == DashboardLayer.Organization
    DashboardShortcuts(
        destinations = destinations,
        onSelectDestination = selectDestination,
        onSearch = {
            openBrowse()
            if (isPaneExpanded) searchFocus.requestFocus()
        },
        onOpenProfile = openProfile,
        onRefresh = onRetryDashboard,
    )
    Row(Modifier.fillMaxSize()) {
    DesktopNavigationPane(
        isExpanded = isPaneExpanded,
        account = PaneAccount(
            username = dashboard.account.username,
            caption = stringResource(R.string.nav_profile),
            avatarUrl = dashboard.account.avatarUrl,
            avatarDescription = stringResource(R.string.nav_open_account, dashboard.account.username),
            isSelected = contentLayer == DashboardLayer.Profile,
            onClick = openProfile,
        ),
        search = PaneSearch(
            text = browse.query.text,
            placeholder = stringResource(R.string.browse_open),
            shortcutHint = "Ctrl+F",
            clearDescription = stringResource(R.string.common_clear_search),
            focusRequester = searchFocus,
            onFocus = openBrowse,
            onTextChange = { text ->
                openBrowse()
                onBrowseTextChange(text)
            },
            onSubmit = onBrowseSubmit,
        ),
        primary = destinations.mapIndexed { index, item ->
            PaneDestination(
                label = destinationLabels[index],
                icon = item.icon,
                isSelected = isOnTabs && destination == item,
                onClick = { selectDestination(item) },
            )
        },
        secondary = listOf(
            PaneDestination(
                label = stringResource(R.string.notifications_title),
                icon = Lucide.Bell,
                isSelected = contentLayer == DashboardLayer.Notifications,
                onClick = openNotifications,
                badgeCount = notifications.unreadCount,
            ),
            PaneDestination(
                label = stringResource(R.string.wallet_title),
                icon = Lucide.Wallet,
                isSelected = contentLayer == DashboardLayer.Wallet,
                onClick = openWallet,
            ),
        ),
    )
    // The page sits on its own sheet inside the window chrome, rounded at the corner
    // that meets the caption and the pane, as Windows 11 and Material 3 panes both do.
    val contentShape = RoundedCornerShape(topStart = if (isPlatformNative) 20.dp else 12.dp)
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(contentShape)
            .then(
                if (isPlatformNative) Modifier else Modifier.border(1.dp, colors.separator.copy(alpha = 0.5f), contentShape),
            ),
    ) {
    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = colors.background,
        modifier = Modifier
            .fillMaxSize()
            .preferredFrameRate(FrameRateCategory.High),
    ) { contentPadding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Wide windows keep a readable column, the way Windows Settings caps its pages,
            // instead of stretching cards across the whole monitor. The column is made of
            // side margins inside each page rather than a narrower page, so the list, its
            // scrollbar and the mouse wheel still cover the full width. The title uses the
            // same margin so its left edge lines up with the content under it.
            val pageGutter = maxOf(MinPageGutter, (maxWidth - MaxContentWidth) / 2 + MinPageGutter)
            CompositionLocalProvider(LocalPageGutter provides pageGutter) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            ) {
                DesktopPageHeader(
                    title = detailTitle ?: when {
                        isFollowedVisible -> stringResource(R.string.followed_title)
                        isProfileVisible -> stringResource(R.string.nav_profile)
                        isNotificationsVisible -> stringResource(R.string.notifications_title)
                        isBrowseVisible -> stringResource(R.string.browse_title)
                        isWalletVisible -> stringResource(R.string.wallet_title)
                        else -> destinationLabels[destination.ordinal]
                    },
                    isRefreshing = isRefreshing,
                    onBack = if (isDetailVisible) goBack else null,
                    backDescription = stringResource(R.string.nav_back),
                )
                AnimatedContent(
                    targetState = contentLayer,
                    transitionSpec = {
                        val isPush = initialState == DashboardLayer.Tabs
                        val isPop = targetState == DashboardLayer.Tabs
                        when {
                            !isPlatformNative && (isPush || isPop) ->
                                ryntraNavigationTransition(isPop = isPop, slide = slideSpec, dim = scaleSpec)
                            targetState == DashboardLayer.Tabs -> {
                                fadeIn(fadeSpec) togetherWith
                                    slideOutOfContainer(
                                        towards = androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.End,
                                        animationSpec = slideSpec,
                                    )
                            }
                            initialState == DashboardLayer.Tabs -> {
                                slideIntoContainer(
                                    towards = androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.Start,
                                    animationSpec = slideSpec,
                                ) togetherWith fadeOut(fadeSpec)
                            }
                            else -> fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec)
                        }
                    },
                    label = "Dashboard layer",
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) { layer ->
                    Box(modifier = Modifier.fillMaxSize().then(screenBackdrop)) {
                    when (layer) {
                    DashboardLayer.Project -> (projectDetail ?: retainedProjectDetail)?.let { detail ->
                        ProjectDetailScreen(
                        project = detail.project,
                        versions = detail.versions,
                        dependencies = detail.dependencies,
                        members = detail.members,
                        organizationMembers = detail.organizationMembers,
                        organizationName = detail.organizationName,
                        currentUserId = dashboard.account.id,
                        isReadOnly = detail.isReadOnly,
                        isLoading = detail.isLoading,
                        errorMessage = detail.errorMessage,
                        memberErrorMessage = detail.memberErrorMessage,
                        projectUpdate = projectUpdate,
                        onUpdateProject = onUpdateProject,
                        onClearProjectUpdateStatus = onClearProjectUpdateStatus,
                        projectAction = projectAction,
                        moderation = moderation,
                        disclosures = disclosures,
                        memberSearch = memberSearch,
                        onChangeProjectIcon = onChangeProjectIcon,
                        onDeleteProjectIcon = onDeleteProjectIcon,
                        onSubmitProjectForModeration = onSubmitProjectForModeration,
                        onDeleteProject = onDeleteProject,
                        onAddGalleryImage = onAddGalleryImage,
                        onDeleteGalleryImage = onDeleteGalleryImage,
                        onSetGalleryBanner = onSetGalleryBanner,
                        onModifyGalleryImage = onModifyGalleryImage,
                        onCreateVersion = onCreateVersion,
                        onUpdateVersion = onUpdateVersion,
                        onDeleteVersion = onDeleteVersion,
                        onSearchMember = onSearchMember,
                        onInviteMember = onInviteMember,
                        onUpdateMember = onUpdateMember,
                        onRemoveMember = onRemoveMember,
                        onJoinTeam = onJoinTeam,
                        onTransferOwnership = onTransferOwnership,
                        onClearProjectActionStatus = onClearProjectActionStatus,
                        onLoadDisclosures = onLoadProjectDisclosures,
                        onSaveDisclosures = onSaveProjectDisclosures,
                        onLoadModeration = onLoadProjectModeration,
                        onSendModerationReply = onSendModerationReply,
                        onDeleteModerationMessage = onDeleteModerationMessage,
                        loadProjectCreationMetadata = onLoadProjectCreationMetadata,
                        onUnsavedChangesChanged = { hasUnsavedProjectChanges = it },
                        onRetry = { onProjectClick(detail.project) },
                    )
                    }
                    DashboardLayer.Organization -> (organizationDetail ?: retainedOrganizationDetail)?.let { detail ->
                        OrganizationDetailScreen(
                        organization = detail.organization,
                        projects = detail.projects,
                        members = detail.members,
                        currentUserId = dashboard.account.id,
                        isLoading = detail.isLoading,
                        errorMessage = detail.errorMessage,
                        projectAction = projectAction,
                        memberSearch = memberSearch,
                        onProjectClick = onProjectClick,
                        onDeleteProject = onDeleteProject,
                        onSearchMember = onSearchMember,
                        onInviteMember = onInviteMember,
                        onUpdateMember = onUpdateMember,
                        onRemoveMember = onRemoveMember,
                        onJoinTeam = onJoinTeam,
                        onTransferOwnership = onTransferOwnership,
                        onClearProjectActionStatus = onClearProjectActionStatus,
                        onRetry = { onOrganizationClick(detail.organization) },
                        management = organizationManagementState,
                        onEditOrganization = { form ->
                            organizationManagement?.edit(
                                organization = detail.organization,
                                name = form.name,
                                slug = form.slug,
                                summary = form.summary,
                                icon = form.icon,
                                removeIcon = form.removeIcon,
                            )
                        },
                        onLoadTransferableProjects = { organizationManagement?.loadTransferableProjects() },
                        onAddProjects = { ids -> organizationManagement?.addProjects(detail.organization, ids) },
                        onRemoveProject = { id -> organizationManagement?.removeProject(detail.organization, id) },
                        onLeave = { organizationManagement?.leave(detail.organization) },
                        onDelete = { organizationManagement?.delete(detail.organization) },
                        onClearManagementStatus = { organizationManagement?.clearStatus() },
                    )
                    }
                    DashboardLayer.UserProfile -> userProfile?.let { state ->
                        UserProfileScreen(state = state, onOpenProject = onProjectClick, onRetry = onRetryUserProfile)
                    }
                    DashboardLayer.Followed -> FollowedProjectsScreen(
                        state = followed,
                        mutedKeys = mutedProjectKeys,
                        onLoad = onLoadFollowed,
                        onOpenProject = onProjectClick,
                        onUnfollow = { project ->
                            onUnfollowProject(project)
                            coroutineScope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = unfollowedMessage.format(project.title),
                                    actionLabel = undoLabel,
                                    duration = SnackbarDuration.Short,
                                )
                                if (result == SnackbarResult.ActionPerformed) onFollowProject(project)
                            }
                        },
                        onSetMuted = onSetProjectMuted,
                    )
                    DashboardLayer.Profile -> AccountScreen(
                        account = dashboard.account,
                        projectCount = dashboard.projects.size,
                        organizationCount = dashboard.organizations.size,
                        profileUpdate = profileUpdate,
                        preferences = preferences,
                        instantNotifications = instantNotifications,
                        onUpdateProfile = onUpdateProfile,
                        onChangeAvatar = onChangeAvatar,
                        onDeleteAvatar = onDeleteAvatar,
                        onThemeStyleChange = onThemeStyleChange,
                        onAppearanceModeChange = onAppearanceModeChange,
                        onAppLanguageChange = onAppLanguageChange,
                        onShowFavoriteProjectsChange = onShowFavoriteProjectsChange,
                        onShowProjectBannersChange = onShowProjectBannersChange,
                        onShowLiveDownloadsButtonChange = onShowLiveDownloadsButtonChange,
                        onReduceMotionChange = onReduceMotionChange,
                        onGlassQualityChange = onGlassQualityChange,
                        onLocalNotificationsChange = onLocalNotificationsChange,
                        onStartInstantNotifications = onStartInstantNotifications,
                        onDisconnectInstantNotifications = onDisconnectInstantNotifications,
                        onResetAppearance = onResetAppearance,
                        onExportPreferences = { onExportPreferences(dashboard.account.username) },
                        onImportPreferences = onImportPreferences,
                        onSignOut = onSignOut,
                    )
                    DashboardLayer.Browse -> BrowseScreen(
                        onOpenPerson = onOpenUserProfile,
                        onOpenFollowed = { isFollowedVisible = true },
                        state = browse,
                        onTextChange = onBrowseTextChange,
                        onSubmit = onBrowseSubmit,
                        onQueryChange = onBrowseQueryChange,
                        onLoadMore = onBrowseLoadMore,
                        onOpenHit = onOpenSearchHit,
                        onForgetRecentSearch = onForgetRecentSearch,
                        onClearRecentSearches = onClearRecentSearches,
                        showSearchField = !isPaneExpanded,
                    )
                    DashboardLayer.Notifications -> NotificationsScreen(
                        state = notifications,
                        onRefresh = onRefreshNotifications,
                        onMarkRead = onMarkNotificationsRead,
                        onAcceptInvitation = onAcceptNotificationInvitation,
                        onOpenProject = { projectReference ->
                            isNotificationsVisible = false
                            onNotificationProjectClick(projectReference)
                        },
                        onOpenFollowed = { isFollowedVisible = true },
                    )
                    DashboardLayer.Wallet -> WalletScreen(
                        report = analytics.wallet,
                        isLoading = analytics.isWalletLoading,
                        errorMessage = analytics.walletErrorMessage,
                        cancellingPayoutId = analytics.cancellingPayoutId,
                        actionErrorMessage = analytics.walletActionErrorMessage,
                        onRefresh = onRefreshWallet,
                        onCancelPayout = onCancelPayout,
                        affiliate = WalletAffiliateState(
                            report = analytics.affiliate,
                            isLoading = analytics.isAffiliateLoading,
                            errorMessage = analytics.affiliateErrorMessage,
                        ),
                    )
                    DashboardLayer.Tabs -> AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            if (!isPlatformNative) {
                                ryntraTabTransition(isReducedMotion)
                            } else {
                                // Material's fade-through: the outgoing screen clears out
                                // first, and the incoming one is lifted in on a slight scale
                                // so the swap reads as new content rather than a dissolve of
                                // two screens over each other.
                                (fadeIn(fadeSpec) + scaleIn(initialScale = 0.92f, animationSpec = scaleSpec))
                                    .togetherWith(fadeOut(fadeSpec))
                            }
                        },
                        label = "Dashboard destination",
                        modifier = Modifier.fillMaxSize(),
                    ) { targetDestination ->
                        Box(modifier = Modifier.fillMaxSize().then(screenBackdrop)) {
                        tabStateHolder.SaveableStateProvider(targetDestination) {
                            when (targetDestination) {
                            DashboardDestination.Overview -> OverviewScreen(
                                dashboard = dashboard,
                                onProjectClick = onProjectClick,
                                onOpenLiveCounter = if (onLoadLiveTotals != null && preferences.showLiveDownloadsButton) {
                                    { isLiveCounterOpen = true }
                                } else {
                                    null
                                },
                                recapYear = recapYear,
                                onOpenYearInReview = { openRecapYear = recapYear },
                            )
                            DashboardDestination.Projects -> ProjectsScreen(
                                projects = dashboard.projects,
                                projectAction = projectAction,
                                sortMode = preferences.projectSortMode,
                                favoriteProjectIds = preferences.favoriteProjectIds,
                                showFavoriteProjects = preferences.showFavoriteProjects,
                                showProjectBanners = preferences.showProjectBanners,
                                onSortModeChange = onSortModeChange,
                                onToggleFavoriteProject = onToggleFavoriteProject,
                                onProjectClick = onProjectClick,
                                onDeleteProject = onDeleteProject,
                                onClearProjectActionStatus = onClearProjectActionStatus,
                                onCreateProject = { isCreatingProject = true },
                            )
                            DashboardDestination.Organizations -> OrganizationsScreen(
                                organizations = dashboard.organizations,
                                onOrganizationClick = onOrganizationClick,
                                management = organizationManagementState,
                                onLoadLimits = { organizationManagement?.loadLimits() },
                                onCreate = { name, slug, summary -> organizationManagement?.create(name, slug, summary) },
                                onClearManagementStatus = { organizationManagement?.clearStatus() },
                            )
                            DashboardDestination.Analytics -> AnalyticsScreen(
                                dashboard = dashboard,
                                state = analytics,
                                onRangeChange = onLoadAnalytics,
                                onRetry = onRetryAnalytics,
                                onOpenWallet = {
                                    isWalletVisible = true
                                    onRefreshWallet()
                                },
                                onRetryWallet = onRefreshWallet,
                            )
                            }
                        }
                        }
                    }
                    }
                    }
                }
            }
            }
            if (isCreatingProject) {
                CreateProjectDialog(
                    loadMetadata = onLoadProjectCreationMetadata,
                    createProject = onCreateProject,
                    onDismiss = { isCreatingProject = false },
                    onCreated = { project ->
                        isCreatingProject = false
                        onProjectClick(project)
                    },
                )
            }
        }
    }
    }
    }
    }
    }

    if (isConfirmingProjectClose) {
        AlertDialog(
            onDismissRequest = {
                isConfirmingProjectClose = false
                pendingNavigation = null
            },
            title = { Text(stringResource(R.string.project_edit_discard_title)) },
            text = { Text(stringResource(R.string.project_edit_discard_message)) },
            dismissButton = {
                TextButton(
                    onClick = {
                        isConfirmingProjectClose = false
                        pendingNavigation = null
                    },
                ) {
                    Text(stringResource(R.string.project_edit_keep_editing))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        hasUnsavedProjectChanges = false
                        isConfirmingProjectClose = false
                        onCloseProject()
                        pendingNavigation?.invoke()
                        pendingNavigation = null
                    },
                ) {
                    Text(stringResource(R.string.project_edit_discard), color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

/**
 * Keyboard routes a Windows user expects: Ctrl+F for search, F5 to refresh, Ctrl+1..4 for
 * the main sections and Ctrl+comma for settings, which live on the profile screen.
 */
@Composable
private fun DashboardShortcuts(
    destinations: List<DashboardDestination>,
    onSelectDestination: (DashboardDestination) -> Unit,
    onSearch: () -> Unit,
    onOpenProfile: () -> Unit,
    onRefresh: () -> Unit,
) {
    KeyboardShortcut(DesktopShortcut(Key.F, ctrl = true), onTrigger = onSearch)
    KeyboardShortcut(DesktopShortcut(Key.F5), onTrigger = onRefresh)
    KeyboardShortcut(DesktopShortcut(Key.R, ctrl = true), onTrigger = onRefresh)
    KeyboardShortcut(DesktopShortcut(Key.Comma, ctrl = true), onTrigger = onOpenProfile)
    destinations.forEachIndexed { index, item ->
        KeyboardShortcut(DesktopShortcut(SectionKeys[index], ctrl = true)) { onSelectDestination(item) }
    }
}

private val SectionKeys = listOf(Key.One, Key.Two, Key.Three, Key.Four)
private val MaxContentWidth = 1440.dp
private val MinPageGutter = 16.dp
private val PaneCollapseWidth = 900.dp
