package com.ryntra.mobile.ui.dashboard.account

import androidx.compose.foundation.layout.fillMaxSize
import com.ryntra.mobile.ui.components.DesktopScrollPage
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.PlatformContext
import com.ryntra.mobile.BuildConfig
import com.ryntra.mobile.R
import com.ryntra.mobile.ProfileUpdateState
import com.ryntra.mobile.InstantNotificationState
import com.ryntra.mobile.platform.DesktopPlatform
import com.ryntra.mobile.preferences.AppLanguage
import com.ryntra.mobile.preferences.GlassQuality
import com.ryntra.mobile.preferences.AppearanceMode
import com.ryntra.mobile.preferences.RyntraPreferences
import com.ryntra.mobile.preferences.ThemeStyle
import com.ryntra.mobile.ui.components.RyntraSectionLabel
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Account
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AccountScreen(
    account: Account,
    projectCount: Int,
    organizationCount: Int,
    profileUpdate: ProfileUpdateState,
    preferences: RyntraPreferences,
    instantNotifications: InstantNotificationState,
    onUpdateProfile: (String, String, String) -> Unit,
    onChangeAvatar: (String, com.ryntra.shared.model.ProjectFileUpload) -> Unit = { _, _ -> },
    onDeleteAvatar: (String) -> Unit = {},
    onThemeStyleChange: (ThemeStyle) -> Unit,
    onAppearanceModeChange: (AppearanceMode) -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onShowFavoriteProjectsChange: (Boolean) -> Unit,
    onShowProjectBannersChange: (Boolean) -> Unit,
    onShowLiveDownloadsButtonChange: (Boolean) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onGlassQualityChange: (GlassQuality) -> Unit,
    onLocalNotificationsChange: (Boolean) -> Unit,
    onStartInstantNotifications: () -> Unit,
    onDisconnectInstantNotifications: () -> Unit,
    onResetAppearance: () -> Unit,
    onExportPreferences: () -> String,
    onImportPreferences: (String) -> Result<Unit>,
    onSignOut: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val motion = RyntraDesign.motion
    var isEditorVisible by rememberSaveable { mutableStateOf(false) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf("") }
    val settingsExported = stringResource(R.string.settings_exported)
    val settingsExportFailed = stringResource(R.string.settings_export_failed)
    val settingsImported = stringResource(R.string.settings_imported)
    val settingsImportFailed = stringResource(R.string.settings_import_failed)
    val accountIdCopied = stringResource(R.string.settings_account_id_copied)
    val appearanceReset = stringResource(R.string.settings_appearance_reset)
    val imageCacheCleared = stringResource(R.string.settings_image_cache_cleared)
    val notificationPermissionDenied = stringResource(R.string.notifications_permission_denied)
    val supportAddressCopied = stringResource(R.string.support_address_copied)
    val authorUrl = stringResource(R.string.settings_author_url)

    fun showNotice(message: String) {
        notice = message
    }

    // Desktop file pickers replace the Android activity-result launchers.
    fun exportPreferencesFile() {
        scope.launch {
            val file = DesktopPlatform.pickSaveLocation(
                title = "Export preferences",
                suggestedName = "ryntra-settings-${account.username}.json",
            ) ?: return@launch
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    file.bufferedWriter().use { writer ->
                        writer.write(pendingExport)
                    }
                }
            }
            showNotice(if (result.isSuccess) settingsExported else settingsExportFailed)
        }
    }

    fun importPreferencesFile() {
        scope.launch {
            val files = DesktopPlatform.pickFiles(
                title = "Import preferences",
                extensions = listOf("json"),
                description = "JSON files",
            )
            if (files.isEmpty()) return@launch
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    files.first().readText()
                }.fold(
                    onSuccess = onImportPreferences,
                    onFailure = { Result.failure(it) },
                )
            }
            showNotice(if (result.isSuccess) settingsImported else settingsImportFailed)
        }
    }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2_200)
            notice = null
        }
    }

    val pageListState = rememberLazyListState()
    DesktopScrollPage(pageListState) {
        LazyColumn(
            state = pageListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = RyntraDesign.pageGutter, top = 12.dp, end = RyntraDesign.pageGutter, bottom = 48.dp),
        ) {
            item(key = "profile-header", contentType = "profile-header") {
                ProfileHeader(
                    account = account,
                    isEditing = isEditorVisible,
                    isAvatarBusy = profileUpdate.isSaving,
                    onEditClick = { isEditorVisible = !isEditorVisible },
                    onChangeAvatar = { onChangeAvatar(account.id, it) },
                    onDeleteAvatar = { onDeleteAvatar(account.id) },
                    onAvatarError = { showNotice(it) },
                )
                AnimatedVisibility(
                    visible = isEditorVisible,
                    enter = profileEditorEnter(),
                    exit = profileEditorExit(),
                ) {
                    ProfileEditor(
                        account = account,
                        updateState = profileUpdate,
                        onUpdateProfile = onUpdateProfile,
                    )
                }
            }
            item(key = "profile-notice", contentType = "notice") {
                AnimatedVisibility(
                    visible = notice != null,
                    enter = fadeIn(tween(motion.duration(160))) +
                        slideInVertically(tween(motion.duration(160))) { -it / 4 },
                    exit = fadeOut(tween(motion.duration(120))) +
                        slideOutVertically(tween(motion.duration(120))) { -it / 4 },
                ) {
                    SettingsNotice(notice.orEmpty())
                }
            }
            item(key = "profile-workspace", contentType = "metrics") {
                Column(modifier = Modifier.padding(top = 28.dp)) {
                    RyntraSectionLabel(stringResource(R.string.profile_workspace), modifier = Modifier.padding(start = 4.dp, bottom = 9.dp))
                    WorkspaceMetrics(projectCount, organizationCount)
                }
            }
            item(key = "profile-account-tools", contentType = "settings-group") {
                AccountLinksSection(
                    account = account,
                    onOpenUrl = uriHandler::openUri,
                    onCopyAccountId = {
                        DesktopPlatform.copyToClipboard(account.id)
                        showNotice(accountIdCopied)
                    },
                    modifier = Modifier.padding(top = 26.dp),
                )
            }
            item(key = "profile-appearance", contentType = "settings-group") {
                AppearanceSettingsSection(
                    preferences = preferences,
                    onThemeStyleChange = onThemeStyleChange,
                    onAppearanceModeChange = onAppearanceModeChange,
                    onAppLanguageChange = onAppLanguageChange,
                    onShowFavoriteProjectsChange = onShowFavoriteProjectsChange,
                    onShowProjectBannersChange = onShowProjectBannersChange,
                    onShowLiveDownloadsButtonChange = onShowLiveDownloadsButtonChange,
                    onReduceMotionChange = onReduceMotionChange,
                    onGlassQualityChange = onGlassQualityChange,
                    onResetAppearance = {
                        onResetAppearance()
                        showNotice(appearanceReset)
                    },
                    modifier = Modifier.padding(top = 26.dp),
                )
            }
            item(key = "profile-notifications", contentType = "settings-group") {
                NotificationSettingsSection(
                    isEnabled = preferences.localNotificationsEnabled,
                    instantState = instantNotifications,
                    onEnabledChange = { isEnabled ->
                        // Desktop has no POST_NOTIFICATIONS permission gate.
                        onLocalNotificationsChange(isEnabled)
                    },
                    onInstantAction = {
                        if (instantNotifications.isConnected) {
                            onDisconnectInstantNotifications()
                        } else {
                            onStartInstantNotifications()
                        }
                    },
                    modifier = Modifier.padding(top = 26.dp),
                )
            }
            item(key = "profile-local-data", contentType = "settings-group") {
                LocalDataSettingsSection(
                    onExport = {
                        pendingExport = onExportPreferences()
                        exportPreferencesFile()
                    },
                    onImport = { importPreferencesFile() },
                    onClearImageCache = {
                        scope.launch {
                            val imageLoader = SingletonImageLoader.get(PlatformContext.INSTANCE)
                            imageLoader.memoryCache?.clear()
                            withContext(Dispatchers.IO) { imageLoader.diskCache?.clear() }
                            showNotice(imageCacheCleared)
                        }
                    },
                    modifier = Modifier.padding(top = 26.dp),
                )
            }
            item(key = "profile-support", contentType = "settings-group") {
                SupportAuthorSection(
                    onOpenDonationAlerts = { uriHandler.openUri(SupportDetails.DONATION_ALERTS_URL) },
                    onCopyTrc20 = {
                        DesktopPlatform.copyToClipboard(SupportDetails.USDT_TRC20)
                        showNotice(supportAddressCopied)
                    },
                    onCopyTon = {
                        DesktopPlatform.copyToClipboard(SupportDetails.TON_USDT)
                        showNotice(supportAddressCopied)
                    },
                    modifier = Modifier.padding(top = 26.dp),
                )
            }
            item(key = "profile-about", contentType = "settings-group") {
                AboutSettingsSection(
                    appVersion = BuildConfig.VERSION_NAME,
                    onOpenReleases = { uriHandler.openUri("https://github.com/Ryntra-App/Ryntra/releases") },
                    onOpenDiscord = { uriHandler.openUri(SupportDetails.DISCORD_COMMUNITY_URL) },
                    onOpenAuthor = { uriHandler.openUri(authorUrl) },
                    onSignOut = onSignOut,
                    modifier = Modifier.padding(top = 26.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsNotice(message: String) {
    val isPlatformNative = RyntraDesign.isPlatformNative
    val shape = RyntraDesign.contentShape
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
            .then(
                if (isPlatformNative) {
                    Modifier.background(MaterialTheme.colorScheme.secondaryContainer, shape)
                } else {
                    Modifier
                        .background(RyntraDesign.colors.accent.copy(alpha = 0.10f), shape)
                        .border(0.75.dp, RyntraDesign.colors.accent.copy(alpha = 0.24f), shape)
                },
            )
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = message,
            color = if (isPlatformNative) MaterialTheme.colorScheme.onSecondaryContainer else RyntraDesign.colors.labelPrimary,
            style = if (isPlatformNative) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
