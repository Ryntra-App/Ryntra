package com.ryntra.mobile.preferences

import androidx.compose.runtime.Immutable
import com.ryntra.shared.model.ProjectSortMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.ryntra.mobile.platform.DesktopOs
import java.io.File
import java.util.Properties

@Immutable
data class RyntraPreferences(
    val themeStyle: ThemeStyle = ThemeStyle.Platform,
    val appearanceMode: AppearanceMode = AppearanceMode.System,
    val appLanguage: AppLanguage = AppLanguage.System,
    val showFavoriteProjects: Boolean = true,
    val showProjectBanners: Boolean = true,
    /** Closing the window hides Ryntra to the tray instead of quitting. */
    val closeToTray: Boolean = true,
    /** The one-time "still running in the tray" notification was shown. */
    val hasShownTrayHint: Boolean = false,
    val showLiveDownloadsButton: Boolean = false,
    val reduceMotion: Boolean = false,
    val glassQuality: GlassQuality = GlassQuality.Balanced,
    val projectSortMode: ProjectSortMode = ProjectSortMode.Popularity,
    val favoriteProjectIds: Set<String> = emptySet(),
    val localNotificationsEnabled: Boolean = false,
)

enum class ThemeStyle(val label: String) {
    Platform("Platform"),
    Ryntra("Ryntra"),
}

enum class AppearanceMode(val label: String) {
    System("System"),
    Light("Light"),
    Dark("Dark"),
}

enum class AppLanguage(val label: String, val tag: String?) {
    // <localization-tool:android-languages>
    System("System", null),
    English("English", "en"),
    Russian("Русский", "ru"),
    // </localization-tool:android-languages>
}

enum class GlassQuality(val label: String) {
    Performance("Fast"),
    Balanced("Balanced"),
    Quality("Best"),
}

/**
 * Windows desktop port of the Android SharedPreferences store. The layout and
 * the export/import JSON schema match the Android app, so preferences can be
 * moved between the two clients.
 */
class RyntraPreferencesStore(private val file: File = RyntraFiles.preferences) {
    private val mutablePreferences = MutableStateFlow(readPreferences())

    val preferences: StateFlow<RyntraPreferences> = mutablePreferences.asStateFlow()

    fun setThemeStyle(style: ThemeStyle) = update { copy(themeStyle = style) }

    fun setAppearanceMode(mode: AppearanceMode) = update { copy(appearanceMode = mode) }

    fun setAppLanguage(language: AppLanguage) = update { copy(appLanguage = language) }

    fun setShowFavoriteProjects(isEnabled: Boolean) = update { copy(showFavoriteProjects = isEnabled) }

    fun setShowProjectBanners(isEnabled: Boolean) = update { copy(showProjectBanners = isEnabled) }
    fun setCloseToTray(isEnabled: Boolean) = update { copy(closeToTray = isEnabled) }
    fun markTrayHintShown() = update { copy(hasShownTrayHint = true) }
    fun setShowLiveDownloadsButton(isEnabled: Boolean) = update { copy(showLiveDownloadsButton = isEnabled) }

    fun setReduceMotion(isEnabled: Boolean) = update { copy(reduceMotion = isEnabled) }

    fun setGlassQuality(quality: GlassQuality) = update { copy(glassQuality = quality) }

    fun setProjectSortMode(mode: ProjectSortMode) = update { copy(projectSortMode = mode) }

    fun setLocalNotificationsEnabled(isEnabled: Boolean) = update { copy(localNotificationsEnabled = isEnabled) }

    fun toggleFavoriteProject(projectId: String) {
        if (projectId.isBlank()) {
            return
        }
        update {
            val nextFavorites = if (projectId in favoriteProjectIds) {
                favoriteProjectIds - projectId
            } else {
                favoriteProjectIds + projectId
            }
            copy(favoriteProjectIds = nextFavorites)
        }
    }

    fun resetAppearance() = update {
        copy(
            themeStyle = ThemeStyle.Platform,
            appearanceMode = AppearanceMode.System,
            showFavoriteProjects = true,
            showProjectBanners = true,
            showLiveDownloadsButton = false,
            reduceMotion = false,
            glassQuality = GlassQuality.Balanced,
        )
    }

