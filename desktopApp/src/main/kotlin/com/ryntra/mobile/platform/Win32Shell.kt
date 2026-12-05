package com.ryntra.mobile.platform

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * The Windows implementation of [PlatformShell], calling Win32 directly instead of AWT.
 *
 * Nucleus runs without AWT, and in the GraalVM native build AWT's clipboard, file dialog
 * and browser launcher do not work at all. These Win32 calls behave the same on the JVM
 * and in the native image, and give the real Explorer dialogs and clipboard formats.
 * Struct layouts are written by offset for 64-bit Windows, so nothing here needs
 * reflection.
 */
object Win32Shell : PlatformShell {

    // ---- Links ----

    /** Opens a web or mail link in the user's default handler. Other schemes are refused. */
    override fun openUri(uri: String): Boolean {
        if (!PlatformShell.isAllowedLink(uri)) return false
        val result = shell32.ShellExecuteW(null, WString("open"), WString(uri), null, null, SW_SHOWNORMAL)
        // ShellExecute reports success with any value above 32.
        return Pointer.nativeValue(result) > 32
    }

    // ---- Clipboard ----

    override fun copyText(text: String) {
        val bytes = (text + "\u0000").toByteArray(Charsets.UTF_16LE)
        withClipboard { setClipboardBytes(CF_UNICODETEXT, bytes) }
    }

    /**
     * Puts an image on the clipboard twice over: as PNG, which keeps transparency and is
     * what Discord, browsers and most editors paste, and as a plain DIB for the rest.
     *
     * [bgraTopDown] holds 32-bit BGRA pixels, row by row from the top.
     */
    override fun copyImage(width: Int, height: Int, bgraTopDown: ByteArray, png: ByteArray) {
        val dib = buildDib(width, height, bgraTopDown)
        val pngFormat = user32.RegisterClipboardFormatW(WString("PNG"))
        withClipboard {
            setClipboardBytes(CF_DIB, dib)
            if (pngFormat != 0) setClipboardBytes(pngFormat, png)
        }
    }

    private inline fun withClipboard(block: () -> Unit) {
        check(openClipboardWithRetry()) { "The clipboard is in use by another app." }
        try {
            user32.EmptyClipboard()
            block()
        } finally {
            user32.CloseClipboard()
        }
    }

    // Another app can hold the clipboard for a moment; Windows expects callers to retry.
    private fun openClipboardWithRetry(): Boolean {
        repeat(CLIPBOARD_ATTEMPTS) {
            if (user32.OpenClipboard(null)) return true
            Thread.sleep(CLIPBOARD_RETRY_MILLIS)
        }
        return false
    }

    private fun setClipboardBytes(format: Int, bytes: ByteArray) {
        val handle = checkNotNull(kernel32.GlobalAlloc(GMEM_MOVEABLE, bytes.size.toLong())) { "Out of memory." }
        val target = checkNotNull(kernel32.GlobalLock(handle)) { "Could not lock clipboard memory." }
        target.write(0, bytes, 0, bytes.size)
        kernel32.GlobalUnlock(handle)
        // On success the clipboard owns the memory; only a refused handle is ours to free.
        if (user32.SetClipboardData(format, handle) == null) {
            kernel32.GlobalFree(handle)
            error("Windows refused the clipboard data.")
        }
    }

    private fun buildDib(width: Int, height: Int, bgraTopDown: ByteArray): ByteArray {
        val rowBytes = width * 4
        val dib = ByteArray(BITMAPINFOHEADER_SIZE + rowBytes * height)
        writeInt(dib, 0, BITMAPINFOHEADER_SIZE)
        writeInt(dib, 4, width)
        // A positive height means bottom-up rows, the form every reader accepts.
        writeInt(dib, 8, height)
        writeShort(dib, 12, 1) // planes
        writeShort(dib, 14, 32) // bits per pixel
        writeInt(dib, 16, BI_RGB)
        writeInt(dib, 20, rowBytes * height)
        for (row in 0 until height) {
            System.arraycopy(
                bgraTopDown,
                row * rowBytes,
                dib,
                BITMAPINFOHEADER_SIZE + (height - 1 - row) * rowBytes,
                rowBytes,
            )
        }
        return dib
    }

