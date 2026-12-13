package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnalyticsMissingDataTest {
    private fun point(downloads: Double = 0.0, views: Double = 0.0) =
        AnalyticsPoint(startTime = "", metrics = AnalyticsMetrics(downloads = downloads, views = views))

    private fun report(
        points: List<AnalyticsPoint>,
        previous: List<AnalyticsPoint> = points,
        coreStatus: Int = 200,
    ) = AnalyticsReport(points = points, previousPoints = previous, coreStatus = coreStatus, revenueStatus = 200)

    @Test
    fun anAnswerWithNoSlicesIsMissingData() {
        assertTrue(report(points = emptyList()).looksLikeMissingData(periodDays = 30, lifetimeDownloads = 10))
    }

    @Test
    fun silenceOnAnEstablishedPortfolioIsMissingData() {
        val silent = List(30) { point() }
        assertTrue(report(silent).looksLikeMissingData(periodDays = 30, lifetimeDownloads = 150_000))
    }

    @Test
    fun silenceOnASmallPortfolioIsBelievable() {
        val silent = List(30) { point() }
        assertFalse(report(silent).looksLikeMissingData(periodDays = 30, lifetimeDownloads = 40))
    }

    @Test
    fun anyActivityIsRealData() {
        val quiet = List(29) { point() } + point(views = 3.0)
        assertFalse(report(quiet).looksLikeMissingData(periodDays = 30, lifetimeDownloads = 150_000))
    }

    @Test
    fun aQuietDayIsBelievableOnTheHourlyRange() {
        val silent = List(24) { point() }
        assertFalse(
            report(silent).looksLikeMissingData(periodDays = AnalyticsRange.LAST_24_HOURS, lifetimeDownloads = 150_000),
        )
    }

    @Test
    fun aFailedAnswerIsAlreadyReportedAsFailed() {
        assertFalse(report(emptyList(), coreStatus = 500).looksLikeMissingData(periodDays = 30, lifetimeDownloads = 10))
    }
}
