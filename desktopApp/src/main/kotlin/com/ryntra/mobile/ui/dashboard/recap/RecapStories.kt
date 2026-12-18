package com.ryntra.mobile.ui.dashboard.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.TrendingDown
import com.composables.icons.lucide.TrendingUp
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.formatCurrency
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.RecapMonth
import com.ryntra.shared.model.WALLET_CURRENCY
import com.ryntra.shared.model.YearInReview
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** The stories a year is told in. Each one appears only when its figures loaded and say something. */
internal enum class RecapStory(val palette: RecapPalette, val scene: RecapScene) {
    Intro(RecapPalettes.intro, RecapScene.Burst),
    Downloads(RecapPalettes.downloads, RecapScene.Arrows),
    Rhythm(RecapPalettes.rhythm, RecapScene.Waves),
    TopProject(RecapPalettes.topProject, RecapScene.Spotlight),
    Ranking(RecapPalettes.ranking, RecapScene.Podium),
    Reach(RecapPalettes.reach, RecapScene.Ripples),
    Releases(RecapPalettes.releases, RecapScene.Blocks),
    NewProjects(RecapPalettes.newProjects, RecapScene.Confetti),
    Contributions(RecapPalettes.contributions, RecapScene.Blocks),
    Earnings(RecapPalettes.earnings, RecapScene.Orbits),
    Summary(RecapPalettes.summary, RecapScene.Confetti),
}

internal fun YearInReview.stories(): List<RecapStory> = RecapStory.entries.filter { story ->
    when (story) {
        RecapStory.Intro, RecapStory.Summary -> true
        RecapStory.Downloads -> totals.downloads > 0
        RecapStory.Rhythm -> months.size >= 2 && busiestMonth != null
        RecapStory.TopProject -> topProjects.isNotEmpty()
        RecapStory.Ranking -> topProjects.size >= 3
        RecapStory.Reach -> totals.views > 0
        RecapStory.Releases -> releases != null
        RecapStory.NewProjects -> newProjects.isNotEmpty()
        RecapStory.Contributions -> contributions.isNotEmpty()
        RecapStory.Earnings -> isRevenueAvailable && totals.revenue >= 0.01
    }
}

@Composable
internal fun RecapStoryPage(story: RecapStory, recap: YearInReview) {
    val palette = story.palette
    when (story) {
        RecapStory.Intro -> IntroStory(recap, palette)
        RecapStory.Downloads -> DownloadsStory(recap, palette)
        RecapStory.Rhythm -> RhythmStory(recap, palette)
        RecapStory.TopProject -> TopProjectStory(recap, palette)
        RecapStory.Ranking -> RankingStory(recap, palette)
        RecapStory.Reach -> ReachStory(recap, palette)
        RecapStory.Releases -> ReleasesStory(recap, palette)
        RecapStory.NewProjects -> NewProjectsStory(recap, palette)
        RecapStory.Contributions -> ContributionsStory(recap, palette)
        RecapStory.Earnings -> EarningsStory(recap, palette)
        RecapStory.Summary -> Unit
    }
}

@Composable
private fun StoryColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 28.dp, end = 28.dp, top = 72.dp, bottom = 56.dp),
        content = content,
    )
}

@Composable
private fun IntroStory(recap: YearInReview, palette: RecapPalette) {
    StoryColumn {
        Kicker(stringResource(R.string.recap_kicker), palette.accent, order = 0)
        Row(modifier = Modifier.padding(top = 8.dp)) {
            recap.year.toString().forEachIndexed { index, digit ->
                Text(
                    text = digit.toString(),
                    style = TextStyle(
                        brush = Brush.linearGradient(listOf(palette.ink, palette.shapes[index % palette.shapes.size])),
                        fontSize = 128.sp,
                        lineHeight = 128.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-6).sp,
                    ),
                    modifier = Modifier.recapReveal(order = 1 + index),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 28.dp).recapReveal(6)) {
            AsyncImage(
                model = recap.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(CircleShape).background(recapInk().copy(alpha = 0.16f)),
            )
            Text(
                text = recap.username,
                color = recapInk(),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 14.dp),
            )
        }
        Headline(stringResource(R.string.recap_intro_title, recap.year), order = 7)
        Body(recapPeriod(recap), order = 8)
    }
}

