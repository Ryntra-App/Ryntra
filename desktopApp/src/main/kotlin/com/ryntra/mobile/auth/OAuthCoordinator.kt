package com.ryntra.mobile.auth

import com.ryntra.mobile.BuildConfig
import com.ryntra.mobile.preferences.RyntraFiles
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Properties

/**
 * Desktop port of the Android OAuth coordinator.
 *
 * The flow is the same backend-mediated exchange: the app opens
 * `BACKEND_URL/api/modrinth/start?state=…` in the system browser, and the
 * backend finishes by redirecting the browser to `ryntra://auth/callback`.
 * Windows relaunches the app with that link and [consumeCallback] validates
 * it, so the pending state is persisted rather than kept in memory.
 */
class OAuthCoordinator(private val stateFile: File = RyntraFiles.oauthSession) {
    private val secureRandom = SecureRandom()

    fun createAuthorizationUri(): String {
        val state = ByteArray(32).also(secureRandom::nextBytes).toHex()
        persistState(state)
        return "${BuildConfig.BACKEND_URL}/api/modrinth/start?state=$state"
    }

    fun consumeCallback(uri: String): OAuthCallbackResult {
        val parsed = runCatching { URI(uri) }.getOrElse {
            return OAuthCallbackResult.Failure("The sign-in link could not be parsed.")
        }
        if (parsed.scheme?.lowercase() !in CALLBACK_SCHEMES ||
            parsed.host != CALLBACK_HOST ||
            parsed.path != CALLBACK_PATH
        ) {
            return OAuthCallbackResult.Ignored
        }

        val expectedState = readState()
        clear()
        val returnedState = parsed.queryParameters()["state"]
        if (!statesMatch(expectedState, returnedState)) {
            return OAuthCallbackResult.Failure("Sign-in failed because the OAuth state did not match.")
        }

        if (!parsed.queryParameters()["error"].isNullOrBlank()) {
            return OAuthCallbackResult.Failure("Modrinth sign-in was cancelled.")
        }

        val token = parsed.queryParameters()["token"]?.trim()
        if (token.isNullOrEmpty() || token.length > MAX_TOKEN_LENGTH) {
            return OAuthCallbackResult.Failure("OAuth did not return a valid access token.")
        }
        return OAuthCallbackResult.Success(token)
    }

    fun clear() {
        persistState(null)
    }

    private fun persistState(state: String?) {
        runCatching {
            stateFile.parentFile?.mkdirs()
            val storage = Properties()
            if (state != null) storage.setProperty(STATE_KEY, state)
            stateFile.outputStream().use { output -> storage.storeToXML(output, "Ryntra OAuth") }
        }
    }

    private fun readState(): String? = runCatching {
        val storage = Properties()
        stateFile.inputStream().use { input -> storage.loadFromXML(input) }
        storage.getProperty(STATE_KEY, null)
    }.getOrNull()

    private fun statesMatch(expected: String?, returned: String?): Boolean {
        if (expected == null || returned == null) return false
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            returned.toByteArray(Charsets.UTF_8),
        )
    }

    private fun URI.queryParameters(): Map<String, String> {
        val query = rawQuery ?: return emptyMap()
        return query.split("&").mapNotNull { pair ->
            val separator = pair.indexOf('=')
            if (separator <= 0) return@mapNotNull null
            val key = URLDecoder.decode(pair.substring(0, separator), Charsets.UTF_8)
            val value = URLDecoder.decode(pair.substring(separator + 1), Charsets.UTF_8)
            key to value
        }.toMap()
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        byte.toUByte().toString(radix = 16).padStart(length = 2, padChar = '0')
    }

    private companion object {
        const val STATE_KEY = "expected_state"
        val CALLBACK_SCHEMES = setOf("ryntra", "rinthy")
        const val CALLBACK_HOST = "auth"
        const val CALLBACK_PATH = "/callback"
        const val MAX_TOKEN_LENGTH = 4_096
    }
}

sealed interface OAuthCallbackResult {
    data object Ignored : OAuthCallbackResult

    data class Success(val token: String) : OAuthCallbackResult

    data class Failure(val message: String) : OAuthCallbackResult
}
