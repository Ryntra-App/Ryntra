package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class YearInReviewTest {
    private val sodium = Project(id = "a", title = "Sodium", downloads = 10_000, followers = 40, published = "2024-03-01T00:00:00Z")
    private val lamp = Project(id = "b", title = "Lamp", downloads = 900, followers = 5, published = "2026-06-10T00:00:00Z")
    private val dashboard = Dashboard(Account(id = "u", username = "dev"), listOf(sodium, lamp), emptyList())

    private fun month(a: Double, b: Double, revenueStatus: Int = 200, revenue: Double = 0.0) = AnalyticsReport(
        points = listOf(
            AnalyticsPoint(
                startTime = "",
                metrics = AnalyticsMetrics(downloads = a + b, views = 10.0),
                projects = mapOf("a" to AnalyticsMetrics(downloads = a), "b" to AnalyticsMetrics(downloads = b)),
            ),
        ),
        revenuePoints = listOf(AnalyticsPoint(startTime = "", metrics = AnalyticsMetrics(revenue = revenue))),
        coreStatus = 200,
        revenueStatus = revenueStatus,
    )

    private fun version(projectId: String, date: String, loaders: List<String>, games: List<String> = listOf("1.21")) =
        ProjectVersion(
            id = date,
            projectId = projectId,
            name = date,
            versionNumber = date,
            loaders = loaders,
            gameVersions = games,
            datePublished = date,
        )

    private fun build(
        months: List<Pair<Int, AnalyticsReport>> = listOf(1 to month(100.0, 0.0), 7 to month(300.0, 600.0)),
        previous: AnalyticsReport? = null,
        versions: Map<String, List<ProjectVersion>>? = emptyMap(),
        wallet: WalletReport? = null,
    ) = buildYearInReview(2026, "2026-12-13", false, dashboard, months, previous, versions, wallet)

    @Test
    fun monthsAddUpToTheYear() {
        val story = build()
        assertEquals(1000.0, story.totals.downloads)
        assertEquals(7, story.busiestMonth?.month)
    }

    @Test
    fun topProjectsAreRankedByThisYearNotLifetime() {
        val story = build()
        assertEquals(listOf("b", "a"), story.topProjects.map { it.project.id })
        assertEquals(0.6, story.topProjects.first().share)
    }

    @Test
    fun revenueIsUnavailableWhenAnyMonthMissedIt() {
        val story = build(months = listOf(1 to month(1.0, 0.0, revenue = 5.0), 2 to month(1.0, 0.0, revenueStatus = 500)))
        assertFalse(story.isRevenueAvailable)
    }

    @Test
    fun onlyThisYearsVersionsCount() {
        val versions = mapOf(
            "a" to listOf(
                version("a", "2025-12-30T00:00:00Z", listOf("forge")),
                version("a", "2026-02-01T00:00:00Z", listOf("fabric", "quilt")),
                version("a", "2026-05-01T00:00:00Z", listOf("fabric"), listOf("1.21", "1.21.1")),
            ),
            "b" to listOf(version("b", "2026-06-10T00:00:00Z", listOf("neoforge"))),
        )
        val releases = build(versions = versions).releases!!
        assertEquals(3, releases.versionCount)
        assertEquals(2, releases.projectCount)
        assertEquals("a", releases.mostUpdated?.id)
        assertEquals("fabric", releases.loaders.first())
        assertEquals(2, releases.gameVersionCount)
    }

    @Test
    fun versionsThatFailedToLoadLeaveTheCardOut() {
        assertNull(build(versions = null).releases)
    }

    @Test
    fun newProjectsArePublishedThisYear() {
        assertEquals(listOf("b"), build().newProjects.map { it.id })
    }

    @Test
    fun comparisonNeedsALoadedPreviousYear() {
        assertNull(build(previous = AnalyticsReport(coreStatus = 500)).downloadsChangePercent())
        val story = build(previous = month(250.0, 250.0))
        assertEquals(100.0, story.downloadsChangePercent())
    }

    @Test
    fun cancelledWithdrawalsAreNotCounted() {
        val wallet = WalletReport(
            historyStatus = 200,
            transactions = listOf(
                WalletTransaction(WalletTransactionKind.Withdrawal, "2026-03-01T00:00:00Z", 50.0, status = PayoutStatus.Success),
                WalletTransaction(WalletTransactionKind.Withdrawal, "2026-04-01T00:00:00Z", 20.0, status = PayoutStatus.Cancelled),
                WalletTransaction(WalletTransactionKind.Withdrawal, "2025-04-01T00:00:00Z", 70.0, status = PayoutStatus.Success),
                WalletTransaction(WalletTransactionKind.Income, "2026-04-01T00:00:00Z", 90.0),
            ),
        )
        assertEquals(50.0, build(wallet = wallet).withdrawn)
        assertNull(build(wallet = WalletReport(historyStatus = 500)).withdrawn)
    }

    @Test
    fun monthWindowsStopAtNow() {
        val windows = recapMonthWindows(2026, Instant.parse("2026-03-15T12:00:00Z"))
        assertEquals(3, windows.size)
        assertEquals("2026-02-01T00:00:00Z", windows[1].start)
        assertEquals("2026-03-01T00:00:00Z", windows[1].end)
        assertEquals("2026-03-15T12:00:00Z", windows[2].end)
        assertEquals(28, windows[1].days)
    }

    @Test
    fun previousWindowIsTheSameStretchAYearBack() {
        val windows = recapMonthWindows(2024, Instant.parse("2024-02-29T08:00:00Z"))
        val previous = recapPreviousWindow(windows)!!
        assertEquals("2023-01-01T00:00:00Z", previous.start)
        assertEquals("2023-02-28T08:00:00Z", previous.end)
    }

    @Test
    fun januaryStillLooksBackAtLastYear() {
        assertEquals(2025, recapYearFor("2026-01-20"))
        assertEquals(2026, recapYearFor("2026-12-13"))
        assertTrue(isRecapSeason("2026-12-01"))
        assertFalse(isRecapSeason("2026-11-30"))
    }
}
