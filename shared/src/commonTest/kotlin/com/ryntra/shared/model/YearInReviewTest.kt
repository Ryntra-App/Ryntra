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
    private val lamp = Project(id = "b", title = "Lamp", downloads = 900, followers = 5, published = "2026-06-10T00:00:00Z", status = "approved")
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

    private fun version(
        projectId: String,
        date: String,
        loaders: List<String>,
        games: List<String> = listOf("1.21"),
        author: String = "u",
    ) =
        ProjectVersion(
            id = date,
            projectId = projectId,
            authorId = author,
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
        ownership: RecapOwnership = RecapOwnership(setOf("a", "b"), emptyMap()),
    ) = buildYearInReview(2026, "2026-12-13", false, dashboard, ownership, months, previous, versions, wallet)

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
    fun newProjectsAreTheOnesThatCameOutThisYear() {
        assertEquals(listOf("b"), build().newProjects.map { it.project.id })
    }

    @Test
    fun draftsAndProjectsInReviewAreNotNewProjects() {
        val draft = Project(id = "d", title = "Draft", status = "draft", published = "2026-05-01T00:00:00Z")
        val queued = Project(id = "q", title = "Queued", status = "processing", published = "2026-05-01T00:00:00Z")
        val approvedThisYear = Project(id = "y", title = "Out", status = "approved", published = "2025-11-01T00:00:00Z", approved = "2026-01-04T00:00:00Z")
        val dashboard = Dashboard(Account(id = "u", username = "dev"), listOf(draft, queued, approvedThisYear), emptyList())
        val story = buildYearInReview(
            2026, "2026-12-13", false, dashboard, RecapOwnership(setOf("d", "q", "y"), emptyMap()),
            emptyList(), null, emptyMap(), null,
        )
        assertEquals(listOf("y"), story.newProjects.map { it.project.id })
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

    @Test
    fun onlyVersionsYouUploadedCount() {
        val versions = mapOf(
            "a" to listOf(
                version("a", "2026-02-01T00:00:00Z", listOf("fabric")),
                version("a", "2026-03-01T00:00:00Z", listOf("fabric"), author = "teammate"),
            ),
        )
        assertEquals(1, build(versions = versions).releases!!.versionCount)
    }

    @Test
    fun projectsYouOnlyHelpOnAreContributionsNotYourFigures() {
        val versions = mapOf("b" to listOf(version("b", "2026-06-10T00:00:00Z", listOf("fabric"))))
        val story = build(versions = versions, ownership = RecapOwnership(setOf("a"), mapOf("b" to "Designer")))

        assertEquals(listOf("a"), story.topProjects.map { it.project.id })
        assertEquals(10_000, story.lifetimeDownloads)
        assertTrue(story.newProjects.isEmpty())
        val contribution = story.contributions.single()
        assertEquals("b", contribution.project.id)
        assertEquals("Designer", contribution.role)
        assertEquals(1, contribution.versionCount)
    }

    @Test
    fun ownershipFollowsTeamAndOrganizationOwners() {
        val me = Account(id = "u", username = "dev")
        val own = Project(id = "own", title = "Own", team = "t1")
        val helped = Project(id = "helped", title = "Helped", team = "t2")
        val orgProject = Project(id = "org", title = "Org", team = "t3", organization = "o1")
        val organization = Organization(id = "o1", slug = "o", name = "O", members = listOf(ProjectMember(me, teamId = "ot", isOwner = true)))
        val teams = listOf(
            listOf(ProjectMember(me, teamId = "t1", isOwner = true)),
            listOf(ProjectMember(me, teamId = "t2", role = "Designer")),
        )

        val ownership = recapOwnership(me, listOf(own, helped, orgProject), listOf(organization), teams)

        assertEquals(setOf("own", "org"), ownership.ownedIds)
        assertEquals(mapOf("helped" to "Designer"), ownership.roles)
    }

    @Test
    fun unreadableRostersKeepEveryProject() {
        val me = Account(id = "u", username = "dev")
        val ownership = recapOwnership(me, listOf(Project(id = "x", title = "X", team = "t")), emptyList(), teams = null)
        assertEquals(setOf("x"), ownership.ownedIds)
    }
}
