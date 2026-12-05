package com.ryntra.mobile.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** A key chord the window reacts to, wherever focus happens to be. */
data class DesktopShortcut(
    val key: Key,
    val ctrl: Boolean = false,
    val alt: Boolean = false,
    val shift: Boolean = false,
) {
    fun matches(event: KeyEvent): Boolean =
        event.key == key &&
            event.isCtrlPressed == ctrl &&
            event.isAltPressed == alt &&
            event.isShiftPressed == shift
}

/**
 * Window-wide back navigation and keyboard shortcuts for the desktop build.
 *
 * Android routes the system back gesture to the innermost [BackHandler]; Windows has no
 * such gesture, so Escape, Alt+Left and the mouse's back button stand in for it and go to
 * the most recently registered handler that is enabled, the same order Android uses.
 */
class DesktopInputDispatcher {
    private class BackEntry(val isEnabled: () -> Boolean, val onBack: () -> Unit)
    private class ShortcutEntry(val shortcut: DesktopShortcut, val isEnabled: () -> Boolean, val onTrigger: () -> Unit)

    private val backEntries = mutableListOf<BackEntry>()
    private val shortcutEntries = mutableListOf<ShortcutEntry>()

    /** Runs the innermost enabled back handler; false when nothing wanted the press. */
    fun dispatchBack(): Boolean {
        val entry = backEntries.lastOrNull { it.isEnabled() } ?: return false
        entry.onBack()
        return true
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        if (BackShortcuts.any { it.matches(event) } && dispatchBack()) return true
        val entry = shortcutEntries.lastOrNull { it.shortcut.matches(event) && it.isEnabled() } ?: return false
        entry.onTrigger()
        return true
    }

    internal fun registerBack(isEnabled: () -> Boolean, onBack: () -> Unit): () -> Unit {
        val entry = BackEntry(isEnabled, onBack)
        backEntries += entry
        return { backEntries -= entry }
    }

    internal fun registerShortcut(shortcut: DesktopShortcut, isEnabled: () -> Boolean, onTrigger: () -> Unit): () -> Unit {
        val entry = ShortcutEntry(shortcut, isEnabled, onTrigger)
        shortcutEntries += entry
        return { shortcutEntries -= entry }
    }

    private companion object {
        val BackShortcuts = listOf(
            DesktopShortcut(Key.Escape),
            DesktopShortcut(Key.DirectionLeft, alt = true),
        )
    }
}

/** Null outside the desktop shell, as in previews; the hooks below are then inert. */
val LocalDesktopInput = staticCompositionLocalOf<DesktopInputDispatcher?> { null }

/** Desktop counterpart of androidx.activity.compose.BackHandler. */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val dispatcher = LocalDesktopInput.current ?: return
    val isEnabled by rememberUpdatedState(enabled)
    val currentOnBack by rememberUpdatedState(onBack)
    DisposableEffect(dispatcher) {
        val unregister = dispatcher.registerBack({ isEnabled }, { currentOnBack() })
        onDispose(unregister)
    }
}

@Composable
fun KeyboardShortcut(shortcut: DesktopShortcut, enabled: Boolean = true, onTrigger: () -> Unit) {
    val dispatcher = LocalDesktopInput.current ?: return
    val isEnabled by rememberUpdatedState(enabled)
    val currentOnTrigger by rememberUpdatedState(onTrigger)
    DisposableEffect(dispatcher, shortcut) {
        val unregister = dispatcher.registerShortcut(shortcut, { isEnabled }, { currentOnTrigger() })
        onDispose(unregister)
    }
}
