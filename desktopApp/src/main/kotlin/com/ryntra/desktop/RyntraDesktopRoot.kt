package com.ryntra.desktop

import com.ryntra.mobile.platform.PlatformShell
import androidx.compose.ui.platform.UriHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.ryntra.mobile.platform.DesktopInputDispatcher
import com.ryntra.mobile.platform.LocalDesktopInput
import androidx.compose.ui.platform.LocalUriHandler
import com.ryntra.mobile.AppScreenRequest
import com.ryntra.mobile.R
import com.ryntra.mobile.RyntraViewModel
import com.ryntra.mobile.notifications.NotificationText
import com.ryntra.mobile.platform.LocalSendTestNotification
import com.ryntra.mobile.platform.LocalTraySetting
import com.ryntra.mobile.platform.TraySetting
import com.ryntra.mobile.strings.stringFor
import com.ryntra.mobile.platform.DesktopOs
import com.ryntra.mobile.platform.DesktopPlatform
import com.ryntra.mobile.platform.WindowClipboard
import com.ryntra.mobile.platform.ToastHost
import com.ryntra.mobile.strings.LocalRyntraLocale
import com.ryntra.mobile.strings.RyntraStrings
import com.ryntra.mobile.ui.dashboard.DashboardScreen
import com.ryntra.mobile.ui.dashboard.desktopChromeColor
import com.ryntra.mobile.ui.login.LoginScreen
import com.ryntra.mobile.ui.theme.RyntraMotionProvider
import com.ryntra.mobile.ui.theme.RyntraTheme
import com.ryntra.mobile.ui.updates.AppUpdateAction
import com.ryntra.mobile.ui.updates.AppUpdateDialog
import com.ryntra.shared.app.AppState
import com.ryntra.shared.model.Dashboard
import dev.nucleusframework.application.NucleusDecoratedWindowScope
import dev.nucleusframework.window.WindowBackground
import dev.nucleusframework.window.WindowScaffold
import dev.nucleusframework.window.WindowAppearance
import dev.nucleusframework.window.WindowAppearanceMode
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Windows shell. Mirrors the Android RyntraApp wiring: one view model, the
 * shared theme, and the dashboard/login switch, hosted in a Nucleus
 * WindowScaffold so the title bar owns dragging and the system controls.
 * Android-only integrations (Custom Tabs, AppCompat locale switching, push
 * relay) are absent here.
 *
 * An extension on the window scope: WindowScaffold, WindowBackground and
 * WindowControls are scope members, so the shell must be called inside the
 * DecoratedWindow content lambda with the receiver intact.
 */
