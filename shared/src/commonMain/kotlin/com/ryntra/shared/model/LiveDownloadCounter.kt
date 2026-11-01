package com.ryntra.shared.model

import kotlin.math.ln
import kotlin.math.max
import kotlin.random.Random

data class LiveTotals(
    val downloads: Long,
    val followers: Long,
)

/**
 * The number on the live download screen, kept the way realtime subscriber counters do it.
 *
 * Modrinth recounts downloads in batches, so the real total moves in steps minutes apart.
 * Between those steps this counter adds single downloads at random intervals around the
 * recent rate, which reads like real traffic rather than a metronome. When the real total
 * arrives it wins: a higher one is caught up to at once, and a lower one is never shown;
 * the counter just stops until the real total passes it. The estimate is also not allowed
 * to run more than [maxLead] downloads ahead of the last confirmed total.
 *
 * Time is the caller's: it asks [nextTickDelayMillis], waits, then calls [tick]. That keeps
 * this class free of clocks and coroutines, so Swift and tests drive it the same way.
 */
class LiveDownloadCounter(
    initialTotal: Long,
    ratePerSecond: Double,
    private val random: Random = Random.Default,
) {
    /** For Swift, which does not see Kotlin's default arguments. */
    constructor(initialTotal: Long, ratePerSecond: Double) : this(initialTotal, ratePerSecond, Random.Default)

    /** What the screen shows. Never decreases. */
    var displayed: Long = initialTotal
        private set

    /** The last total Modrinth reported. */
    var confirmed: Long = initialTotal
        private set

    var ratePerSecond: Double = ratePerSecond.coerceAtLeast(0.0)
        private set

    private val sessionStart = initialTotal

    /** Downloads counted since the screen opened. */
    val sessionGain: Long
        get() = displayed - sessionStart

    /** Two minutes of traffic, and never fewer than three downloads. */
    val maxLead: Long
        get() = max(MIN_LEAD, (ratePerSecond * LEAD_SECONDS).toLong())

    val isAheadOfModrinth: Boolean
        get() = displayed - confirmed >= maxLead

    /**
     * Milliseconds until the next estimated download: an exponential wait, as arrivals of
     * independent downloads are. Null when there is nothing to estimate, either because the
     * project has no recent downloads or because the estimate already leads by [maxLead].
     */
    fun nextTickDelayMillis(): Long? {
        if (ratePerSecond <= 0.0 || isAheadOfModrinth) return null
        val uniform = random.nextDouble().coerceAtLeast(1e-9)
        val seconds = -ln(uniform) / ratePerSecond
        return (seconds * 1000).toLong().coerceIn(MIN_DELAY_MILLIS, MAX_DELAY_MILLIS)
    }

    /** Counts one estimated download unless the estimate already leads too far. */
    fun tick(): Long {
        if (!isAheadOfModrinth) displayed += 1
        return displayed
    }

    /** Takes Modrinth's real total. Returns the number to show, which never goes down. */
    fun confirm(actualTotal: Long): Long {
        confirmed = actualTotal
        if (actualTotal > displayed) displayed = actualTotal
        return displayed
    }

    fun updateRate(perSecond: Double) {
        ratePerSecond = perSecond.coerceAtLeast(0.0)
    }

    companion object {
        private const val MIN_LEAD = 3L
        private const val LEAD_SECONDS = 120.0
        private const val MIN_DELAY_MILLIS = 250L
        private const val MAX_DELAY_MILLIS = 10 * 60 * 1000L

        /** How often the live screen asks Modrinth for the real total. */
        const val REFRESH_MILLIS = 30_000L

        /** How often the download rate is recomputed from analytics. */
        const val RATE_REFRESH_MILLIS = 10 * 60 * 1000L

        /**
         * Downloads per second from the last day of hourly analytics, leaning on the last six
         * hours so a quiet night or an update spike shows up, while the whole day steadies
         * it. With [projectId] only that project's share counts.
         */
        fun rateFrom(report: AnalyticsReport, projectId: String? = null): Double {
            val hourly = report.points.map { point ->
                if (projectId == null) point.metrics.downloads else point.projects[projectId]?.downloads ?: 0.0
            }
            if (hourly.isEmpty()) return 0.0
            val day = hourly.sum() / (hourly.size * SECONDS_PER_HOUR)
            val recentHours = hourly.takeLast(RECENT_HOURS)
            val recent = recentHours.sum() / (recentHours.size * SECONDS_PER_HOUR)
            return if (recent > 0.0) RECENT_WEIGHT * recent + (1 - RECENT_WEIGHT) * day else day
        }

        private const val SECONDS_PER_HOUR = 3600.0
        private const val RECENT_HOURS = 6
        private const val RECENT_WEIGHT = 0.6
    }
}
