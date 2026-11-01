package com.ryntra.shared.model

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LiveDownloadCounterTest {
    @Test
    fun neverShowsALowerRealTotal() {
        val counter = LiveDownloadCounter(initialTotal = 1_000, ratePerSecond = 1.0, random = Random(1))
        repeat(5) { counter.tick() }
        assertEquals(1_005, counter.confirm(1_002))
        assertEquals(1_010, counter.confirm(1_010))
    }

    @Test
    fun estimateStopsOnceItLeadsTooFar() {
        val counter = LiveDownloadCounter(initialTotal = 0, ratePerSecond = 0.01, random = Random(1))
        repeat(10) { counter.tick() }
        assertEquals(counter.maxLead, counter.displayed)
        assertNull(counter.nextTickDelayMillis())
        counter.confirm(counter.displayed)
        assertTrue(counter.nextTickDelayMillis() != null)
    }

    @Test
    fun noRecentDownloadsMeansNoTicks() {
        assertNull(LiveDownloadCounter(initialTotal = 50, ratePerSecond = 0.0).nextTickDelayMillis())
    }

    @Test
    fun delaysAverageAroundTheRate() {
        val counter = LiveDownloadCounter(initialTotal = 0, ratePerSecond = 0.5, random = Random(7))
        val mean = (1..2_000).map { counter.nextTickDelayMillis()!! }.average()
        assertTrue(mean in 1_700.0..2_300.0, "mean delay was $mean")
    }

    @Test
    fun rateLeansOnTheLastSixHours() {
        val quiet = List(18) { AnalyticsPoint("h$it", AnalyticsMetrics(downloads = 0.0)) }
        val busy = List(6) { AnalyticsPoint("r$it", AnalyticsMetrics(downloads = 360.0)) }
        val rate = LiveDownloadCounter.rateFrom(AnalyticsReport(points = quiet + busy))
        // Recent 0.1/s weighted 0.6, day 0.025/s weighted 0.4.
        assertEquals(0.07, rate, absoluteTolerance = 1e-9)
    }

    @Test
    fun sessionGainCountsFromOpening() {
        val counter = LiveDownloadCounter(initialTotal = 200, ratePerSecond = 1.0)
        counter.confirm(260)
        assertEquals(60, counter.sessionGain)
    }
}