@Composable
private fun DownloadsStory(recap: YearInReview, palette: RecapPalette) {
    StoryColumn {
        Kicker(stringResource(R.string.recap_downloads_kicker, recap.year), palette.accent, order = 0)
        HeroNumber(recap.totals.downloads, ::formatRecapCount, order = 1)
        Headline(stringResource(R.string.recap_downloads_title), order = 2)
        recap.downloadsChangePercent()?.let { change ->
            ChangeBadge(change, recap.year - 1, palette.accent, order = 3)
        }
        val share = recap.shareOfLifetime
        if (share in 0.01..0.99) {
            Body(stringResource(R.string.recap_downloads_lifetime, formatRecapPercent(share)), order = 4)
        }
    }
}

@Composable
private fun RhythmStory(recap: YearInReview, palette: RecapPalette) {
    val best = recap.busiestMonth ?: return
    StoryColumn {
        Kicker(stringResource(R.string.recap_rhythm_kicker), palette.accent, order = 0)
        Headline(stringResource(R.string.recap_rhythm_title, recapMonthName(best.month)), order = 1)
        MonthBars(recap.months, best.month, palette.accent, modifier = Modifier.padding(top = 32.dp).recapReveal(2))
        Spacer(Modifier.height(28.dp))
        StatLine(formatRecapCount(best.downloads), stringResource(R.string.recap_rhythm_best), order = 3)
    }
}

@Composable
private fun MonthBars(months: List<RecapMonth>, best: Int, accent: Color, modifier: Modifier) {
    val peak = months.maxOf { it.downloads }.coerceAtLeast(1.0)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = modifier.fillMaxWidth().height(220.dp),
    ) {
        months.forEachIndexed { index, month ->
            val growth = rememberBarGrowth(order = index)
            val isBest = month.month == best
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(((month.downloads / peak).toFloat() * growth).coerceIn(0.02f, 1.05f))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(if (isBest) accent else recapInk().copy(alpha = 0.28f)),
                    )
                }
                Text(
                    text = recapMonthName(month.month).take(1),
                    color = if (isBest) accent else recapInk().copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    fontWeight = if (isBest) FontWeight.Black else FontWeight.Medium,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun TopProjectStory(recap: YearInReview, palette: RecapPalette) {
    val top = recap.topProjects.first()
    StoryColumn {
        Kicker(stringResource(R.string.recap_top_kicker), palette.accent, order = 0)
        ProjectIcon(top.project, size = 132, order = 1, modifier = Modifier.padding(top = 24.dp))
        Text(
            text = top.project.title,
            color = recapInk(),
            fontSize = 40.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 24.dp).recapReveal(2),
        )
        StatLine(formatRecapCount(top.downloads), stringResource(R.string.recap_top_downloads), order = 3)
        if (recap.topProjects.size > 1) {
            Body(stringResource(R.string.recap_top_share, formatRecapPercent(top.share)), order = 4)
        }
    }
}

