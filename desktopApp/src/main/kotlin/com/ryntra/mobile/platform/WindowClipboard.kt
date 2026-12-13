@file:OptIn(ExperimentalComposeUiApi::class)

package com.ryntra.mobile.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.ByteArrayInputStream
import java.util.logging.Level
import java.util.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The clipboard of the open window, for code that copies outside composition.
 *
 * On Linux Nucleus backs a Tao window's [LocalClipboard] with GTK, which follows the
 * session's display server and works inside a Flatpak sandbox, where neither
 * wl-clipboard nor xclip exist. The window hands its clipboard over here once it is
 * composed; until then, or once it is gone, [copyText] and [copyPng] return false and
 * the caller falls back to its command-line tools.
 */
internal object WindowClipboard {
    private val logger = Logger.getLogger(WindowClipboard::class.java.name)

    @Volatile
    private var target: Pair<Clipboard, CoroutineScope>? = null

    fun copyText(text: String): Boolean = publish(StringSelection(text))

    fun copyPng(png: ByteArray): Boolean = publish(PngSelection(png))

    private fun publish(transferable: Transferable): Boolean {
        val (clipboard, scope) = target ?: return false
        scope.launch {
            runCatching { clipboard.setClipEntry(ClipEntry(transferable)) }
                .onFailure { logger.log(Level.WARNING, "Could not write the clipboard", it) }
        }
        return true
    }

    /** Lends the window's clipboard to [WindowClipboard] while this is composed. */
    @Composable
    fun Register() {
        val clipboard = LocalClipboard.current
        val scope = rememberCoroutineScope()
        DisposableEffect(clipboard, scope) {
            val registered = clipboard to scope
            target = registered
            onDispose { if (target === registered) target = null }
        }
    }

    /** A PNG image in the flavor Nucleus publishes to GTK as `image/png`. */
    private class PngSelection(private val png: ByteArray) : Transferable {
        override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(PngFlavor)

        override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor.isMimeTypeEqual(PngFlavor)

        override fun getTransferData(flavor: DataFlavor): Any {
            if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
            return ByteArrayInputStream(png)
        }
    }

    private val PngFlavor = DataFlavor("image/png; class=java.io.InputStream", "PNG image")
}
