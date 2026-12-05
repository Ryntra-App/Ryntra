package com.ryntra.mobile.platform

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Posts a sample Windows notification. Provided by the desktop shell, which owns the
 * notifier; null where there is none, as in previews.
 */
val LocalSendTestNotification = staticCompositionLocalOf<(() -> Unit)?> { null }

/** The close-to-tray switch the settings screen shows; provided by the desktop shell. */
data class TraySetting(val isEnabled: Boolean, val onChange: (Boolean) -> Unit)

val LocalTraySetting = staticCompositionLocalOf<TraySetting?> { null }
