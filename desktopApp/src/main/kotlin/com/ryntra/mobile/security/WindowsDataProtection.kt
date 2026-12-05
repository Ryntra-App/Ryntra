package com.ryntra.mobile.security

import com.sun.jna.platform.win32.Crypt32Util

/**
 * Windows DPAPI: data sealed here can only be opened by the same Windows user on the same
 * machine. Another account, or a copy of the file taken elsewhere, gets nothing usable.
 */
internal object WindowsDataProtection : DataProtection {
    override fun protect(plain: ByteArray): ByteArray = Crypt32Util.cryptProtectData(plain)

    override fun unprotect(sealed: ByteArray): ByteArray? = try {
        Crypt32Util.cryptUnprotectData(sealed)
    } catch (_: RuntimeException) {
        null
    }
}
