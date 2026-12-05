package com.ryntra.mobile.ui.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.ryntra.mobile.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import com.ryntra.mobile.ui.dashboard.project.markdown.MarkdownBlockView
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.MarkdownBlock
import com.ryntra.shared.model.MarkdownParser
import com.ryntra.shared.updates.AppUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the dialog's main button does right now. [progress] (0..1) shows a bar instead of the
 * release notes' end, and [status] a line under it, while an in-app update downloads.
 */
internal data class AppUpdateAction(
    val label: String,
    val enabled: Boolean = true,
    val progress: Float? = null,
    val status: String? = null,
)

@Composable
internal fun AppUpdateDialog(
    update: AppUpdate,
    action: AppUpdateAction,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    val markdownBlocks by produceState<List<MarkdownBlock>>(emptyList(), update.notes) {
        value = withContext(Dispatchers.Default) { MarkdownParser.parse(update.notes) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = RyntraDesign.contentShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(top = 22.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "Update available",
                        color = RyntraDesign.colors.accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = update.title,
                        color = RyntraDesign.colors.labelPrimary,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Ryntra ${update.version}",
                        color = RyntraDesign.colors.labelSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp, max = 360.dp)
                        .padding(horizontal = 22.dp),
                ) {
                    if (markdownBlocks.isEmpty()) {
                        Text(
                            text = "A new release is ready to download.",
                            color = RyntraDesign.colors.labelSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            itemsIndexed(markdownBlocks) { index, block ->
                                Box(modifier = Modifier.padding(bottom = if (index == markdownBlocks.lastIndex) 0.dp else 2.dp)) {
                                    MarkdownBlockView(block)
                                }
                            }
                        }
                    }
                }

                if (action.progress != null || action.status != null) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        action.progress?.let { progress ->
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                                color = RyntraDesign.colors.accent,
                            )
                        }
                        action.status?.let { status ->
                            Text(
                                text = status,
                                color = RyntraDesign.colors.labelSecondary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Later")
                    }
                    TextButton(onClick = onAction, enabled = action.enabled) {
                        Text(action.label)
                    }
                }
            }
        }
    }
}