@Composable
fun NucleusDecoratedWindowScope.RyntraDesktopWindow(
    viewModel: RyntraViewModel,
    input: DesktopInputDispatcher,
) {

    val state by viewModel.state.collectAsState()
    val preferences by viewModel.preferences.collectAsState()
    val oauthError by viewModel.oauthError.collectAsState()
    val projectDetail by viewModel.projectDetail.collectAsState()
    val organizationDetail by viewModel.organizationDetail.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val followed by viewModel.followed.collectAsState()
    val mutedProjectKeys by viewModel.mutedProjectKeys.collectAsState()
    val organizationManagementState by viewModel.organizationManagement.state.collectAsState()
    val requestedScreen by viewModel.requestedScreen.collectAsState()
    val profileUpdate by viewModel.profileUpdate.collectAsState()
    val projectUpdate by viewModel.projectUpdate.collectAsState()
    val projectAction by viewModel.projectAction.collectAsState()
    val moderation by viewModel.moderation.collectAsState()
    val disclosures by viewModel.disclosures.collectAsState()
    val browse by viewModel.browse.collectAsState()
    val memberSearch by viewModel.memberSearch.collectAsState()
    val analytics by viewModel.analytics.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val instantNotifications by viewModel.instantNotifications.collectAsState()
    val appUpdate by viewModel.appUpdate.collectAsState()

    val updateInstaller = remember { DesktopUpdateInstaller() }
    val updateInstallState by updateInstaller.state.collectAsState()

    LaunchedEffect(Unit) {
        updateInstaller.consumeStartupReport()?.let(DesktopPlatform::toast)
        // Ryntra lives in the tray for days, so the launch check alone could miss a release
        while (true) {
            viewModel.checkForUpdates()
            delay(UPDATE_CHECK_INTERVAL)
        }
    }
    LaunchedEffect(appUpdate?.version) {
        appUpdate?.let { updateInstaller.prepare(it.version) }
    }
    // OAuth callbacks arrive through Nucleus deep links: the installer
    // registers ryntra:// and single-instance activation forwards them here.
    LaunchedEffect(Unit) {
        DesktopDeepLinks.uriEvents.collect { uri ->
            viewModel.handleOAuthCallback(uri)
        }
    }

    val scope = rememberCoroutineScope()

    // A clicked toast brings the window back and opens what it was about.
    val notifier = remember {
        DesktopNotifier(scope = scope, onOpen = { target ->
            nucleusWindow.setMinimized(false)
            nucleusWindow.toFront()
            when (target) {
                NotificationTarget.Notifications -> viewModel.requestScreen(AppScreenRequest.Notifications)
                NotificationTarget.Wallet -> viewModel.requestScreen(AppScreenRequest.Wallet)
                is NotificationTarget.Project -> viewModel.openNotificationProject(target.projectId)
            }
        })
    }
    TrimMemoryWhenMinimized(nucleusWindow)
    // Copies made outside composition (share cards, links) go through the window's clipboard.
    WindowClipboard.Register()
    val isSignedIn = state.dashboardPresentation() != null
    LaunchedEffect(preferences.localNotificationsEnabled, isSignedIn) {
        notifier.setEnabled(preferences.localNotificationsEnabled && isSignedIn)
    }
    val sendTestNotification = {
        notifier.sendTest(
            NotificationText(
                title = stringFor(R.string.notifications_desktop_test_title),
                body = stringFor(R.string.notifications_desktop_test_body),
            ),
        )
    }

    fun openInSystemBrowser(url: String) {
        if (!PlatformShell.current.openUri(url)) DesktopPlatform.toast("Unable to open the browser.")
    }

    key(preferences.appLanguage) {
        val localeTag = remember(preferences.appLanguage) { RyntraStrings.tagFor(preferences.appLanguage) }
        RyntraStrings.activeTag = localeTag
        CompositionLocalProvider(
            LocalRyntraLocale provides localeTag,
            LocalDesktopInput provides input,
            LocalSendTestNotification provides sendTestNotification,
            LocalTraySetting provides TraySetting(
                isEnabled = preferences.closeToTray,
                onChange = viewModel::setCloseToTray,
            ),
            // Compose's default link handler goes through AWT, which Nucleus does not run.
            LocalUriHandler provides ShellUriHandler,
        ) {
            RyntraTheme(
                themeStyle = preferences.themeStyle,
                appearanceMode = preferences.appearanceMode,
            ) {
                val isDark = when (preferences.appearanceMode) {
                    com.ryntra.mobile.preferences.AppearanceMode.Dark -> true
                    com.ryntra.mobile.preferences.AppearanceMode.Light -> false
                    com.ryntra.mobile.preferences.AppearanceMode.System -> dev.nucleusframework.darkmodedetector.isSystemInDarkMode()
                }
                // The caption and the navigation pane share one chrome colour taken from
                // the app's theme, so the window reads as Material 3 or Ryntra rather
                // than as a phone screen inside a frame.
                WindowBackground(desktopChromeColor())
                WindowAppearance(
                    if (isDark) WindowAppearanceMode.Dark else WindowAppearanceMode.Light,
                )
                WindowScaffold(
                    titleBar = { DesktopTitleBar(title = "Ryntra") },
                ) { contentPadding ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(top = contentPadding.calculateTopPadding())
                            .mouseBackButton(input),
                    ) {
                        RyntraMotionProvider(reduceMotion = preferences.reduceMotion) {
                            val presentation = state.dashboardPresentation()
                            if (presentation == null) {
                                LoginScreen(
                                    isLoading = state is AppState.Loading,
                                    errorMessage = oauthError ?: (state as? AppState.Failed)?.message,
                                    onStartOAuth = {
                                        openInSystemBrowser(viewModel.startOAuth())
                                    },
                                    onSignIn = viewModel::signIn,
                                )
                            } else {
                                DashboardScreen(
                                    dashboard = presentation.dashboard,
                                    isRefreshing = presentation.isRefreshing,
                                    errorMessage = presentation.errorMessage,
                                    onRetryDashboard = viewModel::refresh,
                                    projectDetail = projectDetail,
                                    organizationDetail = organizationDetail,
                                    profileUpdate = profileUpdate,
                                    projectUpdate = projectUpdate,
                                    projectAction = projectAction,
                                    moderation = moderation,
                                    disclosures = disclosures,
                                    browse = browse,
                                    memberSearch = memberSearch,
                                    analytics = analytics,
                                    notifications = notifications,
                                    instantNotifications = instantNotifications,
                                    preferences = preferences,
                                    onProjectClick = viewModel::openProject,
                                    onNotificationProjectClick = viewModel::openNotificationProject,
                                    onCloseProject = viewModel::closeProject,
                                    onOrganizationClick = viewModel::openOrganization,
                                    onCloseOrganization = viewModel::closeOrganization,
                                    organizationManagement = viewModel.organizationManagement,
                                    organizationManagementState = organizationManagementState,
                                    onLoadLiveTotals = viewModel::loadLiveTotals,
                                    onLoadYearInReview = viewModel::loadYearInReview,
                                    userProfile = userProfile,
                                    onOpenUserProfile = { account -> viewModel.openUserProfile(account.id, account) },
                                    onCloseUserProfile = viewModel::closeUserProfile,
                                    onRetryUserProfile = viewModel::retryUserProfile,
                                    followed = followed,
                                    mutedProjectKeys = mutedProjectKeys,
                                    onLoadFollowed = viewModel::loadFollowedProjects,
                                    onUnfollowProject = viewModel::unfollowProject,
                                    onFollowProject = viewModel::followProject,
                                    onSetProjectMuted = viewModel::setProjectMuted,
                                    onLoadLiveDownloadRate = viewModel::loadLiveDownloadRate,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onChangeAvatar = viewModel::changeAvatar,
                                    onDeleteAvatar = viewModel::deleteAvatar,
                                    onUpdateProject = viewModel::updateProject,
                                    onClearProjectUpdateStatus = viewModel::clearProjectUpdateStatus,
                                    onLoadAnalytics = viewModel::loadAnalytics,
                                    onRetryAnalytics = { viewModel.loadAnalytics(it, force = true) },
                                    onRefreshWallet = viewModel::refreshWallet,
                                    requestedScreen = requestedScreen,
                                    onRequestedScreenShown = viewModel::onRequestedScreenShown,
                                    onCancelPayout = viewModel::cancelPayout,
                                    onChangeProjectIcon = viewModel::changeProjectIcon,
                                    onDeleteProjectIcon = viewModel::deleteProjectIcon,
                                    onSubmitProjectForModeration = viewModel::submitProjectForModeration,
                                    onDeleteProject = viewModel::deleteProject,
                                    onAddGalleryImage = { projectId, file, featured, title, description ->
                                        viewModel.addGalleryImage(projectId, file, featured, title, description)
                                    },
                                    onDeleteGalleryImage = viewModel::deleteGalleryImage,
                                    onSetGalleryBanner = viewModel::setGalleryImageAsBanner,
                                    onModifyGalleryImage = { projectId, url, title, description, ordering ->
                                        viewModel.modifyGalleryImage(
                                            projectId = projectId,
                                            imageUrl = url,
                                            title = title,
                                            description = description,
                                            ordering = ordering,
                                        )
                                    },
                                    onCreateVersion = viewModel::createVersion,
                                    onLoadProjectCreationMetadata = viewModel::loadProjectCreationMetadata,
                                    onCreateProject = viewModel::createProject,
                                    onUpdateVersion = viewModel::updateVersion,
                                    onDeleteVersion = viewModel::deleteVersion,
                                    onSearchMember = viewModel::searchMember,
                                    onInviteMember = viewModel::inviteMember,
                                    onUpdateMember = viewModel::updateMember,
                                    onRemoveMember = viewModel::removeMember,
                                    onJoinTeam = viewModel::joinTeam,
                                    onTransferOwnership = viewModel::transferTeamOwnership,
                                    onClearProjectActionStatus = viewModel::clearProjectActionStatus,
                                    onOpenBrowse = viewModel::openBrowse,
                                    onCloseBrowse = viewModel::closeBrowse,
                                    onBrowseTextChange = viewModel::setBrowseText,
                                    onBrowseSubmit = viewModel::submitBrowseSearch,
                                    onBrowseQueryChange = viewModel::applyBrowseQuery,
                                    onBrowseLoadMore = viewModel::loadMoreBrowseResults,
                                    onOpenSearchHit = viewModel::openSearchHit,
                                    onForgetRecentSearch = viewModel::forgetRecentSearch,
                                    onClearRecentSearches = viewModel::clearRecentSearches,
                                    onLoadProjectDisclosures = viewModel::loadProjectDisclosures,
                                    onSaveProjectDisclosures = viewModel::saveProjectDisclosures,
                                    onLoadProjectModeration = viewModel::loadProjectModeration,
                                    onSendModerationReply = viewModel::sendModerationReply,
                                    onDeleteModerationMessage = viewModel::deleteModerationMessage,
                                    onThemeStyleChange = viewModel::setThemeStyle,
                                    onAppearanceModeChange = viewModel::setAppearanceMode,
                                    onAppLanguageChange = viewModel::setAppLanguage,
                                    onShowFavoriteProjectsChange = viewModel::setShowFavoriteProjects,
                                    onShowProjectBannersChange = viewModel::setShowProjectBanners,
                                    onShowLiveDownloadsButtonChange = viewModel::setShowLiveDownloadsButton,
                                    onReduceMotionChange = viewModel::setReduceMotion,
                                    onGlassQualityChange = viewModel::setGlassQuality,
                                    onSortModeChange = viewModel::setProjectSortMode,
                                    onToggleFavoriteProject = viewModel::toggleFavoriteProject,
                                    onLocalNotificationsChange = viewModel::setLocalNotificationsEnabled,
                                    onStartInstantNotifications = viewModel::startInstantNotifications,
                                    onDisconnectInstantNotifications = viewModel::disconnectInstantNotifications,
                                    onRefreshNotifications = viewModel::refreshNotifications,
                                    onMarkNotificationsRead = viewModel::markNotificationsRead,
                                    onAcceptNotificationInvitation = viewModel::acceptNotificationInvitation,
                                    onResetAppearance = viewModel::resetAppearance,
                                    onExportPreferences = viewModel::exportPreferences,
                                    onImportPreferences = viewModel::importPreferences,
                                    onSignOut = viewModel::signOut,
                                )
                            }
                        }
                        appUpdate?.let { update ->
                            val isBusy = updateInstallState is DesktopUpdateState.Downloading ||
                                updateInstallState is DesktopUpdateState.Installing
                            AppUpdateDialog(
                                update = update,
                                action = updateInstallState.toDialogAction(),
                                onAction = {
                                    if (updateInstallState is DesktopUpdateState.Ready) {
                                        updateInstaller.install()
                                    } else {
                                        // Only Windows ships one installer; on Linux the release
                                        // page lets people pick deb, rpm or AppImage.
                                        val url = update.downloadUrl
                                            ?.takeIf { DesktopOs.current == DesktopOs.Windows }
                                            ?: update.releaseUrl
                                        // Read at the top of this function, LocalUriHandler was
                                        // still Compose's AWT default, which crashes without AWT.
                                        ShellUriHandler.openUri(url)
                                        updateInstaller.reset()
                                        viewModel.dismissAppUpdate()
                                    }
                                },
                                onDismiss = {
                                    if (!isBusy) {
                                        updateInstaller.reset()
                                        viewModel.dismissAppUpdate()
                                    }
                                },
                            )
                        }
                        ToastHost()
                    }
                }
            }
        }
    }
}

