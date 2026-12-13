package com.ryntra.shared.model

import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * A creator's year on Modrinth, built only from what Modrinth reports: analytics by month,
 * the versions published that year, the projects first published that year and the wallet
 * history. Nothing is estimated. A part whose data did not load is null rather than zero,
 * and the story leaves that card out.
 */
data class YearInReview(
    val year: Int,
    /** False while the year is still running; the totals then end at [periodEnd]. */
    val isComplete: Boolean,
    /** ISO date (yyyy-MM-dd) the figures run up to. */
    val periodEnd: String,
    val username: String,
    val avatarUrl: String?,
    val totals: AnalyticsMetrics,
    /** Revenue in [totals] is only meaningful when every month's revenue loaded. */
    val isRevenueAvailable: Boolean,
    /**
     * Downloads, views and playtime over the same stretch of the year before; null when it
     * did not load. Revenue is left out of the comparison.
     */
    val previousTotals: AnalyticsMetrics?,
    val months: List<RecapMonth>,
    /** Up to five projects by downloads this year, most downloaded first. */
    val topProjects: List<RecapProject>,
    val releases: RecapReleases?,
    /** Projects first published this year, oldest first. */
    val newProjects: List<Project>,
    /** Followers across all projects today; Modrinth keeps no follower history. */
    val followers: Long,
    val lifetimeDownloads: Long,
    /** Withdrawals that went out this year; null when the wallet history did not load. */
    val withdrawn: Double?,
) {
    val busiestMonth: RecapMonth? get() = months.filter { it.downloads > 0 }.maxByOrNull { it.downloads }

    /** Share of all the downloads these projects ever had that came this year, 0..1. */
    val shareOfLifetime: Double
        get() = if (lifetimeDownloads <= 0) 0.0 else (totals.downloads / lifetimeDownloads).coerceIn(0.0, 1.0)

    /** Change against the same stretch last year, in percent; null without a base to compare. */
    fun downloadsChangePercent(): Double? {
        val previous = previousTotals?.downloads ?: return null
        if (previous <= 0.0) return null
        return (totals.downloads - previous) / previous * 100.0
    }

    val playtimeHours: Double get() = totals.playtimeSeconds / 3600.0
}

/** One calendar month: [month] is 1..12. */
data class RecapMonth(
    val month: Int,
    val downloads: Double,
    val views: Double,
)

data class RecapProject(
    val project: Project,
    val downloads: Double,
    val views: Double,
    val playtimeSeconds: Double,
    /** This project's part of the year's downloads, 0..1. */
    val share: Double,
)

data class RecapReleases(
    val versionCount: Int,
    val projectCount: Int,
    /** The project with the most versions this year and how many it got. */
    val mostUpdated: Project?,
    val mostUpdatedCount: Int,
    val loaders: List<String>,
    /** Distinct Minecraft versions this year's uploads support. */
    val gameVersionCount: Int,
)

/** A stretch of the year that Modrinth is asked about in one request. */
data class RecapWindow(
    val start: String,
    val end: String,
    val days: Int,
)

/**
 * Splits [year] into calendar months up to [now], in UTC as Modrinth stores analytics.
 * The month containing [now] ends at [now]; later months are left out.
 */
@OptIn(ExperimentalTime::class)
fun recapMonthWindows(year: Int, now: Instant): List<RecapWindow> =
    (1..12).mapNotNull { month ->
        val start = Instant.parse(monthStart(year, month))
        if (start >= now) return@mapNotNull null
        val nextMonth = Instant.parse(if (month == 12) monthStart(year + 1, 1) else monthStart(year, month + 1))
        val end = minOf(nextMonth, now)
        RecapWindow(start.toString(), end.toString(), (end - start).inWholeDays.toInt().coerceAtLeast(1))
    }

/** The same stretch as [windows] one year earlier, as a single window. */
@OptIn(ExperimentalTime::class)
fun recapPreviousWindow(windows: List<RecapWindow>): RecapWindow? {
    val first = windows.firstOrNull() ?: return null
    val start = Instant.parse(yearEarlier(first.start))
    val end = Instant.parse(yearEarlier(windows.last().end))
    return RecapWindow(start.toString(), end.toString(), (end - start).inWholeDays.toInt().coerceAtLeast(1))
}

/**
 * The year the story is about on [today] (yyyy-MM-dd): the one ending in December, and
 * still last year through January, when the new one has barely started.
 */
