package com.ryntra.mobile.security

import com.ryntra.mobile.preferences.RyntraFiles
import com.ryntra.shared.model.Dashboard
import com.ryntra.shared.model.DashboardCacheCodec
import java.io.File

/**
 * The last dashboard this Windows user saw, kept so the next launch opens on it while the
 * fresh copy loads. It holds account details, so it is sealed with DPAPI like the token.
 */
class DashboardCacheStore(private val file: File = RyntraFiles.dashboardCache) {

    fun read(): Dashboard? {
        if (!file.exists()) return null
        val sealed = runCatching { file.readBytes() }.getOrNull() ?: return null
        val text = DataProtection.current.unprotect(sealed)?.decodeToString() ?: return null
        return DashboardCacheCodec.decode(text)
    }

    fun write(dashboard: Dashboard) {
        file.parentFile?.mkdirs()
        file.writeBytes(DataProtection.current.protect(DashboardCacheCodec.encode(dashboard).encodeToByteArray()))
    }

    fun clear() {
        file.delete()
    }
}