    // ---- File dialogs ----

    override suspend fun pickFiles(title: String, filter: PlatformShell.FileFilter?, multiple: Boolean): List<File> =
        withContext(dialogDispatcher) {
            val flags = OFN_EXPLORER or OFN_FILEMUSTEXIST or OFN_PATHMUSTEXIST or OFN_NOCHANGEDIR or
                (if (multiple) OFN_ALLOWMULTISELECT else 0)
            val buffer = runFileDialog(title, filter, suggestedName = null, flags = flags, save = false)
                ?: return@withContext emptyList()
            parseSelection(buffer)
        }

    override suspend fun pickSaveLocation(title: String, suggestedName: String): File? = withContext(dialogDispatcher) {
        val extension = suggestedName.substringAfterLast('.', "").takeIf(String::isNotBlank)
        val filter = extension?.let { PlatformShell.FileFilter(it.uppercase(), listOf(it)) }
        val flags = OFN_EXPLORER or OFN_OVERWRITEPROMPT or OFN_PATHMUSTEXIST or OFN_NOCHANGEDIR
        val buffer = runFileDialog(title, filter, suggestedName, flags, save = true) ?: return@withContext null
        val path = buffer.getWideString(0)
        File(if (extension != null && !path.endsWith(".$extension", ignoreCase = true)) "$path.$extension" else path)
    }

    private fun runFileDialog(
        title: String,
        filter: PlatformShell.FileFilter?,
        suggestedName: String?,
        flags: Int,
        save: Boolean,
    ): Memory? {
        val fileBuffer = Memory(FILE_BUFFER_CHARS * 2L).apply { clear() }
        suggestedName?.let { fileBuffer.setWideString(0, it.take(FILE_BUFFER_CHARS - 1)) }
        val titleText = wideString(title)
        val filterText = filter?.let { wideString(filterSpec(it), terminators = 2) }
        val defaultExtension = filter?.extensions?.firstOrNull()?.let { wideString(it) }

        val ofn = Memory(OPENFILENAMEW_SIZE).apply { clear() }
        ofn.setInt(0, OPENFILENAMEW_SIZE.toInt())
        ofn.setPointer(8, user32.GetForegroundWindow())
        ofn.setPointer(24, filterText)
        ofn.setInt(44, if (filter != null) 1 else 0)
        ofn.setPointer(48, fileBuffer)
        ofn.setInt(56, FILE_BUFFER_CHARS)
        ofn.setPointer(88, titleText)
        ofn.setInt(96, flags)
        ofn.setPointer(104, defaultExtension)

        val accepted = if (save) comdlg32.GetSaveFileNameW(ofn) else comdlg32.GetOpenFileNameW(ofn)
        return if (accepted) fileBuffer else null
    }

    /** "Images\0*.png;*.jpg\0All files\0*.*\0", closed by the caller's double terminator. */
    private fun filterSpec(filter: PlatformShell.FileFilter): String {
        val patterns = filter.extensions.joinToString(";") { "*.$it" }
        return "${filter.description} ($patterns)\u0000$patterns\u0000*.*\u0000*.*"
    }

    /**
     * One selection is a full path. Several are the folder followed by each file name,
     * every part ended by a null and the list by a second one.
     */
    private fun parseSelection(buffer: Memory): List<File> {
        val parts = mutableListOf<String>()
        var offset = 0L
        while (offset < FILE_BUFFER_CHARS * 2L) {
            val part = buffer.getWideString(offset)
            if (part.isEmpty()) break
            parts += part
            offset += (part.length + 1) * 2L
        }
        return when (parts.size) {
            0 -> emptyList()
            1 -> listOf(File(parts[0]))
            else -> parts.drop(1).map { File(parts[0], it) }
        }
    }

