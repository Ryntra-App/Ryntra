package com.ryntra.mobile.notifications

import android.content.Context
import com.ryntra.shared.model.NotificationMutes
import com.ryntra.shared.model.Project
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Followed projects whose updates Ryntra does not alert about. Read by the background
 * worker and the push service as well as the app, so it is plain shared preferences.
 */
class NotificationMuteStore(context: Context) {
    private val storage = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    private val mutableKeys = MutableStateFlow(storage.getStringSet(KEY_MUTED, emptySet()).orEmpty().toSet())

    val mutedKeys: StateFlow<Set<String>> = mutableKeys.asStateFlow()

    fun isMuted(project: Project): Boolean = project.id in mutableKeys.value

    fun setMuted(project: Project, isMuted: Boolean) {
        val keys = NotificationMutes.keysFor(project)
        val updated = if (isMuted) mutableKeys.value + keys else mutableKeys.value - keys
        mutableKeys.value = updated
        storage.edit().putStringSet(KEY_MUTED, updated).apply()
    }

    private companion object {
        const val FILE_NAME = "notification_mutes"
        const val KEY_MUTED = "muted_projects"
    }
}
