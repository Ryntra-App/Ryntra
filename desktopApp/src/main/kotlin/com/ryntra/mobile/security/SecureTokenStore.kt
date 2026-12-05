package com.ryntra.mobile.security

import com.ryntra.mobile.preferences.RyntraFiles
import java.io.File
import java.util.Properties

/**
 * Session-token storage for the desktop build, the counterpart of the Keystore-backed
 * store on Android. The token is sealed for the signed-in user (DPAPI on Windows, a
 * keyring-held key on Linux), so the file on disk is useless to anyone else.
 *
 * Builds before DPAPI kept the token in plain session.xml. That file is read once,
 * re-saved sealed, and deleted.
 */
class SecureTokenStore(
    private val file: File = RyntraFiles.sealedSession,
    private val legacyFile: File = RyntraFiles.secureSession,
) {

    fun read(): String? {
        if (file.exists()) {
            val sealed = runCatching { file.readBytes() }.getOrNull() ?: return null
            return DataProtection.current.unprotect(sealed)
                ?.decodeToString()
                ?.takeIf(String::isNotBlank)
        }
        return migrateLegacyToken()
    }

    fun write(token: String) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeBytes(DataProtection.current.protect(token.encodeToByteArray()))
        // Replace in one step so a crash mid-write never leaves a half-written session.
        if (!temporary.renameTo(file)) {
            file.delete()
            check(temporary.renameTo(file)) { "Could not save the session." }
        }
    }

    fun clear() {
        file.delete()
        legacyFile.delete()
    }

    private fun migrateLegacyToken(): String? {
        if (!legacyFile.exists()) return null
        val token = runCatching {
            val storage = Properties()
            legacyFile.inputStream().use { input -> storage.loadFromXML(input) }
            storage.getProperty(LEGACY_TOKEN_KEY, null)?.takeIf(String::isNotBlank)
        }.getOrNull()
        if (token != null) write(token)
        legacyFile.delete()
        return token
    }

    private companion object {
        const val LEGACY_TOKEN_KEY = "token"
    }
}