    private fun wideString(value: String, terminators: Int = 1): Memory {
        val bytes = value.toByteArray(Charsets.UTF_16LE)
        return Memory(bytes.size + terminators * 2L).apply {
            clear()
            write(0, bytes, 0, bytes.size)
        }
    }

    // The Explorer dialogs need a COM apartment on the calling thread, and they block it
    // while open, so they get one thread of their own instead of borrowing a pool thread.
    private val dialogDispatcher = Executors.newSingleThreadExecutor { task ->
        Thread({
            ole32.CoInitializeEx(null, COINIT_APARTMENTTHREADED)
            task.run()
        }, "ryntra-file-dialogs").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    // ---- Bindings ----

    private interface Shell32 : Library {
        fun ShellExecuteW(hwnd: Pointer?, operation: WString?, file: WString, parameters: WString?, directory: WString?, show: Int): Pointer?
    }

    private interface User32 : Library {
        fun OpenClipboard(owner: Pointer?): Boolean
        fun EmptyClipboard(): Boolean
        fun CloseClipboard(): Boolean
        fun SetClipboardData(format: Int, memory: Pointer): Pointer?
        fun RegisterClipboardFormatW(name: WString): Int
        fun GetForegroundWindow(): Pointer?
    }

    private interface Kernel32 : Library {
        fun GlobalAlloc(flags: Int, bytes: Long): Pointer?
        fun GlobalLock(memory: Pointer): Pointer?
        fun GlobalUnlock(memory: Pointer): Boolean
        fun GlobalFree(memory: Pointer): Pointer?
    }

    private interface Comdlg32 : Library {
        fun GetOpenFileNameW(dialog: Pointer): Boolean
        fun GetSaveFileNameW(dialog: Pointer): Boolean
    }

    private interface Ole32 : Library {
        fun CoInitializeEx(reserved: Pointer?, mode: Int): Int
    }

    private val shell32 by lazy { Native.load("shell32", Shell32::class.java) }
    private val user32 by lazy { Native.load("user32", User32::class.java) }
    private val kernel32 by lazy { Native.load("kernel32", Kernel32::class.java) }
    private val comdlg32 by lazy { Native.load("comdlg32", Comdlg32::class.java) }
    private val ole32 by lazy { Native.load("ole32", Ole32::class.java) }

    private const val SW_SHOWNORMAL = 1
    private const val CF_UNICODETEXT = 13
    private const val CF_DIB = 8
    private const val GMEM_MOVEABLE = 0x0002
    private const val BI_RGB = 0
    private const val BITMAPINFOHEADER_SIZE = 40
    private const val CLIPBOARD_ATTEMPTS = 10
    private const val CLIPBOARD_RETRY_MILLIS = 20L

    private const val OPENFILENAMEW_SIZE = 152L
    private const val FILE_BUFFER_CHARS = 32_768
    private const val OFN_OVERWRITEPROMPT = 0x00000002
    private const val OFN_NOCHANGEDIR = 0x00000008
    private const val OFN_ALLOWMULTISELECT = 0x00000200
    private const val OFN_PATHMUSTEXIST = 0x00000800
    private const val OFN_FILEMUSTEXIST = 0x00001000
    private const val OFN_EXPLORER = 0x00080000
    private const val COINIT_APARTMENTTHREADED = 0x2
}

private fun writeInt(target: ByteArray, offset: Int, value: Int) {
    target[offset] = value.toByte()
    target[offset + 1] = (value shr 8).toByte()
    target[offset + 2] = (value shr 16).toByte()
    target[offset + 3] = (value shr 24).toByte()
}

private fun writeShort(target: ByteArray, offset: Int, value: Int) {
    target[offset] = value.toByte()
    target[offset + 1] = (value shr 8).toByte()
}