    fun exportJson(username: String, appVersion: String): String {
        val current = preferences.value
        val settings = buildJsonObject {
            put(KEY_THEME_STYLE, current.themeStyle.name.lowercase())
            put(KEY_APPEARANCE_MODE, current.appearanceMode.name.lowercase())
            put(KEY_APP_LANGUAGE, current.appLanguage.name.lowercase())
            put("theme", current.appearanceMode.name.lowercase())
            put("accentColor", "#30D158")
            put(KEY_SHOW_FAVORITES, current.showFavoriteProjects)
            put(KEY_SHOW_PROJECT_BANNERS, current.showProjectBanners)
            put(KEY_CLOSE_TO_TRAY, current.closeToTray)
            put(KEY_SHOW_LIVE_DOWNLOADS, current.showLiveDownloadsButton)
            put(KEY_REDUCE_MOTION, current.reduceMotion)
            put(KEY_GLASS_QUALITY, current.glassQuality.name.lowercase())
            put("projectSortMode", current.projectSortMode.name.lowercase())
            put(
                "favoriteProjectIds",
                kotlinx.serialization.json.JsonArray(current.favoriteProjectIds.sorted().map { JsonPrimitive(it) }),
            )
            put(KEY_LOCAL_NOTIFICATIONS, current.localNotificationsEnabled)
        }
        val root = buildJsonObject {
            put("app", JsonPrimitive("Ryntra"))
            put("appVersion", JsonPrimitive(appVersion))
            put("profile", JsonPrimitive(username))
            put("settings", settings)
        }
        return Json.encodeToString(JsonObject.serializer(), root)
    }

    fun importJson(rawJson: String): Result<Unit> = runCatching {
        val root = Json.parseToJsonElement(rawJson).let {
            it as? JsonObject ?: error("Not a JSON object.")
        }
        val imported = root[KEY_SETTINGS] as? JsonObject ?: root
        val current = preferences.value
        val favorites = imported[KEY_FAVORITE_PROJECT_IDS]
            ?.let { it as? kotlinx.serialization.json.JsonArray }
            ?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
            ?.toSet()
            ?: current.favoriteProjectIds
        val importedStyle = imported.optionalEnum<ThemeStyle>(KEY_THEME_STYLE)
            ?: ThemeStyle.Ryntra.takeIf { imported.containsKey("theme") }
        val importedAppearance = imported.optionalEnum<AppearanceMode>(KEY_APPEARANCE_MODE)
            ?: imported.optionalEnum<AppearanceMode>("theme")

        val next = current.copy(
            themeStyle = importedStyle ?: current.themeStyle,
            appearanceMode = importedAppearance ?: current.appearanceMode,
            appLanguage = imported.optionalEnum<AppLanguage>(KEY_APP_LANGUAGE) ?: current.appLanguage,
            showFavoriteProjects = imported.optionalBoolean(KEY_SHOW_FAVORITES) ?: current.showFavoriteProjects,
            showProjectBanners = imported.optionalBoolean(KEY_SHOW_PROJECT_BANNERS) ?: current.showProjectBanners,
            closeToTray = imported.optionalBoolean(KEY_CLOSE_TO_TRAY) ?: current.closeToTray,
            showLiveDownloadsButton = imported.optionalBoolean(KEY_SHOW_LIVE_DOWNLOADS) ?: current.showLiveDownloadsButton,
            reduceMotion = imported.optionalBoolean(KEY_REDUCE_MOTION) ?: current.reduceMotion,
            glassQuality = imported.optionalEnum<GlassQuality>(KEY_GLASS_QUALITY) ?: current.glassQuality,
            projectSortMode = imported.optionalEnum<ProjectSortMode>("projectSortMode") ?: current.projectSortMode,
            favoriteProjectIds = favorites,
            localNotificationsEnabled = imported.optionalBoolean(KEY_LOCAL_NOTIFICATIONS)
                ?: current.localNotificationsEnabled,
        )
        persist(next)
    }

    private fun update(transform: RyntraPreferences.() -> RyntraPreferences) {
        persist(preferences.value.transform())
    }

