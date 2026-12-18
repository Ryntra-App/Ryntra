package com.ryntra.shared.model

import kotlinx.serialization.Serializable

data class AnalyticsQuery(
    val startTime: String,
    val endTime: String,
    val slices: Int,
    val projectIds: List<String>,
    val currentStartTime: String = startTime,
    val currentSlices: Int = slices,
    /**
     * Days in the current period. Once long ranges share a slice count (see
     * [AnalyticsResolution]) the slices alone no longer tell 90 days from 180, so the
     * span has to travel with the query.
     */
    val periodDays: Int,
)

/**
 * Statuses an analytics report carries when Modrinth never produced an HTTP answer.
 *
 * They used to share a single 0, so a request that simply timed out on a long range was
 * reported to the user as a response that could not be read.
 */
object AnalyticsStatus {
    const val DECODE_FAILED = 0
    const val UNREACHABLE = -1
    const val TIMED_OUT = 408

    /**
     * Modrinth answered with success but no figures for projects that are known to be
     * downloaded. Its analytics backend does that while it catches up; showing the
     * answer would read as a real zero, so it is reported as missing instead.
     */
    const val NO_DATA = -2

    /** Revenue is booked once a day, so the hourly range has none to show. */
    const val DAILY_ONLY = -3
}

/**
 * How finely a range is sliced for Modrinth.
 *
 * Every slice comes back as one object per project per metric, and the range is asked
 * for twice over to compare against the previous period. At one slice a day, 180 days
 * was 360 slices before revenue doubled it again — tens of thousands of objects for a
 * chart a phone draws a few dozen points wide. Long ranges therefore use whole-day
 * buckets of several days. The count always divides the range so every bucket spans
 * the same number of days, which is what the charts rely on to label them.
 */
object AnalyticsResolution {
    private const val MAX_SLICES_PER_PERIOD = 45
    private const val HOURS_PER_DAY = 24

    /** The last 24 hours come back hour by hour; every longer range in whole days. */
    fun slicesPerPeriod(rangeDays: Int): Int {
        require(rangeDays > 0) { "An analytics range must span at least one day." }
        if (AnalyticsRange.isHourly(rangeDays)) return HOURS_PER_DAY
        var slices = minOf(rangeDays, MAX_SLICES_PER_PERIOD)
        while (rangeDays % slices != 0) slices--
        return slices
    }

    /** Days one slice covers; the hourly range has none, its slices are an hour each. */
    fun daysPerSlice(rangeDays: Int): Int =
        if (AnalyticsRange.isHourly(rangeDays)) 0 else rangeDays / slicesPerPeriod(rangeDays)
}

/**
 * The ranges the analytics screens offer, in days. The shortest one, a single day, is
 * shown as the last 24 hours in hourly points: recent activity matters more to creators
 * than a one-point day.
 */
object AnalyticsRange {
    const val LAST_24_HOURS = 1

    val all: List<Int> = listOf(LAST_24_HOURS, 7, 30, 90, 180)

    fun isHourly(rangeDays: Int): Boolean = rangeDays == LAST_24_HOURS

    fun isSupported(rangeDays: Int): Boolean = rangeDays in all
}

@Serializable
data class AnalyticsMetrics(
    val downloads: Double = 0.0,
    val views: Double = 0.0,
    val playtimeSeconds: Double = 0.0,
    val revenue: Double = 0.0,
) {
    operator fun plus(other: AnalyticsMetrics) = AnalyticsMetrics(
        downloads = downloads + other.downloads,
        views = views + other.views,
        playtimeSeconds = playtimeSeconds + other.playtimeSeconds,
        revenue = revenue + other.revenue,
    )
}

/** One day of booked revenue: the day's start, its total, and each project's share. */
data class BookedRevenueDay(
    val startTime: String,
    val total: Double,
    val projects: Map<String, Double> = emptyMap(),
) {
    /** The day's revenue for [projectId], or for every project when it is null. */
    fun revenueFor(projectId: String?): Double = if (projectId == null) total else projects[projectId] ?: 0.0
}

data class AnalyticsPoint(
    val startTime: String,
    val metrics: AnalyticsMetrics,
    val projects: Map<String, AnalyticsMetrics> = emptyMap(),
)

