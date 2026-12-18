package com.ryntra.shared.app

import com.ryntra.shared.data.DashboardRepository
import com.ryntra.shared.model.AnalyticsQuery
import com.ryntra.shared.model.AnalyticsReport
import com.ryntra.shared.model.AnalyticsStatus
import com.ryntra.shared.model.Dashboard
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.ProjectMember
import com.ryntra.shared.model.ProjectVersion
import com.ryntra.shared.model.RecapWindow
import com.ryntra.shared.model.WalletReport
import com.ryntra.shared.model.YearInReview
import com.ryntra.shared.model.buildYearInReview
import com.ryntra.shared.model.recapMonthWindows
import com.ryntra.shared.model.recapOwnership
import com.ryntra.shared.model.recapPreviousWindow
import com.ryntra.shared.network.ApiException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Fetches everything a [YearInReview] is built from. Each calendar month is its own
 * analytics request, one slice wide, so a month's figures are exactly that month's.
 * A month whose core figures cannot be read fails the whole story: a year with a hole
 * in it would quietly undercount.
 */
internal class YearInReviewLoader(private val repository: DashboardRepository) {

    @OptIn(ExperimentalTime::class)
    suspend fun load(year: Int, dashboard: Dashboard, token: String): YearInReview = coroutineScope {
        val now = Clock.System.now()
        val windows = recapMonthWindows(year, now)
        require(windows.isNotEmpty()) { "The year $year has not started yet." }
        val gate = Semaphore(PARALLEL_REQUESTS)
        val versions = async { loadVersions(dashboard, gate, token) }
        val wallet = async { loadWallet(token) }

        // Analytics cover the projects that are the creator's own, so the team rosters come
        // first; a project they only help on would otherwise lend them its downloads.
        val ownership = recapOwnership(dashboard.account, dashboard.projects, dashboard.organizations, loadTeams(dashboard, token))
        val owned = dashboard.projects.filter { it.id in ownership.ownedIds }
        val projectIds = owned.map { it.id }

        val months = if (owned.isEmpty()) {
            emptyList()
        } else {
            windows.mapIndexed { index, window ->
                async {
                    gate.withPermit { index + 1 to loadMonth(window, owned, token) }
                }
            }
        }
        val previous = async {
            recapPreviousWindow(windows)?.takeIf { owned.isNotEmpty() }?.let { window ->
                gate.withPermit { repository.loadAnalytics(window.toQuery(projectIds), token) }
            }
        }

        val monthReports = months.awaitAll()
        val failed = monthReports.firstOrNull { (_, report) -> !report.isCoreAvailable }
        if (failed != null) {
            throw ApiException(failed.second.coreStatus, "Modrinth did not return analytics for month ${failed.first}.")
        }

        val yearEnd = Instant.parse("${year + 1}-01-01T00:00:00Z")
        val isComplete = now >= yearEnd
        buildYearInReview(
            year = year,
            periodEnd = if (isComplete) "$year-12-31" else now.toString().take(10),
            isComplete = isComplete,
            dashboard = dashboard,
            ownership = ownership,
            months = monthReports,
            previous = previous.await(),
            versions = versions.await(),
            wallet = wallet.await(),
        )
    }

    // Same rule as the analytics screen: an empty answer is asked for once more before
    // it is believed, and a still-silent month counts as missing. Only projects already
    // out when the month began count towards "should have had downloads", so a quiet
    // January before the first release is taken at its word.
    private suspend fun loadMonth(window: RecapWindow, projects: List<Project>, token: String): AnalyticsReport {
        val query = window.toQuery(projects.map { it.id })
        val lifetimeDownloads = projects
            .filter { project -> project.published?.let { it < window.start } == true }
            .sumOf { it.downloads }
        val first = repository.loadAnalytics(query, token)
        if (!first.looksLikeMissingData(query.periodDays, lifetimeDownloads)) return first
        delay(MISSING_DATA_RETRY_DELAY)
        val second = repository.loadAnalytics(query, token)
        return if (second.looksLikeMissingData(query.periodDays, lifetimeDownloads)) {
            second.copy(coreStatus = AnalyticsStatus.NO_DATA)
        } else {
            second
        }
    }

    /** Null when any project's versions failed: a partial count would understate the year. */
    private suspend fun loadVersions(
        dashboard: Dashboard,
        gate: Semaphore,
        token: String,
    ): Map<String, List<ProjectVersion>>? = coroutineScope {
        val requests = dashboard.projects.map { project ->
            async {
                gate.withPermit {
                    try {
                        project.id to repository.loadProjectVersions(project.id, token)
                    } catch (e: ApiException) {
                        null
                    }
                }
            }
        }
        val loaded = requests.awaitAll()
        if (loaded.any { it == null }) null else loaded.filterNotNull().toMap()
    }

    /** Null when the rosters could not be read; every project then counts as the creator's. */
    private suspend fun loadTeams(dashboard: Dashboard, token: String): List<List<ProjectMember>>? {
        val teamIds = dashboard.projects.mapNotNull { it.team?.takeIf(String::isNotBlank) }
        if (teamIds.isEmpty()) return emptyList()
        return try {
            repository.loadTeams(teamIds, token)
        } catch (e: ApiException) {
            null
        }
    }

    private suspend fun loadWallet(token: String): WalletReport? =
        try {
            repository.loadWallet(token)
        } catch (e: ApiException) {
            null
        }

    private fun RecapWindow.toQuery(projectIds: List<String>) = AnalyticsQuery(
        startTime = start,
        endTime = end,
        slices = 1,
        projectIds = projectIds,
        periodDays = days,
    )

    private companion object {
        // A creator with dozens of projects would otherwise open dozens of connections at once.
        const val PARALLEL_REQUESTS = 4
        val MISSING_DATA_RETRY_DELAY = 2.seconds
    }
}