/** The back button on the side of a mouse goes where Escape does. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.mouseBackButton(input: DesktopInputDispatcher): Modifier = pointerInput(input) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press && event.button == PointerButton.Back) {
                input.dispatchBack()
            }
        }
    }
}

private data class DashboardPresentation(
    val dashboard: Dashboard,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

private fun AppState.dashboardPresentation(): DashboardPresentation? = when (this) {
    AppState.SignedOut -> null
    is AppState.Loading -> previousDashboard?.let { DashboardPresentation(it, isRefreshing = true) }
    is AppState.Ready -> DashboardPresentation(dashboard)
    is AppState.Failed -> previousDashboard?.let { DashboardPresentation(it, errorMessage = message) }
}

/** Opens links every screen hands to LocalUriHandler with the Windows shell. */
private object ShellUriHandler : UriHandler {
    override fun openUri(uri: String) {
        if (!PlatformShell.current.openUri(uri)) DesktopPlatform.toast("Unable to open the browser.")
    }
}

private fun DesktopUpdateState.toDialogAction(): AppUpdateAction = when (this) {
    DesktopUpdateState.Unavailable -> AppUpdateAction(label = "Download")
    DesktopUpdateState.Checking -> AppUpdateAction(label = "Update", enabled = false)
    is DesktopUpdateState.Ready -> AppUpdateAction(label = "Update and restart")
    is DesktopUpdateState.Downloading -> AppUpdateAction(
        label = "Update and restart",
        enabled = false,
        progress = percent / 100f,
        status = "Downloading… $percent%",
    )
    DesktopUpdateState.Installing -> AppUpdateAction(
        label = "Update and restart",
        enabled = false,
        status = "Installing, Ryntra will restart",
    )
    is DesktopUpdateState.Failed -> AppUpdateAction(label = "Download", status = message)
}

// GitHub allows 60 unauthenticated API calls an hour; a few checks a day are plenty
private val UPDATE_CHECK_INTERVAL = 3.hours
