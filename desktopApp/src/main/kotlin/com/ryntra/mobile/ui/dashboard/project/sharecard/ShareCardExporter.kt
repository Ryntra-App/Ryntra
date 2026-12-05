package com.ryntra.mobile.ui.dashboard.project.sharecard

import com.ryntra.mobile.platform.PlatformShell
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import com.ryntra.mobile.R
import com.ryntra.mobile.platform.DesktopPlatform
import com.ryntra.mobile.strings.stringFor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * Desktop port of the Android share-card exporter. The share sheet becomes a
 * save dialog: the card renders offscreen into a PNG and the user picks where
 * it lands.
 */
internal suspend fun saveShareCardImage(
    image: ImageBitmap,
    projectSlug: String,
): File? = withContext(Dispatchers.IO) {
    val safeSlug = projectSlug
        .lowercase()
        .replace(Regex("[^a-z0-9_-]+"), "-")
        .trim('-')
        .ifBlank { "project" }
        .take(48)
    val suggestedName = "$safeSlug-share-card.png"
    val target = DesktopPlatform.pickSaveLocation(stringFor(R.string.share_card_save), suggestedName)
        ?: return@withContext null

    val skiaBitmap = image.asSkiaBitmap()
    val skiaImage = Image.makeFromBitmap(skiaBitmap)
    val data = checkNotNull(skiaImage.encodeToData(EncodedImageFormat.PNG)) {
        "Could not encode the share card."
    }
    target.parentFile?.mkdirs()
    target.writeBytes(data.bytes)
    check(target.length() > 8) { "The exported share card is empty." }
    target
}
/** Puts the rendered card on the clipboard, ready to paste into Discord or a post. */
internal suspend fun copyShareCardImage(image: ImageBitmap) = withContext(Dispatchers.IO) {
    val bitmap = image.asSkiaBitmap()
    val info = ImageInfo(bitmap.width, bitmap.height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
    val pixels = checkNotNull(bitmap.readPixels(info, bitmap.width * 4, 0, 0)) {
        "Could not read the share card pixels."
    }
    val png = checkNotNull(Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)) {
        "Could not encode the share card."
    }
    PlatformShell.current.copyImage(bitmap.width, bitmap.height, pixels, png.bytes)
}
