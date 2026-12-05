package com.ryntra.mobile.ui.dashboard.overview

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.ryntra.mobile.strings.pluralStringResource
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.BadgeCheck
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Package
import com.composables.icons.lucide.UsersRound
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.mobile.ui.components.ExpressiveStatTile
import com.ryntra.mobile.ui.components.StatTone
import androidx.compose.ui.draw.clip

@Composable
internal fun CreatorSummary(
    username: String,
    projectCount: Int,
    organizationCount: Int,
    snapshot: OverviewSnapshot,
) {
    Text(
        text = stringResource(R.string.overview_welcome, username),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 8.dp, bottom = 14.dp),
    )
    if (RyntraDesign.isPlatformNative) {
        PlatformCreatorSummary(projectCount, organizationCount, snapshot)
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RyntraDesign.colors.surface, RoundedCornerShape(10.dp)),
    ) {
        SummaryRow(Lucide.Download, stringResource(R.string.analytics_downloads), formatExactCount(snapshot.totalDownloads))
        HorizontalDivider(color = RyntraDesign.colors.separator, modifier = Modifier.padding(start = 44.dp))
        SummaryRow(Lucide.Heart, stringResource(R.string.analytics_followers), formatExactCount(snapshot.totalFollowers))
        HorizontalDivider(color = RyntraDesign.colors.separator, modifier = Modifier.padding(start = 44.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            CompactFact(
                Lucide.Package,
                pluralStringResource(R.plurals.overview_project_count, projectCount, projectCount),
                Modifier.weight(1f),
            )
            CompactFact(
                Lucide.BadgeCheck,
                pluralStringResource(R.plurals.overview_approved_count, snapshot.approvedProjects, snapshot.approvedProjects),
                Modifier.weight(1f),
            )
            CompactFact(
                Lucide.UsersRound,
                pluralStringResource(R.plurals.overview_team_count, organizationCount, organizationCount),
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RyntraDesign.colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .padding(start = 12.dp)
                .weight(1f),
        )
        Text(
            text = value,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun CompactFact(icon: ImageVector, text: String, modifier: Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RyntraDesign.colors.labelSecondary,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(start = 5.dp),
        )
    }
}

// The two totals a creator checks first lead the dashboard as large tonal tiles; the
// counts that only need a glance follow as a quieter line underneath.
@Composable
private fun PlatformCreatorSummary(
    projectCount: Int,
    organizationCount: Int,
    snapshot: OverviewSnapshot,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        ExpressiveStatTile(
            icon = Lucide.Download,
            label = stringResource(R.string.analytics_downloads),
            value = formatExactCount(snapshot.totalDownloads),
            tone = StatTone.Primary,
            modifier = Modifier.weight(1f),
        )
        ExpressiveStatTile(
            icon = Lucide.Heart,
            label = stringResource(R.string.analytics_followers),
            value = formatExactCount(snapshot.totalFollowers),
            tone = StatTone.Tertiary,
            modifier = Modifier.weight(1f),
        )
    }
    // Chips size to their own text rather than sharing three equal columns: in Russian
    // "1 команда" and "18 проектов" differ enough that fixed thirds left one short of the
    // edge and clipped another.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        FactChip(Lucide.Package, pluralStringResource(R.plurals.overview_project_count, projectCount, projectCount))
        FactChip(
            Lucide.BadgeCheck,
            pluralStringResource(R.plurals.overview_approved_count, snapshot.approvedProjects, snapshot.approvedProjects),
        )
        FactChip(Lucide.UsersRound, pluralStringResource(R.plurals.overview_team_count, organizationCount, organizationCount))
    }
}

@Composable
private fun FactChip(icon: ImageVector, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            color = colors.onSurface,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
