package com.ryntra.mobile.preferences

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/**
 * Recent Modrinth searches, persisted across launches. Same behaviour as the
 * Android DataStore version, kept as a plain JSON list file.
 */
class SearchHistoryStore(private val file: File = RyntraFiles.searchHistory) {

    private val mutableHistory = MutableStateFlow(read())

    val history: StateFlow<List<String>> = mutableHistory.asStateFlow()

    fun remember(query: String) {
        val normalized = query.trim()
        if (normalized.isEmpty()) return
        update { current ->
            (listOf(normalized) + current.filterNot { it.equals(normalized, ignoreCase = true) })
                .take(MAX_ENTRIES)
        }
    }

    fun forget(query: String) {
        update { current -> current.filterNot { it.equals(query.trim(), ignoreCase = true) } }
    }

    fun clear() {
        update { emptyList() }
    }

    private fun update(transform: (List<String>) -> List<String>) {
        val next = transform(mutableHistory.value)
        persist(next)
        mutableHistory.value = next
    }

    private fun persist(entries: List<String>) {
        runCatching {
            file.parentFile?.mkdirs()
            val payload = Json.encodeToString(entries)
            file.writeText(payload)
        }
    }

    private fun read(): List<String> = runCatching {
        Json.parseToJsonElement(file.readText())
            .let { it as kotlinx.serialization.json.JsonArray }
            .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
    }.getOrDefault(emptyList())

    private companion object {
        const val MAX_ENTRIES = 10
    }
}