    private fun persist(value: RyntraPreferences) {
        val storage = Properties()
        storage.setProperty(KEY_THEME_STYLE, value.themeStyle.name)
        storage.setProperty(KEY_APPEARANCE_MODE, value.appearanceMode.name)
        storage.setProperty(KEY_APP_LANGUAGE, value.appLanguage.name)
        storage.setProperty(KEY_SHOW_FAVORITES, value.showFavoriteProjects.toString())
        storage.setProperty(KEY_SHOW_PROJECT_BANNERS, value.showProjectBanners.toString())
        storage.setProperty(KEY_CLOSE_TO_TRAY, value.closeToTray.toString())
        storage.setProperty(KEY_TRAY_HINT_SHOWN, value.hasShownTrayHint.toString())
        storage.setProperty(KEY_SHOW_LIVE_DOWNLOADS, value.showLiveDownloadsButton.toString())
        storage.setProperty(KEY_REDUCE_MOTION, value.reduceMotion.toString())
        storage.setProperty(KEY_GLASS_QUALITY, value.glassQuality.name)
        storage.setProperty(KEY_PROJECT_SORT_MODE, value.projectSortMode.name)
        storage.setProperty(
            KEY_FAVORITE_PROJECT_IDS_JSON,
            value.favoriteProjectIds.sorted().joinToString(",", "[", "]") { "\"$it\"" },
        )
        storage.setProperty(KEY_LOCAL_NOTIFICATIONS, value.localNotificationsEnabled.toString())
        file.parentFile?.mkdirs()
        file.outputStream().use { output -> storage.storeToXML(output, "Ryntra preferences") }
        mutablePreferences.value = value
    }

    private fun readPreferences() = runCatching {
        val storage = Properties()
        file.inputStream().use { input -> storage.loadFromXML(input) }
        RyntraPreferences(
            themeStyle = storage.enumValue(KEY_THEME_STYLE, ThemeStyle.Platform),
            appearanceMode = storage.enumValue(KEY_APPEARANCE_MODE, AppearanceMode.System),
            appLanguage = storage.enumValue(KEY_APP_LANGUAGE, AppLanguage.System),
            showFavoriteProjects = storage.booleanValue(KEY_SHOW_FAVORITES, true),
            showProjectBanners = storage.booleanValue(KEY_SHOW_PROJECT_BANNERS, true),
            closeToTray = storage.booleanValue(KEY_CLOSE_TO_TRAY, true),
            hasShownTrayHint = storage.booleanValue(KEY_TRAY_HINT_SHOWN, false),
            showLiveDownloadsButton = storage.booleanValue(KEY_SHOW_LIVE_DOWNLOADS, false),
            reduceMotion = storage.booleanValue(KEY_REDUCE_MOTION, false),
            glassQuality = storage.enumValue(KEY_GLASS_QUALITY, GlassQuality.Balanced),
            projectSortMode = storage.enumValue(KEY_PROJECT_SORT_MODE, ProjectSortMode.Popularity),
            favoriteProjectIds = readFavoriteProjectIds(storage),
            localNotificationsEnabled = storage.booleanValue(KEY_LOCAL_NOTIFICATIONS, false),
        )
    }.getOrDefault(RyntraPreferences())

