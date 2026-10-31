package com.ryntra.mobile.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ryntra.mobile.AppScreenRequest
import com.ryntra.mobile.MainActivity
import com.ryntra.mobile.R
import com.ryntra.mobile.preferences.AppLocale
import com.ryntra.mobile.ui.components.formatCurrency
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.shared.model.CreatorAlert
import com.ryntra.shared.model.CreatorAlertKind
import com.ryntra.shared.model.WALLET_CURRENCY
import com.ryntra.shared.network.NotificationPollingClient

/**
 * Payouts and milestones, posted from the same background check as Modrinth's own
 * notifications. Modrinth sends none for these, so the check compares what it sees with
 * the snapshot it stored last time.
 */
internal class CreatorActivityNotifier(context: Context) {
    private val context = context.applicationContext
    private val storage = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    suspend fun run(client: NotificationPollingClient, token: String, canPost: Boolean) {
        val result = client.loadCreatorActivity(token, storage.getString(KEY_SNAPSHOT, null))
        storage.edit().putString(KEY_SNAPSHOT, result.snapshot).apply()
        if (!canPost) return
        result.alerts.take(MAX_PER_RUN).forEach(::post)
    }

    fun clear() = storage.edit().clear().apply()

    private fun post(alert: CreatorAlert) {
        val localized = AppLocale.wrap(context)
        val text = localized.creatorAlertText(alert)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            val projectId = alert.projectId
            if (projectId != null) {
                putExtra(MainActivity.EXTRA_DEEP_LINK, "https://modrinth.com/project/$projectId")
            } else {
                putExtra(MainActivity.EXTRA_OPEN_SCREEN, AppScreenRequest.Wallet.name)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            alert.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, NotificationChannels.CREATOR_ACTIVITY)
            .setSmallIcon(R.drawable.ryntra_launcher_monochrome)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission can be revoked between the caller's check and this call.
        }
    }

    private companion object {
        const val FILE_NAME = "ryntra_creator_activity"
        const val KEY_SNAPSHOT = "snapshot"
        const val MAX_PER_RUN = 4
    }
}

private fun Context.creatorAlertText(alert: CreatorAlert): NotificationText {
    val project = alert.projectTitle.orEmpty()
    val milestone = formatExactCount(alert.milestone ?: 0)
    val amount = formatCurrency(alert.amount ?: 0.0, WALLET_CURRENCY)
    return when (alert.kind) {
        CreatorAlertKind.RevenueAvailable -> NotificationText(
            getString(R.string.creator_alert_revenue_title),
            getString(R.string.creator_alert_revenue_body, amount),
        )
        CreatorAlertKind.WithdrawalCompleted -> NotificationText(
            getString(R.string.creator_alert_withdrawal_done_title),
            getString(R.string.creator_alert_withdrawal_done_body, amount),
        )
        CreatorAlertKind.WithdrawalFailed -> NotificationText(
            getString(R.string.creator_alert_withdrawal_failed_title),
            getString(R.string.creator_alert_withdrawal_failed_body, amount),
        )
        CreatorAlertKind.DownloadMilestone -> NotificationText(
            getString(R.string.creator_alert_downloads_title, milestone),
            getString(R.string.creator_alert_downloads_body, project, milestone),
        )
        CreatorAlertKind.FollowerMilestone -> NotificationText(
            getString(R.string.creator_alert_followers_title, milestone),
            getString(R.string.creator_alert_followers_body, project, milestone),
        )
    }
}
