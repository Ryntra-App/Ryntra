package com.ryntra.mobile.ui.dashboard.organizations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.LogOut
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mail
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.X
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.AlertDialog
import com.ryntra.mobile.ui.components.CircularProgressIndicator
import com.ryntra.mobile.ui.components.OutlinedTextField
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.ui.components.RyntraPrimaryButton
import com.ryntra.mobile.ui.components.RyntraSecondaryButton
import com.ryntra.mobile.ui.components.TextButton
import com.ryntra.mobile.ui.components.ryntraCard
import com.ryntra.mobile.ui.dashboard.account.SettingsGroup
import com.ryntra.mobile.ui.dashboard.account.SettingsDivider
import com.ryntra.mobile.ui.dashboard.account.SettingsRow
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.OrganizationAccess

/** A pending invite: the organization is visible but nothing in it works until it is accepted. */
@Composable
internal fun OrganizationInviteCard(
    organization: Organization,
    isAccepting: Boolean,
    isDeclining: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .ryntraCard(RyntraDesign.contentShape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RyntraIcon(Lucide.Mail, null, RyntraDesign.colors.accent, Modifier.size(20.dp))
            Text(
                stringResource(R.string.organizations_invite_title, organization.name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            stringResource(R.string.organizations_invite_message),
            color = RyntraDesign.colors.labelSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RyntraSecondaryButton(
                text = stringResource(R.string.organizations_invite_decline),
                icon = Lucide.X,
                onClick = onDecline,
                enabled = !isAccepting && !isDeclining,
                isDestructive = true,
                modifier = Modifier.weight(1f),
            )
            RyntraPrimaryButton(
                text = stringResource(R.string.organizations_invite_accept),
                icon = Lucide.Check,
                onClick = onAccept,
                enabled = !isDeclining,
                isLoading = isAccepting,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Leaving and deleting, kept at the foot of the screen behind a confirmation each. */
@Composable
internal fun OrganizationDangerZone(
    access: OrganizationAccess,
    onLeave: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!access.canLeave && !access.canDelete) return
    SettingsGroup(title = stringResource(R.string.organizations_danger_zone), modifier = modifier) {
        if (access.canLeave) {
            SettingsRow(
                icon = Lucide.LogOut,
                title = stringResource(R.string.organizations_leave),
                subtitle = stringResource(R.string.organizations_leave_hint),
                onClick = onLeave,
                isDestructive = true,
            )
        }
        if (access.canLeave && access.canDelete) SettingsDivider()
        if (access.canDelete) {
            SettingsRow(
                icon = Lucide.Trash2,
                title = stringResource(R.string.organizations_delete),
                subtitle = stringResource(R.string.organizations_delete_hint),
                onClick = onDelete,
                isDestructive = true,
            )
        }
    }
}

/** The website's guard: the organization's name has to be typed before it can be deleted. */
@Composable
internal fun DeleteOrganizationDialog(
    organization: Organization,
    isDeleting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var confirmation by remember(organization.id) { mutableStateOf("") }
    val matches = confirmation.trim() == organization.name
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = { Text(stringResource(R.string.organizations_delete_title, organization.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.organizations_delete_message))
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = { Text(stringResource(R.string.organizations_delete_confirm_label)) },
                    supportingText = { Text(stringResource(R.string.organizations_delete_confirm_hint, organization.name)) },
                    isError = confirmation.isNotEmpty() && !matches,
                    enabled = !isDeleting,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = matches && !isDeleting,
                contentColor = MaterialTheme.colorScheme.error,
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text(stringResource(R.string.organizations_delete_action))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(stringResource(R.string.organizations_cancel))
            }
        },
    )
}

/** A section title in the style of the members heading, with an action such as "Add projects". */
@Composable
internal fun OrganizationSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}