    private fun readFavoriteProjectIds(storage: Properties): Set<String> {
        val json = storage.getProperty(KEY_FAVORITE_PROJECT_IDS_JSON, null) ?: return emptySet()
        if (json.isBlank()) return emptySet()
        return runCatching {
            (Json.parseToJsonElement(json) as kotlinx.serialization.json.JsonArray)
                .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private fun Properties.enumValue(key: String, fallback: ThemeStyle): ThemeStyle =
        storedEnum(getProperty(key), fallback, enumValues<ThemeStyle>())

    private fun Properties.enumValue(key: String, fallback: AppearanceMode): AppearanceMode =
        storedEnum(getProperty(key), fallback, enumValues<AppearanceMode>())

    private fun Properties.enumValue(key: String, fallback: AppLanguage): AppLanguage =
        storedEnum(getProperty(key), fallback, enumValues<AppLanguage>())

    private fun Properties.enumValue(key: String, fallback: GlassQuality): GlassQuality =
        storedEnum(getProperty(key), fallback, enumValues<GlassQuality>())

    private fun Properties.enumValue(key: String, fallback: ProjectSortMode): ProjectSortMode =
        storedEnum(getProperty(key), fallback, enumValues<ProjectSortMode>())

    private inline fun <reified T : Enum<T>> storedEnum(stored: String?, fallback: T, values: Array<out T>): T =
        values.firstOrNull { it.name.equals(stored, ignoreCase = true) } ?: fallback

    private fun Properties.booleanValue(key: String, fallback: Boolean): Boolean =
        getProperty(key, null)?.lowercase()?.let { it == "true" } ?: fallback

    private inline fun <reified T : Enum<T>> JsonObject.optionalEnum(key: String): T? {
        val value = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
        return enumValues<T>().firstOrNull {
            it.name.equals(value, ignoreCase = true) || it.toString().equals(value, ignoreCase = true)
        }
    }

    private fun JsonObject.optionalBoolean(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.let { primitive ->
            when (primitive.content.lowercase()) {
                "true" -> true
                "false" -> false
                else -> null
            }
        }

    private companion object {
        const val KEY_SETTINGS = "settings"
        const val KEY_THEME_STYLE = "themeStyle"
        const val KEY_APPEARANCE_MODE = "appearanceMode"
        const val KEY_APP_LANGUAGE = "appLanguage"
        const val KEY_SHOW_FAVORITES = "showFavoriteProjects"
        const val KEY_SHOW_PROJECT_BANNERS = "showProjectBanners"
        const val KEY_CLOSE_TO_TRAY = "closeToTray"
        const val KEY_TRAY_HINT_SHOWN = "hasShownTrayHint"
        const val KEY_SHOW_LIVE_DOWNLOADS = "showLiveDownloadsButton"
        const val KEY_REDUCE_MOTION = "reduceMotion"
        const val KEY_GLASS_QUALITY = "glassQuality"
        const val KEY_PROJECT_SORT_MODE = "projectSortMode"
        const val KEY_FAVORITE_PROJECT_IDS = "favoriteProjectIds"
        const val KEY_FAVORITE_PROJECT_IDS_JSON = "favoriteProjectIdsJson"
        const val KEY_LOCAL_NOTIFICATIONS = "localNotificationsEnabled"
    }
}

/**
 * Shared per-user storage location for the Windows build. Everything the
 * desktop app persists lives under `%APPDATA%\Ryntra`, keeping the tree
 * clean for MSIX sandboxing later.
 */
/**
 * Where Ryntra keeps its files: %APPDATA%\Ryntra on Windows; on Linux the XDG folders
 * (~/.config/ryntra for settings and the session, ~/.cache/ryntra for what can be
 * refetched), private to the user.
 */
object RyntraFiles {
    val dataDirectory: File by lazy {
        val directory = when (DesktopOs.current) {
            DesktopOs.Windows -> File(
                System.getenv("APPDATA")?.takeIf(String::isNotBlank) ?: System.getProperty("user.home"),
                "Ryntra",
            )
            else -> File(xdgDirectory("XDG_CONFIG_HOME", ".config"), "ryntra")
        }
        directory.apply { createPrivateDirectory(this) }
    }

    val cacheDirectory: File by lazy {
        val directory = when (DesktopOs.current) {
            DesktopOs.Windows -> dataDirectory
            else -> File(xdgDirectory("XDG_CACHE_HOME", ".cache"), "ryntra")
        }
        directory.apply { createPrivateDirectory(this) }
    }

    private fun xdgDirectory(variable: String, fallback: String): File =
        System.getenv(variable)?.takeIf { it.isNotBlank() && File(it).isAbsolute }?.let(::File)
            ?: File(System.getProperty("user.home"), fallback)

    // Owner-only on Linux, where the session and keys sit in here.
    private fun createPrivateDirectory(directory: File) {
        directory.mkdirs()
        if (DesktopOs.current == DesktopOs.Linux) {
            runCatching {
                java.nio.file.Files.setPosixFilePermissions(
                    directory.toPath(),
                    java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"),
                )
            }
        }
    }

    val preferences: File by lazy { File(dataDirectory, "preferences.xml") }
    /** Plain-text session from builds before DPAPI; only read to migrate it. */
    val secureSession: File by lazy { File(dataDirectory, "session.xml") }
    val sealedSession: File by lazy { File(dataDirectory, "session.bin") }
    val dashboardCache: File by lazy { File(dataDirectory, "dashboard.bin") }
    val searchHistory: File by lazy { File(dataDirectory, "search_history.json") }
    val oauthSession: File by lazy { File(dataDirectory, "oauth_session.xml") }
}