fun recapYearFor(today: String): Int {
    val year = today.take(4).toInt()
    val month = today.substring(5, 7).toInt()
    return if (month == 1) year - 1 else year
}

/** Whether the dashboard should invite the creator to the story: December and January. */
fun isRecapSeason(today: String): Boolean = today.substring(5, 7).toInt().let { it == 12 || it == 1 }

private fun monthStart(year: Int, month: Int): String = "$year-${month.toString().padStart(2, '0')}-01T00:00:00Z"

// "This time last year" is the same calendar date a year back; Feb 29 has none, so it
// becomes Feb 28.
private fun yearEarlier(isoInstant: String): String {
    val year = isoInstant.take(4).toInt() - 1
    return "$year${isoInstant.drop(4)}".replace("-02-29T", "-02-28T")
}

/**
 * Builds the story. [months] pairs each month (1..12) with its report; a month whose core
 * figures failed makes the year unreadable, so the caller must not pass one. [versions]
 * holds every project's versions, or is null when any of them failed to load.
 */
fun buildYearInReview(
    year: Int,
    periodEnd: String,
    isComplete: Boolean,
    dashboard: Dashboard,
    months: List<Pair<Int, AnalyticsReport>>,
    previous: AnalyticsReport?,
    versions: Map<String, List<ProjectVersion>>?,
    wallet: WalletReport?,
): YearInReview {
    val projects = dashboard.projects
    val totals = months.fold(AnalyticsMetrics()) { sum, (_, report) -> sum + report.periodTotals }
    val perProject = projects.map { project ->
        project to months.fold(AnalyticsMetrics()) { sum, (_, report) -> sum + report.projectMetrics(project.id) }
    }
    val yearPrefix = year.toString()

    return YearInReview(
        year = year,
        isComplete = isComplete,
        periodEnd = periodEnd,
        username = dashboard.account.username,
        avatarUrl = dashboard.account.avatarUrl,
        totals = totals,
        isRevenueAvailable = months.isNotEmpty() && months.all { (_, report) -> report.isRevenueAvailable },
        previousTotals = previous?.takeIf { it.isCoreAvailable }?.totals,
        months = months.map { (month, report) ->
            val monthTotals = report.periodTotals
            RecapMonth(month, monthTotals.downloads, monthTotals.views)
        },
        topProjects = perProject
            .filter { (_, metrics) -> metrics.downloads > 0 }
            .sortedByDescending { (_, metrics) -> metrics.downloads }
            .take(TOP_PROJECTS)
            .map { (project, metrics) ->
                RecapProject(
                    project = project,
                    downloads = metrics.downloads,
                    views = metrics.views,
                    playtimeSeconds = metrics.playtimeSeconds,
                    share = if (totals.downloads > 0) metrics.downloads / totals.downloads else 0.0,
                )
            },
        releases = versions?.let { releasesOf(projects, it, yearPrefix) },
        newProjects = projects
            .filter { it.published?.startsWith(yearPrefix) == true }
            .sortedBy { it.published },
        followers = projects.sumOf { it.followers },
        lifetimeDownloads = projects.sumOf { it.downloads },
        withdrawn = wallet?.takeIf { it.isHistoryAvailable }?.transactions
            ?.filter { it.kind == WalletTransactionKind.Withdrawal && it.year == year && it.status != PayoutStatus.Cancelled && it.status != PayoutStatus.Failed }
            ?.sumOf { it.amount },
    )
}

private fun releasesOf(
    projects: List<Project>,
    versions: Map<String, List<ProjectVersion>>,
    yearPrefix: String,
): RecapReleases? {
    val thisYear = versions.mapValues { (_, list) -> list.filter { it.datePublished?.startsWith(yearPrefix) == true } }
        .filterValues { it.isNotEmpty() }
    if (thisYear.isEmpty()) return null
    val (topId, topVersions) = thisYear.maxBy { (_, list) -> list.size }
    val all = thisYear.values.flatten()
    return RecapReleases(
        versionCount = all.size,
        projectCount = thisYear.size,
        mostUpdated = projects.firstOrNull { it.id == topId },
        mostUpdatedCount = topVersions.size,
        loaders = all.flatMap { it.loaders }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key },
        gameVersionCount = all.flatMap { it.gameVersions }.distinct().size,
    )
}

private const val TOP_PROJECTS = 5
