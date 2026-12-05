package com.ryntra.shared.model

import kotlinx.serialization.json.Json

/**
 * The on-disk form of the last dashboard a client saw, so the next launch can show it
 * while the fresh one loads. Unknown keys are ignored and a copy that no longer parses is
 * treated as absent: the cache is only ever a head start, never the source of truth.
 */
object DashboardCacheCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(dashboard: Dashboard): String = json.encodeToString(Dashboard.serializer(), dashboard)

    fun decode(text: String): Dashboard? = try {
        json.decodeFromString(Dashboard.serializer(), text)
    } catch (_: IllegalArgumentException) {
        null
    }
}
