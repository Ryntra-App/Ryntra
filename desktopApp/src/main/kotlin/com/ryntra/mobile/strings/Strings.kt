package com.ryntra.mobile.strings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.ryntra.mobile.R
import com.ryntra.mobile.preferences.AppLanguage
import java.io.InputStream
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Desktop replacement for androidx string resources.
 *
 * The Android app's strings.xml files are converted to JSON by
 * tools/strings-to-desktop.ps1; the JSON ships in the jar and is read
 * through the classpath, so string lookups work the same way packaged
 * and unpackaged. Ids are the stable ints generated into [R.string].
 */
object RyntraStrings {
    private val loadedLocales = mutableMapOf<String, Map<String, String>>()
    private val loadedPlurals = mutableMapOf<String, Map<String, Map<String, String>>>()

    /**
     * The locale non-composable helpers resolve against. The root shell keeps
     * it in sync with the selected language preference.
     */
    @Volatile
    var activeTag: String = "en"

    /** English is the fallback and the source of the generated id list. */
    private val english: Map<String, String> by lazy { load("en") }
    private val englishPlurals: Map<String, Map<String, String>> by lazy { loadPlurals("en") }

    private fun load(tag: String): Map<String, String> =
        loadedLocales.getOrPut(tag) {
            val stream: InputStream = requireNotNull(
                RyntraStrings::class.java.getResourceAsStream("/strings/$tag.json"),
            ) { "Missing string table for locale $tag" }
            stream.use { content ->
                Json.parseToJsonElement(content.readBytes().decodeToString())
                    .jsonObject
                    .mapValues { (_, value) -> value.jsonPrimitive.content }
            }
        }

    private fun loadPlurals(tag: String): Map<String, Map<String, String>> =
        loadedPlurals.getOrPut(tag) {
            val stream: InputStream? = RyntraStrings::class.java.getResourceAsStream("/strings/${tag}_plurals.json")
            stream?.use { content ->
                Json.parseToJsonElement(content.readBytes().decodeToString())
                    .jsonObject
                    .mapValues { (_, quantities) ->
                        quantities.jsonObject.mapValues { (_, text) -> text.jsonPrimitive.content }
                    }
            } ?: emptyMap()
        }

    /** Resolves [id] against the active locale, falling back to English, then to the key itself. */
    fun resolve(tag: String, id: Int): String {
        if (id <= 0) return ""
        val key = id.key ?: return ""
        val localized = if (tag == "en") english else {
            runCatching { load(tag) }.getOrDefault(english)
        }
        return localized[key] ?: english[key] ?: key
    }

    /** Resolves a plural for [count], matching Android's quantity selection for the locale. */
    fun resolvePlural(tag: String, id: Int, count: Int): String {
        if (id < PLURAL_BASE) return ""
        val key = R.plurals.keys.getOrNull(id - PLURAL_BASE) ?: return ""
        val quantities = if (tag == "en") englishPlurals else {
            runCatching { loadPlurals(tag) }.getOrDefault(englishPlurals)
        }
        val table = quantities[key] ?: englishPlurals[key] ?: return key
        val wanted = quantityFor(tag, count)
        return table[wanted]
            ?: table["other"]
            ?: table.values.firstOrNull()
            ?: key
    }

    /** Android's quantity categories, restricted to the ones the tables define. */
    private fun quantityFor(tag: String, count: Int): String = when (tag) {
        "ru" -> when {
            count % 10 == 1 && count % 100 != 11 -> "one"
            count % 10 in 2..4 && count % 100 !in 12..14 -> "few"
            else -> "many"
        }
        else -> if (count == 1) "one" else "other"
    }

    fun tagFor(language: AppLanguage): String = when (language) {
        AppLanguage.System -> systemLocaleTag
        AppLanguage.English -> "en"
        AppLanguage.Russian -> "ru"
    }

    private val systemLocaleTag: String
        get() = Locale.getDefault().language.lowercase().takeIf { it in KNOWN_TAGS } ?: "en"

    private val KNOWN_TAGS = setOf("en", "ru")

    private val Int.key: String?
        get() = R.string.keys.getOrNull(this - ID_BASE)
}

/** The locale the current composition resolves strings against. */
val LocalRyntraLocale = staticCompositionLocalOf { RyntraStrings.tagFor(AppLanguage.System) }

/** First generated id; 0 stays a sentinel for "no string", as on Android. */
const val ID_BASE = 1

/** Plurals live in their own id space starting here. */
private const val PLURAL_BASE = 10_001

/**
 * Same signature as androidx.compose.ui.res.stringResource, so ported
 * composables only change their import line.
 */
@Composable
fun stringResource(id: Int, vararg args: Any): String {
    val resolved = RyntraStrings.resolve(LocalRyntraLocale.current, id)
    return if (args.isEmpty()) resolved else String.format(resolved, *args)
}

/** Same signature as androidx pluralStringResource(id, count, args). */
@Composable
fun pluralStringResource(id: Int, count: Int, vararg args: Any): String {
    val resolved = RyntraStrings.resolvePlural(LocalRyntraLocale.current, id, count)
    return if (args.isEmpty()) resolved else String.format(resolved, *args)
}

/** Convenience for code that needs a string outside a composition. */
fun stringFor(language: AppLanguage, id: Int, vararg args: Any): String {
    val resolved = RyntraStrings.resolve(RyntraStrings.tagFor(language), id)
    return if (args.isEmpty()) resolved else String.format(resolved, *args)
}

/** Same, against the language the shell last activated. */
fun stringFor(id: Int, vararg args: Any): String {
    val resolved = RyntraStrings.resolve(RyntraStrings.activeTag, id)
    return if (args.isEmpty()) resolved else String.format(resolved, *args)
}
