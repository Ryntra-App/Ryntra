package com.ryntra.mobile.ui.dashboard.analytics

import com.ryntra.shared.model.AnalyticsRange
import com.ryntra.mobile.ui.components.RyntraChoiceGroup
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.ryntra.mobile.ui.components.CircularProgressIndicator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.ryntra.mobile.ui.components.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Timer
import com.composables.icons.lucide.Wallet
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Layers
import com.ryntra.mobile.ui.components.RyntraIcon
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.RyntraProgressIndicator
import com.ryntra.mobile.ui.components.ryntraCard
import com.ryntra.mobile.ui.components.ryntraChoice
import com.ryntra.mobile.ui.theme.RyntraDesign

import com.ryntra.shared.model.Project

private val analyticsRanges = AnalyticsRange.all

@Composable
internal fun AnalyticsRangeHeader(
    selectedDays: Int,
    isLoading: Boolean,
    isLive: Boolean,
    onSelect: (Int) -> Unit,
) {
    if (RyntraDesign.isPlatformNative) {
        PlatformRangeHeader(selectedDays, isLoading, isLive, onSelect)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.analytics_performance), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                if (isLoading) {
                    RyntraProgressIndicator(RyntraDesign.colors.accent, Modifier.size(13.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                if (isLive) RyntraDesign.colors.positive else RyntraDesign.colors.warning,
                                RoundedCornerShape(4.dp),
                            ),
                    )
                }
                Text(
                    text = when {
                        isLoading -> stringResource(R.string.analytics_refreshing)
                        isLive -> stringResource(R.string.analytics_live)
                        else -> stringResource(R.string.analytics_limited)
                    },
                    color = RyntraDesign.colors.labelSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
        RangePicker(selectedDays, onSelect)
    }
}

@Composable
internal fun AnalyticsProjectPicker(
    projects: List<Project>,
    selectedProjectId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedProject = projects.firstOrNull { it.id == selectedProjectId }
    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .ryntraCard(RoundedCornerShape(9.dp))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            RyntraIcon(Lucide.Layers, null, RyntraDesign.colors.accent, Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(
                    stringResource(R.string.analytics_filter_project),
                    color = RyntraDesign.colors.labelSecondary,
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    selectedProject?.title ?: stringResource(R.string.analytics_all_projects),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            RyntraIcon(Lucide.ChevronDown, null, RyntraDesign.colors.labelSecondary, Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.analytics_all_projects)) },
                onClick = {
                    onSelect(null)
                    expanded = false
                },
            )
            projects.forEach { project ->
                DropdownMenuItem(
                    text = { Text(project.title, maxLines = 1) },
                    onClick = {
                        onSelect(project.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun RangePicker(selectedDays: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Row(
        modifier = Modifier
            .ryntraCard(shape)
            .padding(3.dp),
    ) {
        analyticsRanges.forEach { days ->
            val isSelected = selectedDays == days
            val background by animateColorAsState(
                targetValue = if (isSelected) RyntraDesign.colors.surfaceRaised else androidx.compose.ui.graphics.Color.Transparent,
                animationSpec = tween(durationMillis = RyntraDesign.motion.duration(180)),
                label = "Analytics range background",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) RyntraDesign.colors.accent else RyntraDesign.colors.labelSecondary,
                animationSpec = tween(durationMillis = RyntraDesign.motion.duration(180)),
                label = "Analytics range content",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .background(background, RoundedCornerShape(7.dp))
                    .clickable(role = Role.Tab) { onSelect(days) }
                    .semantics { selected = isSelected }
                    .padding(horizontal = 10.dp),
            ) {
                Text(
                    text = rangeLabel(days),
                    color = contentColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
internal fun AnalyticsMetricPicker(selected: AnalyticsMetric, onSelect: (AnalyticsMetric) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth()) {
        AnalyticsMetric.entries.forEachIndexed { index, metric ->
            val icon = when (metric) {
                AnalyticsMetric.Downloads -> Lucide.Download
                AnalyticsMetric.Views -> Lucide.Eye
                AnalyticsMetric.Playtime -> Lucide.Timer
                AnalyticsMetric.Revenue -> Lucide.Wallet
            }
            val isSelected = selected == metric
            val background by animateColorAsState(
                targetValue = if (isSelected) RyntraDesign.colors.surfaceRaised else RyntraDesign.colors.surface,
                animationSpec = tween(durationMillis = RyntraDesign.motion.duration(180)),
                label = "Analytics metric background",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) metric.color() else RyntraDesign.colors.labelSecondary,
                animationSpec = tween(durationMillis = RyntraDesign.motion.duration(180)),
                label = "Analytics metric content",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (index == 0) 0.dp else 6.dp)
                    .heightIn(min = 48.dp)
                    .then(
                        if (RyntraDesign.isPlatformNative) {
                            Modifier.ryntraChoice(isSelected = isSelected, ryntraShape = RoundedCornerShape(8.dp))
                        } else {
                            Modifier
                                .background(background, RoundedCornerShape(8.dp))
                                .border(0.75.dp, RyntraDesign.colors.separator, RoundedCornerShape(8.dp))
                        },
                    )
                    .clickable(role = Role.Tab) { onSelect(metric) }
                    .semantics { this.selected = isSelected },
            ) {
                RyntraIcon(
                    icon = icon,
                    contentDescription = stringResource(metric.labelRes),
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

// The range gets the full width under the title as a connected button group: four
// ranges squeezed beside the heading left the title truncating on a phone.
@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun PlatformRangeHeader(
    selectedDays: Int,
    isLoading: Boolean,
    isLive: Boolean,
    onSelect: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.analytics_performance),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            if (isLoading) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(if (isLive) colors.primary else colors.tertiary, CircleShape),
                )
            }
            Text(
                text = when {
                    isLoading -> stringResource(R.string.analytics_refreshing)
                    isLive -> stringResource(R.string.analytics_live)
                    else -> stringResource(R.string.analytics_limited)
                },
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        RyntraChoiceGroup(
            options = analyticsRanges,
            isChecked = { it == selectedDays },
            onToggle = onSelect,
            label = { rangeLabel(it) },
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

/** "24h" for the hourly range, "7d" and so on for the rest. */
@Composable
private fun rangeLabel(days: Int): String =
    if (AnalyticsRange.isHourly(days)) {
        stringResource(R.string.analytics_range_24h)
    } else {
        stringResource(R.string.analytics_days_short, days)
    }
