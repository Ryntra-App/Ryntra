package com.ryntra.mobile.ui.dashboard.recap

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ryntra.mobile.R
import com.ryntra.mobile.platform.DesktopPlatform
import com.ryntra.mobile.strings.stringResource
import com.ryntra.mobile.ui.dashboard.project.sharecard.copyShareCardImage
import com.ryntra.shared.model.YearInReview

/**
 * Desktop port of the Android story screen. There is no share sheet here, so the summary
 * card goes to the clipboard, ready to paste into Discord or a post.
 */
@Composable
fun YearInReviewScreen(
    year: Int,
    load: suspend (Int) -> YearInReview,
    onClose: () -> Unit,
) {
    val copiedMessage = stringResource(R.string.share_card_copied)
    val failedMessage = stringResource(R.string.share_card_error)
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        YearInReviewContent(
            year = year,
            load = load,
            shareLabel = stringResource(R.string.share_card_copy),
            onShare = { image ->
                try {
                    copyShareCardImage(image)
                    DesktopPlatform.toast(copiedMessage)
                } catch (e: IllegalStateException) {
                    DesktopPlatform.toast(failedMessage)
                }
            },
            onClose = onClose,
        )
    }
}
