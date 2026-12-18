package com.ryntra.desktop

import com.ryntra.mobile.notifications.NotificationMuteStore
import com.ryntra.mobile.notifications.NotificationText
import com.ryntra.mobile.notifications.creatorAlertText
import com.ryntra.mobile.notifications.notificationText
import com.ryntra.mobile.preferences.RyntraFiles
import com.ryntra.mobile.security.SecureTokenStore
import com.ryntra.mobile.strings.RyntraStrings
import com.ryntra.shared.model.ModrinthNotification
import com.ryntra.shared.model.NotificationMutes
import com.ryntra.shared.network.ApiException
import com.ryntra.shared.network.NotificationPollingClient
import dev.nucleusframework.notification.common.NotificationManager
import dev.nucleusframework.notification.common.NotificationResult
import dev.nucleusframework.notification.common.notification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The desktop side of "local background checks": while Ryntra runs, open, minimized or in
 * the tray, it asks Modrinth for new notifications and creator activity every few minutes
 * and posts a native notification for each new item.
 *
 * Mirrors the Android worker: the first check after turning this on only records what is
 * already there, so enabling it never floods the screen with old notifications.
 */
class DesktopNotifier(
    private val scope: CoroutineScope,
    private val onOpen: (NotificationTarget) -> Unit,
    private val stateFile: File = File(RyntraFiles.dataDirectory, "notification_state.json"),
) {
    private var job: Job? = null

    fun setEnabled(isEnabled: Boolean) {
        if (isEnabled == (job?.isActive == true)) return
        job?.cancel()
        job = if (isEnabled) scope.launch(Dispatchers.IO) { pollForever() } else null
    }

    /** Posts a sample toast so the user can see notifications reach them. */
    internal fun sendTest(text: NotificationText) {
        show(text, NotificationTarget.Notifications)
    }

    private suspend fun pollForever() {
        delay(FIRST_CHECK_DELAY)
        while (scope.isActive) {
            try {
                checkOnce()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // Offline or Modrinth unavailable: the next check simply tries again.
                System.err.println("Ryntra notification check failed: ${error.message}")
            }
            delay(CHECK_INTERVAL)
        }
    }

    private suspend fun checkOnce() {
        val token = SecureTokenStore().read() ?: return
        val client = NotificationPollingClient()
        try {
            val state = readState()
            val notifications = client.load(token)
            val fresh = newUnread(state, notifications)
            val creator = client.loadCreatorActivity(token, state.creatorSnapshot)
            writeState(
                NotifierState(
                    hasBaseline = true,
                    knownIds = (notifications.map(ModrinthNotification::id) + state.knownIds).distinct().takeLast(MAX_KNOWN_IDS),
                    creatorSnapshot = creator.snapshot,
                ),
            )
            val localeTag = RyntraStrings.activeTag
            fresh.take(MAX_PER_CHECK).forEach { show(notificationText(it, localeTag), NotificationTarget.Notifications) }
            creator.alerts.take(MAX_PER_CHECK).forEach { alert ->
                val target = alert.projectId?.let(NotificationTarget::Project) ?: NotificationTarget.Wallet
                show(creatorAlertText(alert, localeTag), target)
            }
        } catch (error: ApiException) {
            // A revoked or expired session stops toasts until the user signs in again.
            if (error.statusCode != 401 && error.statusCode != 403) throw error
        } finally {
            client.close()
        }
    }

    private fun newUnread(state: NotifierState, notifications: List<ModrinthNotification>): List<ModrinthNotification> {
        if (!state.hasBaseline) return emptyList()
        val known = state.knownIds.toSet()
        val muted = NotificationMuteStore.shared.mutedKeys.value
        return notifications.filter { !it.read && it.id !in known && !NotificationMutes.isMuted(it, muted) }
    }

    private fun show(text: NotificationText, target: NotificationTarget) {
        DesktopToasts.show(text.title, text.body) { onOpen(target) }
    }

    private fun readState(): NotifierState = runCatching {
        json.decodeFromString(NotifierState.serializer(), stateFile.readText())
    }.getOrDefault(NotifierState())

    private fun writeState(state: NotifierState) {
        stateFile.parentFile?.mkdirs()
        stateFile.writeText(json.encodeToString(NotifierState.serializer(), state))
    }

    private companion object {
        val FIRST_CHECK_DELAY = 20.seconds
        val CHECK_INTERVAL = 5.minutes
        const val MAX_PER_CHECK = 5
        const val MAX_KNOWN_IDS = 500
        val json = Json { ignoreUnknownKeys = true }
    }
}

/** Where a clicked toast should take the user. */
sealed interface NotificationTarget {
    data object Notifications : NotificationTarget
    data object Wallet : NotificationTarget
    data class Project(val projectId: String) : NotificationTarget
}

@Serializable
private data class NotifierState(
    val hasBaseline: Boolean = false,
    val knownIds: List<String> = emptyList(),
    val creatorSnapshot: String? = null,
)

/** Native notifications for the whole app: background checks and the one-time tray hint. */
internal object DesktopToasts {
    // Registers the app with the Windows notification platform the first time it is needed.
    private val isAvailable: Boolean by lazy {
        NotificationManager.initialize()
        NotificationManager.isAvailable()
    }

    /** True when Windows accepted the toast. */
    fun show(title: String, message: String, onActivated: () -> Unit): Boolean {
        if (!isAvailable) return false
        return notification(title = title, message = message, onActivated = onActivated).send() is NotificationResult.Success
    }
}
