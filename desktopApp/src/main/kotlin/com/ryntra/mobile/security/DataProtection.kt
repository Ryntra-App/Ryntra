package com.ryntra.mobile.security

import com.ryntra.mobile.platform.DesktopOs

/**
 * Seals data the app keeps on disk (the session token, the cached dashboard) so a copy of
 * the file is useless to anyone but the signed-in user of this machine.
 */
interface DataProtection {
    fun protect(plain: ByteArray): ByteArray

    /** Null when the data was sealed for another user or machine, or is damaged. */
    fun unprotect(sealed: ByteArray): ByteArray?

    companion object {
        val current: DataProtection by lazy {
            when (DesktopOs.current) {
                DesktopOs.Windows -> WindowsDataProtection
                else -> LinuxDataProtection
            }
        }
    }
}
