package com.ryntra.shared.model

import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Where a platform keeps finished stories between launches: a file per key in its own
 * cache folder. Each story takes some forty requests to build, so it is worth keeping.
 */
interface YearInReviewStore {
    fun read(key: String): String?

    fun write(key: String, value: String)
}

@Serializable
private class CachedYearInReview(
    val format: Int,
    val accountId: String,
    val savedAtMillis: Long,
    val recap: YearInReview,
)

/**
 * How long a stored story stays good. A finished year never changes again, so once it has
 * had a few days for Modrinth's late analytics to settle it is kept for good. A year still
 * running gains a day of figures every day, so it is rebuilt after half a day.
 */
object YearInReviewCache {
    // Bumped whenever YearInReview changes shape, so older files are rebuilt rather than misread
    private const val FORMAT = 2
    private const val HOUR_MILLIS = 60 * 60 * 1000L
    private const val RUNNING_YEAR_LIFETIME = 12 * HOUR_MILLIS
    private const val SETTLING_MILLIS = 3 * 24 * HOUR_MILLIS

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun key(accountId: String, year: Int): String = "year-in-review-$accountId-$year"

    fun encode(recap: YearInReview, accountId: String, nowMillis: Long): String =
        json.encodeToString(CachedYearInReview.serializer(), CachedYearInReview(FORMAT, accountId, nowMillis, recap))

    /** The stored story when it belongs to [accountId] and is still fresh at [nowMillis]. */
    fun decode(text: String, accountId: String, nowMillis: Long): YearInReview? {
        val cached = try {
            json.decodeFromString(CachedYearInReview.serializer(), text)
        } catch (_: SerializationException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (cached.format != FORMAT || cached.accountId != accountId) return null
        val age = nowMillis - cached.savedAtMillis
        if (age < 0) return null
        return cached.recap.takeIf { isFresh(it, cached.savedAtMillis, age) }
    }

    private fun isFresh(recap: YearInReview, savedAtMillis: Long, age: Long): Boolean {
        if (!recap.isComplete) return age < RUNNING_YEAR_LIFETIME
        val settledAt = yearEndMillis(recap.year) + SETTLING_MILLIS
        return savedAtMillis >= settledAt || age < RUNNING_YEAR_LIFETIME
    }

    @OptIn(ExperimentalTime::class)
    private fun yearEndMillis(year: Int): Long = Instant.parse("${year + 1}-01-01T00:00:00Z").toEpochMilliseconds()
}
