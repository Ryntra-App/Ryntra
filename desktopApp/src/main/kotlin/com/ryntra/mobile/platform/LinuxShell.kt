package com.ryntra.mobile.platform

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Linux implementation of [PlatformShell]: xdg-open for links, the window's GTK
 * clipboard (wl-clipboard or xclip / xsel before a window exists), and the XDG Desktop
 * Portal's file dialogs, with kdialog or zenity where no portal answers. The GTK clipboard
 * and the portal are what make the Flatpak build work, since its runtime has none of the
 * command-line tools.
 *
 * When a tool is missing the action fails with a message naming the package to install,
 * rather than doing nothing.
 */
object LinuxShell : PlatformShell {

    // ---- Links ----

    override fun openUri(uri: String): Boolean {
        if (!PlatformShell.isAllowedLink(uri)) return false
        return SystemCommands.launch(listOf("xdg-open", uri))
    }

    // ---- Clipboard ----

    override fun copyText(text: String) {
        // The window's GTK clipboard first: it follows Wayland or X11 and works in a Flatpak.
        if (WindowClipboard.copyText(text)) return
        val bytes = text.toByteArray(Charsets.UTF_8)
        val copied = when {
            isWayland && SystemCommands.isAvailable("wl-copy") ->
                SystemCommands.launch(listOf("wl-copy", "--type", "text/plain;charset=utf-8"), bytes)
            SystemCommands.isAvailable("xclip") ->
                SystemCommands.launch(listOf("xclip", "-selection", "clipboard", "-in"), bytes)
            SystemCommands.isAvailable("xsel") ->
                SystemCommands.launch(listOf("xsel", "--clipboard", "--input"), bytes)
            else -> false
        }
        check(copied) { missingClipboardTool() }
    }

    override fun copyImage(width: Int, height: Int, bgraTopDown: ByteArray, png: ByteArray) {
        if (WindowClipboard.copyPng(png)) return
        val copied = when {
            isWayland && SystemCommands.isAvailable("wl-copy") ->
                SystemCommands.launch(listOf("wl-copy", "--type", "image/png"), png)
            SystemCommands.isAvailable("xclip") ->
                SystemCommands.launch(listOf("xclip", "-selection", "clipboard", "-target", "image/png", "-in"), png)
            else -> false
        }
        check(copied) { missingClipboardTool() }
    }

    private fun missingClipboardTool(): String =
        if (isWayland) "Install wl-clipboard to copy from Ryntra." else "Install xclip to copy from Ryntra."

    // ---- File dialogs ----

    override suspend fun pickFiles(title: String, filter: PlatformShell.FileFilter?, multiple: Boolean): List<File> =
        withContext(Dispatchers.IO) {
            // The portal is the desktop's own dialog and the only one inside a Flatpak.
            XdgFileChooserPortal.openFiles(title, filter, multiple)?.let { return@withContext it }
            val command: List<String> = when (dialogTool()) {
                DialogTool.KDialog -> buildList<String> {
                    add("kdialog"); add("--title"); add(title)
                    add("--getopenfilename"); add(home)
                    filter?.let { add(kdialogFilter(it)) }
                    if (multiple) { add("--multiple"); add("--separate-output") }
                }
                DialogTool.Zenity -> buildList<String> {
                    add("zenity"); add("--file-selection"); add("--title=$title")
                    filter?.let { add("--file-filter=${zenityFilter(it)}"); add("--file-filter=* | *") }
                    if (multiple) { add("--multiple"); add("--separator=\n") }
                }
                null -> return@withContext missingDialogTool(emptyList())
            }
            val result = SystemCommands.run(command, timeoutSeconds = DIALOG_TIMEOUT_SECONDS) ?: return@withContext emptyList()
            // Both tools exit with 1 when the user cancels.
            if (result.exitCode != 0) return@withContext emptyList()
            result.output.lineSequence().map(String::trim).filter(String::isNotEmpty).map(::File).toList()
        }

    override suspend fun pickSaveLocation(title: String, suggestedName: String): File? = withContext(Dispatchers.IO) {
        XdgFileChooserPortal.saveFile(title, suggestedName)?.let { return@withContext it.firstOrNull() }
        val extension = suggestedName.substringAfterLast('.', "").takeIf(String::isNotBlank)
        val filter = extension?.let { PlatformShell.FileFilter(it.uppercase(), listOf(it)) }
        val start = File(home, suggestedName).path
        val command: List<String> = when (dialogTool()) {
            DialogTool.KDialog -> buildList<String> {
                add("kdialog"); add("--title"); add(title)
                add("--getsavefilename"); add(start)
                filter?.let { add(kdialogFilter(it)) }
            }
            DialogTool.Zenity -> buildList<String> {
                add("zenity"); add("--file-selection"); add("--save"); add("--title=$title")
                add("--filename=$start")
                filter?.let { add("--file-filter=${zenityFilter(it)}") }
            }
            null -> return@withContext missingDialogTool(null)
        }
        val result = SystemCommands.run(command, timeoutSeconds = DIALOG_TIMEOUT_SECONDS) ?: return@withContext null
        if (result.exitCode != 0) return@withContext null
        val path = result.output.trim().takeIf(String::isNotEmpty) ?: return@withContext null
        File(if (extension != null && !path.endsWith(".$extension", ignoreCase = true)) "$path.$extension" else path)
    }

    private fun <T> missingDialogTool(result: T): T {
        DesktopPlatform.toast(MISSING_DIALOG_TOOL)
        return result
    }

    private enum class DialogTool { KDialog, Zenity }

    // KDE users get KDE's dialog; every other desktop (GNOME, Xfce, Cinnamon…) gets zenity.
    private fun dialogTool(): DialogTool? {
        val isKde = System.getenv("XDG_CURRENT_DESKTOP").orEmpty().contains("KDE", ignoreCase = true)
        val hasKDialog = SystemCommands.isAvailable("kdialog")
        val hasZenity = SystemCommands.isAvailable("zenity")
        return when {
            isKde && hasKDialog -> DialogTool.KDialog
            hasZenity -> DialogTool.Zenity
            hasKDialog -> DialogTool.KDialog
            else -> null
        }
    }

    private fun kdialogFilter(filter: PlatformShell.FileFilter): String =
        filter.extensions.joinToString(" ") { "*.$it" } + "|" + filter.description

    private fun zenityFilter(filter: PlatformShell.FileFilter): String =
        filter.description + " | " + filter.extensions.joinToString(" ") { "*.$it" }

    private val isWayland: Boolean
        get() = !System.getenv("WAYLAND_DISPLAY").isNullOrBlank()

    private val home: String = System.getProperty("user.home")

    private const val DIALOG_TIMEOUT_SECONDS = 60L * 60
    private const val MISSING_DIALOG_TOOL = "Install zenity (or kdialog on KDE) to pick files in Ryntra."
}
