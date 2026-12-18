package com.ryntra.mobile.ui.dashboard.people

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.BellOff
import com.composables.icons.lucide.HeartOff
import com.composables.icons.lucide.Lucide
import com.ryntra.mobile.FollowedProjectsState
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.RyntraContentLoading
import com.ryntra.mobile.ui.components.RyntraEmptyState
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.mobile.ui.components.formatProjectDate
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Project

/**
 * Every project the signed-in user follows, to unfollow or to mute. Muting is Ryntra's
 * own: Modrinth has no per-project switch, so the site and its e-mails are unaffected.
 */
@Composable
fun FollowedProjectsScreen(
    state: FollowedProjectsState,
    mutedKeys: Set<String>,
    onLoad: () -> Unit,
    onOpenProject: (Project) -> Unit,
    onUnfollow: (Project) -> Unit,
    onSetMuted: (Project, Boolean) -> Unit,
) {
    LaunchedEffect(Unit) { onLoad() }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = RyntraDesign.bottomContentPadding),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "followed-note", contentType = "note") {
            Text(
                text = stringResource(R.string.followed_mute_note),
                color = RyntraDesign.colors.labelSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        state.errorMessage?.let { message ->
            item(key = "followed-error", contentType = "error") {
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        when {
            state.isLoading && !state.hasLoaded -> item(key = "followed-loading", contentType = "status") {
                RyntraContentLoading(modifier = Modifier.padding(top = 32.dp))
            }
            state.hasLoaded && state.projects.isEmpty() -> item(key = "followed-empty", contentType = "status") {
                RyntraEmptyState(
                    title = stringResource(R.string.followed_empty),
                    message = stringResource(R.string.followed_empty_hint),
                    icon = Lucide.HeartOff,
                )
            }
            else -> items(state.projects, key = { it.id }, contentType = { "followed" }) { project ->
                FollowedRow(
                    project = project,
                    isMuted = project.id in mutedKeys,
                    onOpen = { onOpenProject(project) },
                    onToggleMute = { onSetMuted(project, project.id !in mutedKeys) },
                    onUnfollow = { onUnfollow(project) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun FollowedRow(
    project: Project,
    isMuted: Boolean,
    onOpen: () -> Unit,
    onToggleMute: () -> Unit,
    onUnfollow: () -> Unit,
) {
    val colors = RyntraDesign.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().animateContentSize().clickable(onClick = onOpen).padding(vertical = 10.dp),
    ) {
        AsyncImage(
            model = project.iconUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(11.dp)).background(colors.surfaceRaised),
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(project.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = listOfNotNull(
                    stringResource(R.string.followed_downloads, formatExactCount(project.downloads)),
                    formatProjectDate(project.updated)?.let { stringResource(R.string.followed_updated, it) },
                ).joinToString("  ·  "),
                color = colors.labelSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
            if (isMuted) {
                Text(stringResource(R.string.followed_muted), color = colors.warning, style = MaterialTheme.typography.labelSmall)
            }
        }
        IconButton(onClick = onToggleMute) {
            RyntraIcon(
                icon = if (isMuted) Lucide.BellOff else Lucide.Bell,
                contentDescription = stringResource(if (isMuted) R.string.followed_unmute else R.string.followed_mute, project.title),
                tint = if (isMuted) colors.warning else colors.labelSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onUnfollow) {
            RyntraIcon(
                icon = Lucide.HeartOff,
                contentDescription = stringResource(R.string.followed_unfollow, project.title),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
