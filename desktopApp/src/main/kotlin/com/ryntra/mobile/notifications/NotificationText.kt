package com.ryntra.mobile.notifications

import androidx.compose.runtime.Composable
import com.ryntra.mobile.R
import com.ryntra.mobile.strings.LocalRyntraLocale
import com.ryntra.mobile.strings.RyntraStrings
import com.ryntra.mobile.ui.components.formatCurrency
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.shared.model.CreatorAlert
import com.ryntra.shared.model.CreatorAlertKind
import com.ryntra.shared.model.ModrinthNotification
import com.ryntra.shared.model.ModrinthNotificationKind
import com.ryntra.shared.model.WALLET_CURRENCY

internal data class NotificationText(
    val title: String,
    val body: String,
)

/** The notifications screen's copy, in the language the composition shows. */
@Composable
internal fun notificationText(notification: ModrinthNotification): NotificationText =
    notificationText(notification, LocalRyntraLocale.current)

/**
 * Desktop port of the Android Context.getString based notification copy. Takes a locale
 * tag rather than a composition, so a toast posted from the background check reads the
 * same as the notifications screen.
 */
internal fun notificationText(notification: ModrinthNotification, localeTag: String): NotificationText {
    val string = Localizer(localeTag)
    val projectTitle = notification.projectTitle?.takeIf(String::isNotBlank)
    val versionTitle = notification.versionTitle?.takeIf(String::isNotBlank)
    return when (notification.kind) {
        ModrinthNotificationKind.ProjectUpdate -> NotificationText(
            title = string(R.string.notification_content_project_update_title),
            body = when {
                projectTitle != null && versionTitle != null ->
                    string(R.string.notification_content_project_update_version, versionTitle, projectTitle)
                projectTitle != null -> string(R.string.notification_content_project_update_project, projectTitle)
                else -> string(R.string.notification_content_project_update_generic)
            },
        )
        ModrinthNotificationKind.TeamInvite -> NotificationText(
            title = string(R.string.notification_content_team_invite_title),
            body = projectTitle?.let { string(R.string.notification_content_team_invite_project, it) }
                ?: string(R.string.notification_content_team_invite_body),
        )
        ModrinthNotificationKind.StatusChange -> NotificationText(
            title = string(R.string.notification_content_status_title),
            body = projectTitle?.let { string(R.string.notification_content_status_project, it) }
                ?: string(R.string.notification_content_status_generic),
        )
        ModrinthNotificationKind.ModeratorMessage -> NotificationText(
            title = string(R.string.notification_content_moderator_title),
            body = projectTitle?.let { string(R.string.notification_content_moderator_project, it) }
                ?: string(R.string.notification_content_moderator_generic),
        )
        ModrinthNotificationKind.Unknown -> NotificationText(
            title = notification.title.removeMarkdownEmphasis(),
            body = notification.text.removeMarkdownEmphasis(),
        )
    }
}

/** Payout and milestone copy, matching the Android creator alerts. */
internal fun creatorAlertText(alert: CreatorAlert, localeTag: String): NotificationText {
    val string = Localizer(localeTag)
    val project = alert.projectTitle.orEmpty()
    val milestone = formatExactCount(alert.milestone ?: 0)
    val amount = formatCurrency(alert.amount ?: 0.0, WALLET_CURRENCY)
    return when (alert.kind) {
        CreatorAlertKind.RevenueAvailable -> NotificationText(
            string(R.string.creator_alert_revenue_title),
            string(R.string.creator_alert_revenue_body, amount),
        )
        CreatorAlertKind.WithdrawalCompleted -> NotificationText(
            string(R.string.creator_alert_withdrawal_done_title),
            string(R.string.creator_alert_withdrawal_done_body, amount),
        )
        CreatorAlertKind.WithdrawalFailed -> NotificationText(
            string(R.string.creator_alert_withdrawal_failed_title),
            string(R.string.creator_alert_withdrawal_failed_body, amount),
        )
        CreatorAlertKind.DownloadMilestone -> NotificationText(
            string(R.string.creator_alert_downloads_title, milestone),
            string(R.string.creator_alert_downloads_body, project, milestone),
        )
        CreatorAlertKind.FollowerMilestone -> NotificationText(
            string(R.string.creator_alert_followers_title, milestone),
            string(R.string.creator_alert_followers_body, project, milestone),
        )
    }
}

/** String lookup pinned to one locale, outside any composition. */
private class Localizer(private val localeTag: String) {
    operator fun invoke(id: Int, vararg args: Any): String {
        val resolved = RyntraStrings.resolve(localeTag, id)
        return if (args.isEmpty()) resolved else String.format(resolved, *args)
    }
}

private fun String.removeMarkdownEmphasis(): String = replace("**", "").replace("__", "")
