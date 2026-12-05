package com.ryntra.mobile

/**
 * Desktop stand-in for the generated Android BuildConfig. Values are kept in
 * step with the desktop distribution version in desktopApp/build.gradle.kts.
 */
object BuildConfig {
    const val VERSION_NAME = "3.4.0"

    /** The auth relay that brokers Modrinth OAuth. Overridable via RYNTRA_BACKEND_URL. */
    val BACKEND_URL: String =
        System.getenv("RYNTRA_BACKEND_URL")?.takeIf(String::isNotBlank)
            ?: "https://authrinthy.sawiq.org"
}
