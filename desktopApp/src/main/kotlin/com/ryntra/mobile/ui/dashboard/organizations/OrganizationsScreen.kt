package com.ryntra.mobile.ui.dashboard.organizations

import com.ryntra.mobile.ui.components.DesktopScrollPage
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import com.ryntra.mobile.strings.pluralStringResource
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.User
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.UsersRound
import com.ryntra.mobile.R
import com.ryntra.mobile.OrganizationAction
import com.ryntra.mobile.OrganizationManagementState
import com.ryntra.mobile.ui.components.RyntraEmptyState
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.ui.components.RyntraPrimaryButton
import com.ryntra.mobile.ui.components.RyntraSecondaryButton
import com.ryntra.mobile.ui.components.RyntraSearchField
import com.ryntra.mobile.ui.components.RyntraSectionLabel
import com.ryntra.mobile.ui.components.ryntraCard
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Organization
import com.ryntra.mobile.ui.components.ExpressiveStatTile
import com.ryntra.mobile.ui.components.StatTone

@Composable
fun OrganizationsScreen(
    organizations: List<Organization>,
    onOrganizationClick: (Organization) -> Unit = {},
    management: OrganizationManagementState = OrganizationManagementState(),
    onLoadLimits: () -> Unit = {},
    onCreate: (name: String, slug: String, summary: String) -> Unit = { _, _, _ -> },
    onClearManagementStatus: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var isCreating by rememberSaveable { mutableStateOf(false) }
    val limits = management.limits
    LaunchedEffect(Unit) { onLoadLimits() }
    LaunchedEffect(management.completed) {
        if (management.completed == OrganizationAction.Create) {
            isCreating = false
            onClearManagementStatus()
        }
    }
    val uriHandler = LocalUriHandler.current
    val visible = remember(organizations, query) {
        organizations.filter { org ->
            query.isBlank() ||
                org.name.contains(query, ignoreCase = true) ||
                org.slug.contains(query, ignoreCase = true) ||
                org.description.contains(query, ignoreCase = true)
        }
    }
    val totalMembers = remember(organizations) {
        organizations.sumOf { it.memberCount.coerceAtLeast(0) }
    }

    val pageListState = rememberLazyListState()
    DesktopScrollPage(pageListState) {
        LazyColumn(
            state = pageListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = RyntraDesign.pageGutter,
                top = 12.dp,
                end = RyntraDesign.pageGutter,
                bottom = RyntraDesign.bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "teams-summary", contentType = "summary") {
                TeamsSummaryBand(
                    teamCount = organizations.size,
                    memberCount = totalMembers,
                )
                RyntraSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(R.string.organizations_search),
                    leadingIcon = Lucide.Search,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                )
                RyntraPrimaryButton(
                    text = stringResource(R.string.organizations_create),
                    icon = Lucide.Plus,
                    onClick = {
                        onClearManagementStatus()
                        isCreating = true
                    },
                    enabled = limits?.isReached != true,
                    modifier = Modifier.padding(top = 12.dp),
                )
                limits?.let {
                    Text(
                        text = if (it.isReached) {
                            stringResource(R.string.organizations_limit_reached, it.max)
                        } else {
                            stringResource(R.string.organizations_limit, it.current, it.max)
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
    
            item(key = "teams-heading", contentType = "heading") {
                RyntraSectionLabel(
                    text = stringResource(R.string.organizations_managed),
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = stringResource(R.string.organizations_managed_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
    
            if (visible.isEmpty()) {
                item(key = "teams-empty", contentType = "empty") {
                    RyntraEmptyState(
                        title = stringResource(
                            if (organizations.isEmpty()) R.string.organizations_empty else R.string.organizations_no_matches,
                        ),
                        message = stringResource(
                            if (organizations.isEmpty()) {
                                R.string.organizations_empty_hint
                            } else {
                                R.string.organizations_no_matches_hint
                            },
                        ),
                    )
                    if (organizations.isEmpty()) {
                        OpenOrganizationsOnModrinth(
                            onClick = { uriHandler.openUri("https://modrinth.com/dashboard/organizations") },
                            modifier = Modifier.padding(top = 14.dp),
                        )
                    }
                }
            } else {
                items(visible, key = Organization::id, contentType = { "organization" }) { organization ->
                    Box(modifier = Modifier.animateItem()) {
                        OrganizationCard(
                            organization = organization,
                            onClick = { onOrganizationClick(organization) },
                        )
                    }
                }
            }
        }
    }

    if (isCreating) {
        CreateOrganizationSheetHost(
            management = management,
            onCreate = onCreate,
            onDismiss = {
                isCreating = false
                onClearManagementStatus()
            },
        )
    }
}

@Composable
private fun CreateOrganizationSheetHost(
    management: OrganizationManagementState,
    onCreate: (String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    OrganizationFormSheet(
        organization = null,
        isSaving = management.running == OrganizationAction.Create,
        errorMessage = management.errorMessage.takeIf { management.failed == OrganizationAction.Create },
        onSave = { onCreate(it.name, it.slug, it.summary) },
        onDismiss = onDismiss,
        footnote = stringResource(R.string.organizations_create_owner_hint),
    )
}

@Composable
private fun TeamsSummaryBand(teamCount: Int, memberCount: Int) {
    if (RyntraDesign.isPlatformNative) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ExpressiveStatTile(
                icon = Lucide.UsersRound,
                label = stringResource(R.string.nav_teams),
                value = teamCount.toString(),
                tone = StatTone.Primary,
                modifier = Modifier.weight(1f),
            )
            ExpressiveStatTile(
                icon = Lucide.User,
                label = stringResource(R.string.organizations_members),
                value = memberCount.toString(),
                tone = StatTone.Tertiary,
                modifier = Modifier.weight(1f),
            )
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .ryntraCard(RoundedCornerShape(10.dp))
            .padding(vertical = 13.dp),
    ) {
        SummaryMetric(
            value = teamCount.toString(),
            label = stringResource(R.string.nav_teams),
            modifier = Modifier.weight(1f),
        )
        SummaryMetric(
            value = memberCount.toString(),
            label = stringResource(R.string.organizations_members),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryMetric(value: String, label: String, modifier: Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun OrganizationCard(
    organization: Organization,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val members = organization.acceptedMembers
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ryntraCard(shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrganizationIcon(organization.iconUrl, organization.name, Modifier.size(56.dp))
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    organization.name,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "@${organization.slug}",
                    color = RyntraDesign.colors.accent,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (organization.description.isNotBlank()) {
                    Text(
                        organization.description,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 5.dp),
                    )
                }
            }
            RyntraIcon(
                Lucide.ChevronRight,
                contentDescription = null,
                tint = RyntraDesign.colors.labelSecondary,
                modifier = Modifier.size(18.dp),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        ) {
            MemberAvatarStack(members = members, maxVisible = 5)
            Text(
                text = if (members.isEmpty()) {
                    stringResource(R.string.organizations_members_unknown)
                } else {
                    pluralStringResource(R.plurals.organizations_member_count, members.size, members.size)
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
internal fun OrganizationIcon(iconUrl: String?, name: String, modifier: Modifier = Modifier) {
    // Material tints a missing icon with the secondary container, the role its avatars use;
    // a neutral grey tile read as a broken image.
    val isPlatformNative = RyntraDesign.isPlatformNative
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .organizationIconShape()
            .background(
                if (isPlatformNative) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            ),
    ) {
        Text(
            name.take(1).uppercase(),
            fontWeight = FontWeight.Bold,
            style = if (isPlatformNative) MaterialTheme.typography.titleLarge else LocalTextStyle.current,
            color = if (isPlatformNative) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        if (!iconUrl.isNullOrBlank()) {
            AsyncImage(
                model = iconUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
internal fun Modifier.organizationIconShape(): Modifier =
    clip(if (RyntraDesign.isPlatformNative) MaterialTheme.shapes.large else RoundedCornerShape(12.dp))

@Composable
internal fun MemberAvatarStack(
    members: List<com.ryntra.shared.model.ProjectMember>,
    maxVisible: Int = 5,
) {
    val visible = members.take(maxVisible)
    if (visible.isEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(RyntraDesign.colors.accent.copy(alpha = 0.12f)),
            ) {
                RyntraIcon(Lucide.UsersRound, null, RyntraDesign.colors.accent, Modifier.size(14.dp))
            }
        }
        return
    }
    Box {
        visible.forEachIndexed { index, member ->
            AsyncImage(
                model = member.user.avatarUrl,
                contentDescription = member.user.username,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = (index * 18).dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, RyntraDesign.colors.surface, CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        if (members.size > maxVisible) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = (visible.size * 18).dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.5.dp, RyntraDesign.colors.surface, CircleShape),
            ) {
                Text(
                    "+${members.size - maxVisible}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun OpenOrganizationsOnModrinth(onClick: () -> Unit, modifier: Modifier = Modifier) {
    RyntraSecondaryButton(
        text = stringResource(R.string.organizations_open_modrinth),
        icon = Lucide.ExternalLink,
        onClick = onClick,
        modifier = modifier,
    )
}