data class AnalyticsProjectEvent(
    val projectId: String,
    val timestamp: String,
    val kind: String,
    val versionId: String? = null,
    val versionName: String? = null,
    val versionNumber: String? = null,
    val statusFrom: String? = null,
    val statusTo: String? = null,
)

data class AnalyticsReport(
    val points: List<AnalyticsPoint> = emptyList(),
    val revenuePoints: List<AnalyticsPoint> = emptyList(),
    val previousPoints: List<AnalyticsPoint> = emptyList(),
    val previousRevenuePoints: List<AnalyticsPoint> = emptyList(),
    val events: List<AnalyticsProjectEvent> = emptyList(),
    val periodStartTime: String = "",
    val periodEndTime: String = "",
    val coreStatus: Int = 0,
    val revenueStatus: Int = 0,
    /**
     * On the hourly range, which has no revenue of its own, the most recent day Modrinth
     * has already booked revenue for. Null on daily ranges and when no recent day has any.
     */
    val latestBookedRevenue: BookedRevenueDay? = null,
) {
    val isCoreAvailable: Boolean get() = coreStatus in 200..299
    val isRevenueAvailable: Boolean get() = revenueStatus in 200..299
    val totals: AnalyticsMetrics get() = points.fold(AnalyticsMetrics()) { total, point -> total + point.metrics }
    val previousTotals: AnalyticsMetrics
        get() = previousPoints.fold(AnalyticsMetrics()) { total, point -> total + point.metrics }
    val revenueTotal: Double get() = revenuePoints.sumOf { it.metrics.revenue }

    /**
     * Revenue to draw. Modrinth books a day only once it is over, so the slice holding
     * today always read zero and pulled the end of the line to the floor; a zero last
     * slice is left off the chart. Totals still count every slice.
     */
    val chartRevenuePoints: List<AnalyticsPoint>
        get() = if (revenuePoints.lastOrNull()?.metrics?.revenue == 0.0) revenuePoints.dropLast(1) else revenuePoints
    val previousRevenueTotal: Double get() = previousRevenuePoints.sumOf { it.metrics.revenue }
    val periodTotals: AnalyticsMetrics get() = totals.copy(revenue = revenueTotal)
    val previousPeriodTotals: AnalyticsMetrics get() = previousTotals.copy(revenue = previousRevenueTotal)

    fun projectMetrics(projectId: String): AnalyticsMetrics {
        return metricsForProject(projectId, points, revenuePoints)
    }

    fun previousProjectMetrics(projectId: String): AnalyticsMetrics {
        return metricsForProject(projectId, previousPoints, previousRevenuePoints)
    }

    fun percentageChange(current: Double, previous: Double): Double = when {
        previous == 0.0 && current == 0.0 -> 0.0
        previous == 0.0 -> 100.0
        else -> ((current - previous) / previous) * 100.0
    }

    /**
     * True when this answer is too empty to be real: nothing at all came back, or a
     * daily range shows no downloads and no views in either period for projects with
     * [lifetimeDownloads] of history. The hourly range is left alone, since a quiet day
     * is believable there.
     */
    fun looksLikeMissingData(periodDays: Int, lifetimeDownloads: Long): Boolean {
        if (!isCoreAvailable || AnalyticsRange.isHourly(periodDays) || lifetimeDownloads <= 0) return false
        if (points.isEmpty()) return true
        val current = totals
        val previous = previousTotals
        val isSilent = current.downloads == 0.0 && current.views == 0.0 &&
            previous.downloads == 0.0 && previous.views == 0.0
        return isSilent && lifetimeDownloads >= ESTABLISHED_DOWNLOADS
    }

    private fun metricsForProject(
        projectId: String,
        corePoints: List<AnalyticsPoint>,
        projectRevenuePoints: List<AnalyticsPoint>,
    ): AnalyticsMetrics {
        val core = corePoints.fold(AnalyticsMetrics()) { total, point ->
            total + point.projects.getOrElse(projectId) { AnalyticsMetrics() }
        }
        val revenue = projectRevenuePoints.sumOf { point -> point.projects[projectId]?.revenue ?: 0.0 }
        return core.copy(revenue = revenue)
    }

    private companion object {
        // Below this a fortnight with no downloads and no views is plausible.
        const val ESTABLISHED_DOWNLOADS = 1_000L
    }
}
