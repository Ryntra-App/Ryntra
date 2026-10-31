package com.ryntra.mobile.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.ryntra.mobile.R

internal object NotificationChannels {
    const val MODRINTH_UPDATES = "modrinth_updates"

    // Its own channel so payouts and milestones can be muted without muting Modrinth.
    const val CREATOR_ACTIVITY = "creator_activity"

    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                MODRINTH_UPDATES,
                context.getString(R.string.notifications_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notifications_channel_description)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CREATOR_ACTIVITY,
                context.getString(R.string.creator_alert_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.creator_alert_channel_description)
            },
        )
    }
}
