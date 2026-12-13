package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnalyticsResolutionTest {
    @Test
    fun shortRangesKeepOneSliceADay() {
        assertEquals(7, AnalyticsResolution.slicesPerPeriod(7))
        assertEquals(30, AnalyticsResolution.slicesPerPeriod(30))
        assertEquals(1, AnalyticsResolution.daysPerSlice(30))
    }

    @Test
    fun longRangesUseMultiDayBuckets() {
        assertEquals(45, AnalyticsResolution.slicesPerPeriod(90))
        assertEquals(2, AnalyticsResolution.daysPerSlice(90))
        assertEquals(45, AnalyticsResolution.slicesPerPeriod(180))
        assertEquals(4, AnalyticsResolution.daysPerSlice(180))
    }

    @Test
    fun theLastDayIsSlicedByTheHour() {
        assertEquals(24, AnalyticsResolution.slicesPerPeriod(AnalyticsRange.LAST_24_HOURS))
        assertEquals(0, AnalyticsResolution.daysPerSlice(AnalyticsRange.LAST_24_HOURS))
        assertTrue(AnalyticsRange.isHourly(AnalyticsRange.LAST_24_HOURS))
        assertTrue(AnalyticsRange.all.drop(1).none(AnalyticsRange::isHourly))
    }

    @Test
    fun everyBucketSpansTheSameNumberOfDays() {
        (2..365).forEach { rangeDays ->
            val slices = AnalyticsResolution.slicesPerPeriod(rangeDays)
            assertEquals(0, rangeDays % slices, "range $rangeDays split into $slices slices")
        }
    }
}
