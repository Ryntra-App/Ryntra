package com.ryntra.mobile.platform

import java.io.File

/**
 * The desktop shell services Ryntra uses: links, the clipboard and file dialogs. Each
 * system gets its own native implementation; screens only ever see this interface.
 */
interface PlatformShell {
    /** Opens a web or mail link in the user's default handler; false when it could not. */
    fun openUri(uri: String): Boolean

    fun copyText(text: String)

    /**
     * Puts an image on the clipboard. [bgraTopDown] holds 32-bit BGRA pixels from the top
     * row down; [png] is the same image encoded, for systems that take PNG.
     */
    fun copyImage(width: Int, height: Int, bgraTopDown: ByteArray, png: ByteArray)

    suspend fun pickFiles(title: String, filter: FileFilter?, multiple: Boolean): List<File>

    suspend fun pickSaveLocation(title: String, suggestedName: String): File?

    /** A filter shown in the dialog's type list, such as ("Images", listOf("png", "jpg")). */
    data class FileFilter(val description: String, val extensions: List<String>)

    companion object {
        val current: PlatformShell by lazy {
            when (DesktopOs.current) {
                DesktopOs.Windows -> Win32Shell
                else -> LinuxShell
            }
        }

        /** Links Ryntra hands to the system; anything else is refused. */
        internal val allowedSchemes = setOf("http", "https", "mailto")

        internal fun isAllowedLink(uri: String): Boolean =
            uri.substringBefore(':', "").lowercase() in allowedSchemes
    }
}
