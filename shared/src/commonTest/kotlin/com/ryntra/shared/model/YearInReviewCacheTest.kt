package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class YearInReviewCacheTest {
    private fun recap(year: Int, isComplete: Boolean) = YearInReview(
        year = year,
        isComplete = isComplete,
        periodEnd = "$year-12-13",
        username = "dev",
        avatarUrl = null,
        totals = AnalyticsMetrics(downloads = 120.0),
        isRevenueAvailable = false,
        previousTotals = null,
        months = listOf(RecapMonth(1, 120.0, 300.0)),
        topProjects = emptyList(),
        releases = null,
        newProjects = emptyList(),
        followers = 3,
        lifetimeDownloads = 500,
        withdrawn = null,
    )

    private fun millis(iso: String) = Instant.parse(iso).toEpochMilliseconds()
    private val hour = 60 * 60 * 1000L

    @Test
    fun aStoryRoundTrips() {
        val story = recap(2026, isComplete = false)
        val text = YearInReviewCache.encode(story, "u", millis("2026-12-13T10:00:00Z"))
        assertEquals(story, YearInReviewCache.decode(text, "u", millis("2026-12-13T11:00:00Z")))
    }

    @Test
    fun aRunningYearGoesStaleAfterHalfADay() {
        val saved = millis("2026-12-13T10:00:00Z")
        val text = YearInReviewCache.encode(recap(2026, isComplete = false), "u", saved)
        assertNull(YearInReviewCache.decode(text, "u", saved + 13 * hour))
    }

    @Test
    fun aSettledFinishedYearIsKeptForGood() {
        val saved = millis("2027-01-20T10:00:00Z")
        val text = YearInReviewCache.encode(recap(2026, isComplete = true), "u", saved)
        assertEquals(2026, YearInReviewCache.decode(text, "u", saved + 400 * 24 * hour)?.year)
    }

    @Test
    fun aYearSavedRightAfterItEndedIsRebuiltOnceModrinthCatchesUp() {
        val saved = millis("2027-01-01T06:00:00Z")
        val text = YearInReviewCache.encode(recap(2026, isComplete = true), "u", saved)
        assertNull(YearInReviewCache.decode(text, "u", saved + 13 * hour))
    }

    @Test
    fun anotherAccountsStoryIsIgnored() {
        val saved = millis("2026-12-13T10:00:00Z")
        val text = YearInReviewCache.encode(recap(2026, isComplete = false), "u", saved)
        assertNull(YearInReviewCache.decode(text, "someone-else", saved))
    }

    @Test
    fun aDamagedFileIsIgnored() {
        assertNull(YearInReviewCache.decode("{not json", "u", 0))
    }
}
