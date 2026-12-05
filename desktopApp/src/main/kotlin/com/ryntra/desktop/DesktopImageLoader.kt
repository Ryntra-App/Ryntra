package com.ryntra.desktop

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.ryntra.mobile.preferences.RyntraFiles
import com.ryntra.shared.network.sharedDesktopHttpEngine
import io.ktor.client.HttpClient
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * Coil's defaults size the in-memory image cache from the JVM's maximum heap and keep
 * decoded bitmaps in native memory the heap limit does not cover. A small fixed budget
 * holds what is on screen plus a little scroll-back; everything else is re-decoded from
 * the disk cache, which is fast and keeps the window's footprint flat however far the
 * user scrolls. Downloads go through the app's one shared HTTP engine rather than a
 * second engine with its own threads.
 */
fun installDesktopImageLoader() {
    SingletonImageLoader.setSafe { context: PlatformContext ->
        ImageLoader.Builder(context)
            .components {
                add(KtorNetworkFetcherFactory(httpClient = { HttpClient(sharedDesktopHttpEngine) }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(MEMORY_CACHE_BYTES)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(RyntraFiles.cacheDirectory, "image_cache").toOkioPath())
                    .maxSizeBytes(DISK_CACHE_BYTES)
                    .build()
            }
            .build()
    }
}

/** Drops decoded images held in memory; the disk copies stay. */
fun clearImageMemory() {
    SingletonImageLoader.get(PlatformContext.INSTANCE).memoryCache?.clear()
}

private const val MEMORY_CACHE_BYTES = 32L * 1024 * 1024
private const val DISK_CACHE_BYTES = 256L * 1024 * 1024
