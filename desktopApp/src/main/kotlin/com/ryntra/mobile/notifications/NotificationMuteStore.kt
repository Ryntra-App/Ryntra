package com.ryntra.mobile.notifications

import com.ryntra.mobile.preferences.RyntraFiles
import com.ryntra.shared.model.NotificationMutes
import com.ryntra.shared.model.Project
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Followed projects whose updates Ryntra does not alert about, one key per line. Read by
 * the desktop notifier as well as the app, which run in the same process.
 */
class NotificationMuteStore(private val file: File = File(RyntraFiles.dataDirectory, "muted_projects.txt")) {
    private val mutableKeys = MutableStateFlow(read())

    val mutedKeys: StateFlow<Set<String>> = mutableKeys.asStateFlow()

    fun setMuted(project: Project, isMuted: Boolean) {
        val keys = NotificationMutes.keysFor(project)
        val updated = if (isMuted) mutableKeys.value + keys else mutableKeys.value - keys
        mutableKeys.value = updated
        try {
            file.parentFile?.mkdirs()
            file.writeText(updated.joinToString("\n"))
        } catch (e: IOException) {
            // Kept for this session; the next launch starts unmuted
        }
    }

    private fun read(): Set<String> = try {
        if (file.isFile) file.readLines().map(String::trim).filter(String::isNotEmpty).toSet() else emptySet()
    } catch (e: IOException) {
        emptySet()
    }

    companion object {
        /** One store for the app and its notifier, so a mute applies to the next alert at once. */
        val shared: NotificationMuteStore by lazy { NotificationMuteStore() }
    }
}