@Composable
private fun RankingStory(recap: YearInReview, palette: RecapPalette) {
    val leader = recap.topProjects.first().downloads.coerceAtLeast(1.0)
    StoryColumn {
        Kicker(stringResource(R.string.recap_ranking_kicker, recap.topProjects.size), palette.accent, order = 0)
        Headline(stringResource(R.string.recap_ranking_title, recap.year), order = 1)
        Spacer(Modifier.height(24.dp))
        recap.topProjects.forEachIndexed { index, entry ->
            val growth = rememberBarGrowth(order = index * 3, startMillis = 700)
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).recapReveal(2 + index)) {
                Box(modifier = Modifier.matchParentSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(((entry.downloads / leader).toFloat() * growth).coerceIn(0.04f, 1f))
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.accent.copy(alpha = if (index == 0) 0.34f else 0.16f)),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "${index + 1}",
                        color = if (index == 0) palette.accent else recapInk(),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.width(34.dp),
                    )
                    ProjectIcon(entry.project, size = 44, order = -1)
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            text = entry.project.title,
                            color = recapInk(),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatRecapCount(entry.downloads),
                            color = recapInk().copy(alpha = 0.7f),
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReachStory(recap: YearInReview, palette: RecapPalette) {
    StoryColumn {
        Kicker(stringResource(R.string.recap_reach_kicker), palette.accent, order = 0)
        HeroNumber(recap.totals.views, ::formatRecapCount, order = 1)
        Headline(stringResource(R.string.recap_reach_title), order = 2)
        val previousViews = recap.previousTotals?.views
        if (previousViews != null && previousViews > 0) {
            ChangeBadge((recap.totals.views - previousViews) / previousViews * 100, recap.year - 1, palette.accent, order = 3)
        }
        if (recap.playtimeHours >= 1) {
            Spacer(Modifier.height(20.dp))
            StatLine(formatRecapCount(recap.playtimeHours), stringResource(R.string.recap_reach_playtime), order = 4)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReleasesStory(recap: YearInReview, palette: RecapPalette) {
    val releases = recap.releases ?: return
    StoryColumn {
        Kicker(stringResource(R.string.recap_releases_kicker), palette.accent, order = 0)
        HeroNumber(releases.versionCount.toDouble(), ::formatRecapCount, order = 1)
        Headline(stringResource(R.string.recap_releases_title), order = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), modifier = Modifier.padding(top = 20.dp)) {
            StatLine(releases.projectCount.toString(), stringResource(R.string.recap_releases_projects), order = 3)
            if (releases.gameVersionCount > 0) {
                StatLine(releases.gameVersionCount.toString(), stringResource(R.string.recap_releases_game_versions), order = 4)
            }
        }
        releases.mostUpdated?.let { project ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp).recapReveal(5)) {
                ProjectIcon(project, size = 40, order = -1)
                Text(
                    text = stringResource(R.string.recap_releases_most_updated, project.title, releases.mostUpdatedCount),
                    color = recapInk(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
        if (releases.loaders.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 20.dp),
            ) {
                releases.loaders.take(MAX_LOADERS).forEachIndexed { index, loader ->
                    Text(
                        text = loader.replaceFirstChar { it.uppercase() },
                        color = palette.base,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .recapReveal(6 + index)
                            .clip(CircleShape)
                            .background(if (index == 0) palette.accent else recapInk().copy(alpha = 0.85f))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NewProjectsStory(recap: YearInReview, palette: RecapPalette) {
    StoryColumn {
        Kicker(stringResource(R.string.recap_new_kicker, recap.year), palette.accent, order = 0)
        HeroNumber(recap.newProjects.size.toDouble(), ::formatRecapCount, order = 1)
        Headline(stringResource(R.string.recap_new_title), order = 2)
        Spacer(Modifier.height(20.dp))
        recap.newProjects.take(MAX_NEW_PROJECTS).forEachIndexed { index, entry ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp).recapReveal(3 + index)) {
                ProjectIcon(entry.project, size = 44, order = -1)
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(entry.project.title, color = recapInk(), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.recap_new_downloads, formatRecapCount(entry.downloads)),
                        color = recapInk().copy(alpha = 0.7f),
                        fontSize = 14.sp,
                    )
                }
            }
        }
        val hidden = recap.newProjects.size - MAX_NEW_PROJECTS
        if (hidden > 0) Body(stringResource(R.string.recap_new_more, hidden), order = 3 + MAX_NEW_PROJECTS)
    }
}

/** Projects the creator helps on: their role there and what they uploaded this year. */
@Composable
private fun ContributionsStory(recap: YearInReview, palette: RecapPalette) {
    StoryColumn {
        Kicker(stringResource(R.string.recap_contributions_kicker), palette.accent, order = 0)
        HeroNumber(recap.contributions.size.toDouble(), ::formatRecapCount, order = 1)
        Headline(stringResource(R.string.recap_contributions_title), order = 2)
        Spacer(Modifier.height(20.dp))
        recap.contributions.take(MAX_CONTRIBUTIONS).forEachIndexed { index, contribution ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp).recapReveal(3 + index)) {
                ProjectIcon(contribution.project, size = 44, order = -1)
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        contribution.project.title,
                        color = recapInk(),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (contribution.versionCount > 0) {
                        Text(
                            stringResource(R.string.recap_contributions_versions, contribution.versionCount),
                            color = recapInk().copy(alpha = 0.7f),
                            fontSize = 14.sp,
                        )
                    }
                }
                contribution.role.takeIf(String::isNotBlank)?.let { role ->
                    Text(
                        text = role,
                        color = palette.base,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        val hidden = recap.contributions.size - MAX_CONTRIBUTIONS
        if (hidden > 0) Body(stringResource(R.string.recap_new_more, hidden), order = 3 + MAX_CONTRIBUTIONS)
    }
}

@Composable
private fun EarningsStory(recap: YearInReview, palette: RecapPalette) {
    StoryColumn {
        Kicker(stringResource(R.string.recap_earnings_kicker), palette.accent, order = 0)
        HeroNumber(recap.totals.revenue, { formatCurrency(it, WALLET_CURRENCY) }, order = 1)
        Headline(stringResource(R.string.recap_earnings_title, recap.year), order = 2)
        recap.withdrawn?.takeIf { it >= 0.01 }?.let { withdrawn ->
            Spacer(Modifier.height(20.dp))
            StatLine(formatCurrency(withdrawn, WALLET_CURRENCY), stringResource(R.string.recap_earnings_withdrawn), order = 3)
        }
    }
}

@Composable
internal fun Kicker(text: String, color: Color, order: Int) {
    Text(
        text = text.uppercase(),
        color = color,
        fontSize = 13.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 2.4.sp,
        modifier = Modifier.recapReveal(order),
    )
}

@Composable
private fun Headline(text: String, order: Int) {
    Text(
        text = text,
        color = recapInk(),
        fontSize = 30.sp,
        lineHeight = 35.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.padding(top = 14.dp).recapReveal(order),
    )
}

@Composable
private fun Body(text: String, order: Int) {
    Text(
        text = text,
        color = recapInk().copy(alpha = 0.78f),
        fontSize = 17.sp,
        lineHeight = 23.sp,
        modifier = Modifier.padding(top = 14.dp).recapReveal(order),
    )
}

/** The story's main figure, sized down as it gets longer so a seven-digit count still fits. */
@Composable
private fun HeroNumber(value: Double, format: (Double) -> String, order: Int) {
    val size = when (format(value).length) {
        in 0..5 -> 96.sp
        in 6..8 -> 76.sp
        in 9..11 -> 60.sp
        else -> 48.sp
    }
    CountUpText(
        target = value,
        format = format,
        style = TextStyle(fontSize = size, lineHeight = size, fontWeight = FontWeight.Black, letterSpacing = (-2).sp),
        color = recapInk(),
        delayMillis = 260 + order * 140,
        modifier = Modifier.padding(top = 10.dp).recapReveal(order),
    )
}

@Composable
private fun StatLine(value: String, label: String, order: Int) {
    Column(modifier = Modifier.recapReveal(order)) {
        Text(value, color = recapInk(), fontSize = 34.sp, fontWeight = FontWeight.Black)
        Text(label, color = recapInk().copy(alpha = 0.72f), fontSize = 15.sp)
    }
}

/** "+42 %" in a pill, then what it is measured against, so the pill stays one short line. */
@Composable
private fun ChangeBadge(percent: Double, previousYear: Int, accent: Color, order: Int) {
    val isUp = percent >= 0
    val content = if (isUp) LocalRecapPalette.current.base else recapInk()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 18.dp).recapReveal(order)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isUp) accent else recapInk().copy(alpha = 0.15f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(if (isUp) Lucide.TrendingUp else Lucide.TrendingDown, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Text(
                text = (if (isUp) "+" else "−") + formatRecapPercent(abs(percent) / 100),
                color = content,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Text(
            text = stringResource(if (isUp) R.string.recap_change_up else R.string.recap_change_down, previousYear),
            color = recapInk().copy(alpha = 0.78f),
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
internal fun ProjectIcon(project: Project, size: Int, order: Int, modifier: Modifier = Modifier) {
    AsyncImage(
        model = project.iconUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .then(if (order >= 0) Modifier.recapReveal(order) else Modifier)
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.24f).dp))
            .background(recapInk().copy(alpha = 0.14f)),
    )
}

@Composable
private fun recapPeriod(recap: YearInReview): String =
    if (recap.isComplete) {
        stringResource(R.string.recap_period_full, recap.year)
    } else {
        stringResource(R.string.recap_period_partial, formatRecapDay(recap.periodEnd))
    }

internal fun formatRecapCount(value: Double): String = formatExactCount(value.roundToLong())

/** "13 December" for an ISO date, in the app's language. */
internal fun formatRecapDay(isoDate: String): String =
    runCatching { LocalDate.parse(isoDate.take(10)).format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())) }
        .getOrDefault(isoDate)

internal fun formatRecapPercent(fraction: Double): String = NumberFormat.getPercentInstance().format(fraction)

internal fun recapMonthName(month: Int): String =
    Month.of(month)
        .getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Locale.getDefault())
        .replaceFirstChar { it.titlecase() }

private const val MAX_LOADERS = 6
private const val MAX_NEW_PROJECTS = 4
private const val MAX_CONTRIBUTIONS = 4
