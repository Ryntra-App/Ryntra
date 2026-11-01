package com.ryntra.shared.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.apache5.Apache5

actual fun createPlatformHttpClient(): HttpClient = HttpClient(Apache5) {
    configureForModrinth()
    engine {
        // Apache engine manages its own connection pool; no need for
        // retryOnConnectionFailure like OkHttp on Android.
    }
}
