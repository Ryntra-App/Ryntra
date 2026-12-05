package com.ryntra.desktop

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Bridge between Nucleus's deep-link delivery (registered in the installer via
 * `protocol(...)` and received through `onDeepLink` in main) and the compose
 * shell, which owns the view model that consumes OAuth callbacks.
 */
object DesktopDeepLinks {
    private val events = Channel<String>(capacity = Channel.UNLIMITED)

    /** Incoming `ryntra://` URIs, cold-start and single-instance activations. */
    val uriEvents: Flow<String> = events.receiveAsFlow()

    fun deliver(uri: String) {
        events.trySend(uri)
    }
}
