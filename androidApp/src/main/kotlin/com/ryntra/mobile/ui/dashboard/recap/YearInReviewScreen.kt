package com.ryntra.mobile.ui.dashboard.recap

import android.graphics.Bitmap
import android.util.Log
import java.io.IOException
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.dashboard.project.sharecard.createShareCardUri
import com.ryntra.mobile.ui.dashboard.project.sharecard.openShareCardChooser
import com.ryntra.shared.model.YearInReview

/** The year in review over the whole screen, system bars hidden, shared as a PNG card. */
@Composable
fun YearInReviewScreen(
    year: Int,
    load: suspend (Int) -> YearInReview,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val chooserTitle = stringResource(R.string.recap_share)
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        ImmersiveWindow()
        YearInReviewContent(
            year = year,
            load = load,
            shareLabel = chooserTitle,
            onShare = { image ->
                val bitmap = image.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
                try {
                    val uri = context.createShareCardUri(bitmap, "ryntra-$year")
                    context.openShareCardChooser(uri, chooserTitle)
                } catch (e: IOException) {
                    Log.e("YearInReview", "Could not write the summary card", e)
                } catch (e: IllegalStateException) {
                    Log.e("YearInReview", "Could not export the summary card", e)
                } finally {
                    bitmap.recycle()
                }
            },
            onClose = onClose,
        )
    }
}

@Composable
private fun ImmersiveWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, view).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }
}
