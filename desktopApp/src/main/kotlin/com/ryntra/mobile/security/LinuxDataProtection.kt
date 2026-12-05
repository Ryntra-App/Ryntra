package com.ryntra.mobile.security

import com.ryntra.mobile.platform.SystemCommands
import com.ryntra.mobile.preferences.RyntraFiles
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Linux sealing: AES-256-GCM with a key the user's keyring holds.
 *
 * The key lives in the Secret Service (GNOME Keyring, KWallet, KeePassXC…) through
 * `secret-tool`, unlocked with the user's login like every other app secret. A system
 * without a keyring gets the key in a file only its owner can read, next to the data:
 * weaker, but still nothing another account on the machine can open.
 */
internal object LinuxDataProtection : DataProtection {

    override fun protect(plain: ByteArray): ByteArray {
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return byteArrayOf(FORMAT_VERSION) + iv + cipher.doFinal(plain)
    }

    override fun unprotect(sealed: ByteArray): ByteArray? {
        if (sealed.size <= 1 + IV_BYTES || sealed[0] != FORMAT_VERSION) return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                key,
                GCMParameterSpec(TAG_BITS, sealed, 1, IV_BYTES),
            )
            cipher.doFinal(sealed, 1 + IV_BYTES, sealed.size - 1 - IV_BYTES)
        } catch (_: java.security.GeneralSecurityException) {
            // A different key (keyring reset, another machine) or damaged data.
            null
        }
    }

    private val random = SecureRandom()

    private val key: SecretKeySpec by lazy { SecretKeySpec(loadOrCreateKey(), "AES") }

    private fun loadOrCreateKey(): ByteArray {
        Keyring.lookup()?.let { return it }
        readKeyFile()?.let { return it }
        val fresh = ByteArray(KEY_BYTES).also(random::nextBytes)
        if (!Keyring.store(fresh)) writeKeyFile(fresh)
        return fresh
    }

    private val keyFile: File get() = File(RyntraFiles.dataDirectory, "data.key")

    private fun readKeyFile(): ByteArray? = runCatching {
        Base64.getDecoder().decode(keyFile.readText().trim())
    }.getOrNull()?.takeIf { it.size == KEY_BYTES }

    private fun writeKeyFile(key: ByteArray) {
        val path = keyFile.toPath()
        Files.deleteIfExists(path)
        Files.createFile(path, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        Files.writeString(path, Base64.getEncoder().encodeToString(key))
    }

    /** The Secret Service, reached through libsecret's `secret-tool`. */
    private object Keyring {
        private val attributes = listOf("application", "ryntra", "kind", "data-key")

        fun lookup(): ByteArray? {
            if (!SystemCommands.isAvailable("secret-tool")) return null
            val result = SystemCommands.run(listOf("secret-tool", "lookup") + attributes) ?: return null
            if (result.exitCode != 0) return null
            return runCatching { Base64.getDecoder().decode(result.output.trim()) }
                .getOrNull()
                ?.takeIf { it.size == KEY_BYTES }
        }

        fun store(key: ByteArray): Boolean {
            if (!SystemCommands.isAvailable("secret-tool")) return false
            val secret = Base64.getEncoder().encode(key)
            val result = SystemCommands.run(
                listOf("secret-tool", "store", "--label=Ryntra data key") + attributes,
                input = secret,
            ) ?: return false
            // A store that "succeeded" without a running keyring would lose the key on
            // the next login, so it only counts once the key reads back.
            return result.exitCode == 0 && lookup()?.contentEquals(key) == true
        }
    }

    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val FORMAT_VERSION: Byte = 1
    private const val KEY_BYTES = 32
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
}
