package com.ryntra.mobile.ui.dashboard.people

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.UserX
import com.ryntra.mobile.R
import com.ryntra.mobile.UserProfileState
import com.ryntra.mobile.ui.components.ExpressiveStatTile
import com.ryntra.mobile.ui.components.RyntraContentLoading
import com.ryntra.mobile.ui.components.RyntraEmptyState
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.ui.components.RyntraSecondaryButton
import com.ryntra.mobile.ui.components.RyntraSectionLabel
import com.ryntra.mobile.ui.components.StatTone
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.mobile.ui.dashboard.projects.ProjectRow
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Account
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.Project
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Another creator's Modrinth page: who they are, their figures, teams and projects. */
@Composable
fun UserProfileScreen(
    state: UserProfileState,
    onOpenProject: (Project) -> Unit,
    onRetry: () -> Unit,
) {
    val account = state.account
    val profile = state.profile
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = RyntraDesign.bottomContentPadding),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (account != null) {
            item(key = "profile-header", contentType = "header") { ProfileHeader(account) }
        }
        when {
            state.isNotFound -> item(key = "profile-missing", contentType = "status") {
                RyntraEmptyState(
                    title = stringResource(R.string.people_not_found),
                    message = stringResource(R.string.people_not_found_hint, state.reference),
                    icon = Lucide.UserX,
                )
            }
            state.errorMessage != null && profile == null -> item(key = "profile-error", contentType = "status") {
                RyntraEmptyState(
                    title = stringResource(R.string.people_load_failed),
                    message = state.errorMessage,
                    actionLabel = stringResource(R.string.common_retry),
                    onAction = onRetry,
                )
            }
            profile == null -> item(key = "profile-loading", contentType = "status") {
                RyntraContentLoading(modifier = Modifier.padding(top = 32.dp))
            }
            else -> {
                item(key = "profile-stats", contentType = "stats") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                        ExpressiveStatTile(Lucide.Download, stringResource(R.string.people_downloads), formatExactCount(profile.totalDownloads), StatTone.Primary, Modifier.weight(1f))
                        ExpressiveStatTile(Lucide.Heart, stringResource(R.string.people_followers), formatExactCount(profile.totalFollowers), StatTone.Tertiary, Modifier.weight(1f))
                    }
                }
                if (profile.organizations.isNotEmpty()) {
                    item(key = "profile-orgs-label", contentType = "label") {
                        RyntraSectionLabel(stringResource(R.string.people_organizations), modifier = Modifier.padding(top = 24.dp, bottom = 10.dp))
                    }
                    item(key = "profile-orgs", contentType = "orgs") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(profile.organizations, key = { it.id }) { OrganizationChip(it) }
                        }
                    }
                }
                item(key = "profile-projects-label", contentType = "label") {
                    RyntraSectionLabel(
                        stringResource(R.string.people_projects_count, profile.projects.size),
                        modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
                    )
                }
                if (profile.projects.isEmpty()) {
                    item(key = "profile-no-projects", contentType = "status") {
                        RyntraEmptyState(
                            title = stringResource(R.string.people_no_projects),
                            message = stringResource(R.string.people_no_projects_hint, profile.account.username),
                        )
                    }
                } else {
                    items(profile.projects, key = { it.id }, contentType = { "project" }) { project ->
                        ProjectRow(project = project, showStatus = false, onClick = { onOpenProject(project) })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                item(key = "profile-open-web", contentType = "action") {
                    val uriHandler = LocalUriHandler.current
                    RyntraSecondaryButton(
                        text = stringResource(R.string.people_open_modrinth),
                        icon = Lucide.ExternalLink,
                        onClick = { uriHandler.openUri("https://modrinth.com/user/${profile.account.username}") },
                        modifier = Modifier.padding(top = 20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(account: Account) {
    val colors = RyntraDesign.colors
    Box(modifier = Modifier.fillMaxWidth()) {
        // A soft wash behind the avatar, so the header reads as someone's page and not a list
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(colors.accent.copy(alpha = 0.35f), colors.accent.copy(alpha = 0.06f)))),
        )
        Column(modifier = Modifier.padding(start = 14.dp, top = 42.dp, end = 18.dp)) {
            // The ring is the page colour behind the avatar, not a stroke over it: a stroke
            // on a clipped image leaves its anti-aliased edge showing outside the ring.
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(colors.background)
                    .padding(4.dp),
            ) {
                AsyncImage(
                    model = account.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape).background(colors.surfaceRaised),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                Text(
                    text = account.name?.takeIf(String::isNotBlank) ?: account.username,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                staffRole(account.role)?.let { role ->
                    Text(
                        text = role,
                        color = colors.onAccent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text("@${account.username}", color = colors.labelSecondary, style = MaterialTheme.typography.bodyMedium)
            account.bio?.takeIf(String::isNotBlank)?.let { bio ->
                Text(bio, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
            }
            joinedLabel(account.created)?.let { joined ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                    RyntraIcon(Lucide.CalendarDays, contentDescription = null, tint = colors.labelSecondary, modifier = Modifier.size(15.dp))
                    Text(
                        stringResource(R.string.people_joined, joined),
                        color = colors.labelSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun OrganizationChip(organization: Organization) {
    val colors = RyntraDesign.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceRaised)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        AsyncImage(
            model = organization.iconUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(colors.fill),
        )
        Text(
            organization.name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp).widthIn(max = 160.dp),
        )
    }
}

@Composable
private fun staffRole(role: String): String? = when (role) {
    "admin" -> stringResource(R.string.people_role_admin)
    "moderator" -> stringResource(R.string.people_role_moderator)
    else -> null
}

private fun joinedLabel(created: String?): String? {
    val date = created?.take(10) ?: return null
    return runCatching {
        LocalDate.parse(date).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    }.getOrNull()
}

