package com.ryntra.shared.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.apache5.Apache5
import org.apache.hc.core5.reactor.IOReactorConfig

/**
 * One Apache engine for the whole desktop app. Each engine owns an I/O reactor with a
 * thread per CPU core, and the app builds several clients (dashboard, updates,
 * notification checks, images), so separate engines left dozens of idle threads and
 * their stacks in memory. A dashboard's traffic fits easily in two I/O threads.
 *
 * A client built on an engine instance does not close it, so closing a short-lived
 * client (a notification check) leaves the shared engine running for the others.
 */
val sharedDesktopHttpEngine: HttpClientEngine by lazy {
    Apache5.create {
        customizeClient {
            setIOReactorConfig(
                IOReactorConfig.custom()
                    .setIoThreadCount(IO_THREADS)
                    .build(),
            )
        }
    }
}

actual fun createPlatformHttpClient(): HttpClient = HttpClient(sharedDesktopHttpEngine) {
    configureForModrinth()
}

private const val IO_THREADS = 2
