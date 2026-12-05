package com.ryntra.mobile.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ryntra.shared.model.ProjectFileUpload
import com.ryntra.shared.model.ProjectUploadLimits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Desktop replacements for the Android platform helpers the ported screens
 * call: photo picker, content resolver, clipboard, Toast, DateUtils and the
 * ICU compact decimal format.
 */
object DesktopPlatform {

    /** Message shown by the transient toast host rendered by [ToastHost]. */
    var toastMessage: String? by mutableStateOf(null)
        private set

    fun toast(message: String?) {
        toastMessage = message
    }

    /** Opens the Windows file dialog; returns the chosen files, or an empty list when cancelled. */
    suspend fun pickFiles(
        title: String,
        extensions: List<String>? = null,
        description: String? = null,
        multiple: Boolean = false,
    ): List<File> {
        val filter = extensions?.takeIf(List<String>::isNotEmpty)?.let {
            PlatformShell.FileFilter(description ?: it.joinToString(", ") { extension -> extension.uppercase() }, it)
        }
        return PlatformShell.current.pickFiles(title, filter, multiple)
    }

    /** Asks where to save with the Windows save dialog; returns the path or null when cancelled. */
    suspend fun pickSaveLocation(title: String, suggestedName: String): File? =
        PlatformShell.current.pickSaveLocation(title, suggestedName)

    fun copyToClipboard(text: String) {
        // A busy clipboard or, on Linux, a missing clipboard tool is reported, not thrown.
        runCatching { PlatformShell.current.copyText(text) }
            .onFailure { toast(it.message) }
    }

    /** Replaces android.text.format.DateUtils.getRelativeTimeSpanString for UNIX timestamps. */
    fun relativeTimeSpan(thenMillis: Long): String {
        val delta = System.currentTimeMillis() - thenMillis
        val seconds = delta / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24
        return when {
            seconds < 45 -> "just now"
            minutes < 45 -> "${maxOf(minutes, 1L)} min ago"
            hours < 22 -> "$hours hr ago"
            days < 28 -> "$days d ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(thenMillis))
        }
    }

    /** Replaces android.icu.text.CompactDecimalFormat for the 1.2K / 3.4M style. */
    fun compactNumber(value: Long): String {
        val format = compactNumberFormatter()
        return format.format(value)
    }

    /** A reusable formatter for the 1.2K / 3.4M style. */
    fun compactNumberFormatter(): NumberFormat {
        val format = NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT)
        format.maximumFractionDigits = 1
        return format
    }
}

/** Toast equivalent for the desktop shell; the host renders the transient message. */
@Composable
fun ToastHost() {
    val message = DesktopPlatform.toastMessage ?: return
    LaunchedEffect(message) {
        delay(TOAST_MILLIS)
        if (DesktopPlatform.toastMessage == message) DesktopPlatform.toast(null)
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            tonalElevation = 6.dp,
            shape = RoundedCornerShape(8.dp),
            shadowElevation = 6.dp,
        ) {
            Text(
                text = message,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

private const val TOAST_MILLIS = 2_500L

/**
 * Desktop port of the Android image reader. Enforces [maxBytes] while
 * streaming so oversized files are rejected early.
 */
object ImageUploadReader {
    fun read(
        file: File,
        fallbackName: String,
        maxBytes: Int,
    ): ProjectFileUpload? {
        val contentType = contentTypeFor(file) ?: return null
        if (!contentType.startsWith("image/")) return null
        val bytes = file.inputStream().use { stream ->
            stream.readBytesLimited(maxBytes)
        } ?: return null
        return ProjectFileUpload(
            fileName = file.name.ifBlank { fallbackName },
            contentType = contentType,
            bytes = bytes,
        )
    }
}

/** Reads user-picked version files into uploads, enforcing the shared upload limit. */
internal suspend fun readVersionUploads(
    files: List<File>,
    existingFiles: List<ProjectFileUpload>,
): Result<List<ProjectFileUpload>> = withContext(Dispatchers.IO) {
    runCatching {
        val uploads = files.map(::readVersionUpload)
        val merged = (existingFiles + uploads).distinctBy(ProjectFileUpload::fileName)
        require(merged.sumOf { it.bytes.size.toLong() } <= ProjectUploadLimits.VERSION_FILES_BYTES) {
            "Version files must be 128 MiB or smaller in total."
        }
        merged
    }
}

private fun readVersionUpload(file: File): ProjectFileUpload {
    require(file.length() <= MAX_VERSION_BYTES) { "Version files must be 128 MiB or smaller in total." }
    val bytes = file.inputStream().use { it.readBytes() }
    require(bytes.isNotEmpty()) { "Unable to read the selected file." }
    return ProjectFileUpload(file.name, contentTypeFor(file) ?: "application/octet-stream", bytes)
}

private fun InputStream.readBytesLimited(maxBytes: Int): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0
    while (true) {
        val count = read(buffer)
        if (count <= 0) break
        total += count
        if (total > maxBytes) return null
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

internal fun contentTypeFor(file: File): String? = when (file.extension.lowercase()) {
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "webp" -> "image/webp"
    "gif" -> "image/gif"
    "avif" -> "image/avif"
    "jar" -> "application/java-archive"
    "zip" -> "application/zip"
    "litemod" -> "application/octet-stream"
    "mrpack" -> "application/x-modrinth-pack"
    "txt", "md" -> "text/plain"
    "json" -> "application/json"
    "toml" -> "text/plain"
    else -> null
}

private const val MAX_VERSION_BYTES = ProjectUploadLimits.VERSION_FILES_BYTES
