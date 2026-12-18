package com.ryntra.desktop

import com.ryntra.mobile.BuildConfig
import dev.nucleusframework.updater.NucleusUpdater
import dev.nucleusframework.updater.UpdateInfo
import dev.nucleusframework.updater.UpdateResult
import dev.nucleusframework.updater.provider.GitHubProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.logging.Level
import java.util.logging.Logger

/** Where an in-app update stands, as the update dialog shows it. */
sealed interface DesktopUpdateState {
    /** This install cannot update itself (a dev run, a release without a feed): offer the download page. */
    data object Unavailable : DesktopUpdateState

    data object Checking : DesktopUpdateState

    data class Ready(val info: UpdateInfo) : DesktopUpdateState

    /** [percent] runs from 0 to 100. */
    data class Downloading(val percent: Int) : DesktopUpdateState

    /** The installer has been started; the app is about to exit and come back on the new version. */
    data object Installing : DesktopUpdateState

    data class Failed(val message: String) : DesktopUpdateState
}

/**
 * Installs desktop updates in place through the Nucleus updater: it reads the `latest*.yml`
 * feed of the newest GitHub release, picks the artifact matching how Ryntra was installed
 * (MSI, deb, rpm or AppImage), verifies its SHA-512 and runs the installer, then restarts.
 *
 * The release notes and the "update available" decision still come from the shared
 * [com.ryntra.shared.updates.AppUpdateClient]; this only answers whether that release can be
 * installed from inside the app. When it cannot, the dialog falls back to the download page.
 */
class DesktopUpdateInstaller {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val updater = NucleusUpdater {
        // The updater reads jpackage.app-version by default, which the native image build
        // does not set; it then compares against 0.1.0 and would offer any release at all
        currentVersion = BuildConfig.VERSION_NAME
        provider = GitHubProvider(owner = "Ryntra-App", repo = "Ryntra")
    }
    private val mutableState = MutableStateFlow<DesktopUpdateState>(DesktopUpdateState.Unavailable)

    val state: StateFlow<DesktopUpdateState> = mutableState.asStateFlow()

    /** Looks for an installable artifact of [version]; anything short of one leaves [DesktopUpdateState.Unavailable]. */
    fun prepare(version: String) {
        if (mutableState.value !is DesktopUpdateState.Unavailable) return
        if (!isSupported()) return
        mutableState.value = DesktopUpdateState.Checking
        scope.launch {
            mutableState.value = when (val result = updater.checkForUpdates()) {
                is UpdateResult.Available ->
                    if (result.info.version.removePrefix("v") == version.removePrefix("v")) {
                        DesktopUpdateState.Ready(result.info)
                    } else {
                        DesktopUpdateState.Unavailable
                    }
                is UpdateResult.Error -> {
                    logger.log(Level.INFO, "No installable update feed", result.exception)
                    DesktopUpdateState.Unavailable
                }
                UpdateResult.NotAvailable -> DesktopUpdateState.Unavailable
            }
        }
    }

    /** Downloads the prepared update and hands over to its installer, which restarts Ryntra. */
    fun install() {
        val ready = mutableState.value as? DesktopUpdateState.Ready ?: return
        mutableState.value = DesktopUpdateState.Downloading(0)
        scope.launch {
            try {
                updater.downloadUpdate(ready.info).collect { progress ->
                    val file = progress.file
                    if (file == null) {
                        mutableState.value = DesktopUpdateState.Downloading(progress.percent.toInt().coerceIn(0, 100))
                    } else {
                        mutableState.value = DesktopUpdateState.Installing
                        updater.installAndRestart(file)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (@Suppress("TooGenericExceptionCaught") error: Exception) {
                logger.log(Level.WARNING, "Update download failed", error)
                mutableState.value = DesktopUpdateState.Failed(error.message ?: "The update could not be downloaded.")
            }
        }
    }

    /** Back to a fresh check, after the user dismissed a failed update. */
    fun reset() {
        if (mutableState.value is DesktopUpdateState.Failed) mutableState.value = DesktopUpdateState.Unavailable
    }

    /**
     * What the last update did, for a one-line message on the first launch after it: the new
     * version, or why the previous install failed (Linux records a failed deb/rpm install).
     */
    fun consumeStartupReport(): String? {
        val failure = runCatching { updater.consumeInstallFailure() }.getOrNull()
        if (failure != null) {
            logger.warning("Update install failed (exit ${failure.exitCode}): ${failure.output}")
            return "The update${failure.version?.let { " to $it" }.orEmpty()} was not installed"
        }
        val event = runCatching { updater.consumeUpdateEvent() }.getOrNull() ?: return null
        return "Updated to Ryntra ${event.newVersion}"
    }

    private fun isSupported(): Boolean = runCatching { updater.isUpdateSupported() }.getOrDefault(false)

    private companion object {
        val logger: Logger = Logger.getLogger(DesktopUpdateInstaller::class.java.name)
    }
}
