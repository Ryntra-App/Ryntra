package com.ryntra.mobile.ui.dashboard.project.sharecard

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.ImageBitmap
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Download
import com.ryntra.mobile.ui.components.OutlinedButton
import com.ryntra.mobile.ui.components.DesktopDialogFrame
import com.ryntra.mobile.ui.components.RyntraChoiceGroup
import com.ryntra.mobile.ui.components.ryntraChoiceToggleColors
import com.ryntra.mobile.ui.theme.RyntraDesign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.ryntra.mobile.ui.components.Button
import com.ryntra.mobile.ui.components.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.ryntra.mobile.ui.components.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.ryntra.mobile.ui.components.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.ryntra.mobile.strings.stringFor
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.ryntra.mobile.platform.DesktopPlatform
import com.ryntra.mobile.strings.stringResource
import com.ryntra.mobile.R
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.ProjectVersion
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ShareCardStudio(
    project: Project,
    versions: List<ProjectVersion>,
    onDismiss: () -> Unit,
) {
    val chooserTitle = stringResource(R.string.share_card_chooser)
    val exportErrorMessage = stringResource(R.string.share_card_error)
    val scope = rememberCoroutineScope()
    var format by rememberSaveable(project.id) { mutableStateOf(ShareCardFormat.Square) }
    var template by rememberSaveable(project.id) { mutableStateOf(ShareCardTemplate.Release) }
    val palettes = remember(project.id, project.color) { shareCardPalettes(project) }
    var paletteId by rememberSaveable(project.id) { mutableStateOf(PROJECT_PALETTE_ID) }
    var selectedVersionId by rememberSaveable(project.id) { mutableStateOf(versions.firstOrNull()?.id) }
    var headline by rememberSaveable(project.id) {
        mutableStateOf(defaultShareCardHeadline(ShareCardTemplate.Release, versions.firstOrNull()))
    }
    var description by rememberSaveable(project.id) {
        mutableStateOf(defaultShareCardDescription(project, ShareCardTemplate.Release, versions.firstOrNull()))
    }
    val previewGraphicsLayer = rememberGraphicsLayer()
    var isPreviewReady by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }
    val selectedVersion = versions.firstOrNull { it.id == selectedVersionId } ?: versions.firstOrNull()
    val palette = palettes.firstOrNull { it.id == paletteId } ?: palettes.first()

    // Both actions read the off-screen render at export size, never the on-screen preview.
    suspend fun captureCard(): ImageBitmap {
        val image = previewGraphicsLayer.toImageBitmap()
        check(image.width > 1 && image.height > 1) { "The share card has not finished rendering." }
        check(abs(image.width.toFloat() / image.height - format.ratio) < 0.02f) {
            "The share card has stale dimensions."
        }
        return image
    }

    fun export(action: suspend (ImageBitmap) -> Unit) {
        scope.launch {
            isExporting = true
            exportError = null
            try {
                action(captureCard())
            } catch (error: Exception) {
                System.err.println("Ryntra share card export failed: $error")
                exportError = exportErrorMessage
            } finally {
                isExporting = false
            }
        }
    }

    val canExport = isPreviewReady && !isExporting && headline.isNotBlank()
    val savedMessage = stringResource(R.string.share_card_saved)
    val copiedMessage = stringResource(R.string.share_card_copied)

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DesktopDialogFrame(
            onScrimClick = { if (!isExporting) onDismiss() },
            maxWidth = 1360.dp,
            maxHeight = 940.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // The export renders from this persistent copy at full export size, wider
                // than the window if need be, so the PNG never comes out at preview size.
                // It sits under the studio, which is opaque everywhere, and is clipped to its
                // own box: unclipped, the oversized render showed past the studio's edges.
                val exportWidth = with(LocalDensity.current) { format.exportWidthPx.toDp() }
                Box(modifier = Modifier.fillMaxSize().clipToBounds().clearAndSetSemantics { }) {
                    ShareCardPreview(
                        project = project,
                        version = selectedVersion,
                        template = template,
                        format = format,
                        palette = palette,
                        headline = headline,
                        description = description,
                        modifier = Modifier
                            .requiredSize(exportWidth, exportWidth / format.ratio)
                            .onSizeChanged { isPreviewReady = it.width > 1 && it.height > 1 }
                            .drawWithContent {
                                previewGraphicsLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(previewGraphicsLayer)
                            },
                    )
                }

                Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    StudioHeader(
                        isExporting = isExporting,
                        canExport = canExport,
                        errorMessage = exportError,
                        onClose = onDismiss,
                        onCopy = {
                            export { image ->
                                copyShareCardImage(image)
                                DesktopPlatform.toast(copiedMessage)
                            }
                        },
                        onSave = {
                            export { image ->
                                val saved = saveShareCardImage(image, projectSlug = project.slug ?: project.id)
                                if (saved != null) DesktopPlatform.toast(savedMessage)
                            }
                        },
                    )
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        // The stage fits the whole card in view at any window size, so a
                        // story or a wide banner is never cropped by the screen.
                        BoxWithConstraints(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(start = 20.dp, end = 12.dp, bottom = 20.dp)
                                .clip(MaterialTheme.shapes.extraLarge)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(28.dp),
                        ) {
                            val cardWidth = minOf(maxWidth, maxHeight * format.ratio)
                            ShareCardPreview(
                                project = project,
                                version = selectedVersion,
                                template = template,
                                format = format,
                                palette = palette,
                                headline = headline,
                                description = description,
                                modifier = Modifier.size(cardWidth, cardWidth / format.ratio),
                            )
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(24.dp),
                            contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 24.dp, bottom = 28.dp),
                            modifier = Modifier.width(StudioPanelWidth).fillMaxHeight(),
                        ) {
                            item(key = "template") {
                                StudioChoiceSection(stringResource(R.string.share_card_template)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ShareCardTemplate.entries.forEach { option ->
                                            ToggleButton(
                                                colors = ryntraChoiceToggleColors(),
                                                checked = template == option,
                                                onCheckedChange = {
                                                    template = option
                                                    headline = defaultShareCardHeadline(option, selectedVersion)
                                                    description = defaultShareCardDescription(project, option, selectedVersion)
                                                },
                                                modifier = Modifier.semantics { role = Role.RadioButton },
                                            ) {
                                                Text(stringResource(option.labelRes), maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "format") {
                                StudioChoiceSection(stringResource(R.string.share_card_format)) {
                                    RyntraChoiceGroup(
                                        options = ShareCardFormat.entries,
                                        isChecked = { it == format },
                                        onToggle = { format = it },
                                        label = { stringResource(it.labelRes) },
                                    )
                                }
                            }
                            item(key = "style") {
                                StudioChoiceSection(stringResource(R.string.share_card_style)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        palettes.forEach { option ->
                                            PaletteChoice(
                                                palette = option,
                                                selected = option.id == paletteId,
                                                onClick = { paletteId = option.id },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                            if (versions.isNotEmpty()) {
                                item(key = "version") {
                                    StudioChoiceSection(stringResource(R.string.share_card_version)) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            versions.take(MaxVersionChoices).forEach { version ->
                                                FilterChip(
                                                    selected = selectedVersion?.id == version.id,
                                                    onClick = {
                                                        selectedVersionId = version.id
                                                        headline = defaultShareCardHeadline(template, version)
                                                        description = defaultShareCardDescription(project, template, version)
                                                    },
                                                    label = {
                                                        Text(
                                                            version.versionNumber + version.loaders.firstOrNull()?.let {
                                                                " · ${it.replaceFirstChar(Char::uppercase)}"
                                                            }.orEmpty(),
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "headline") {
                                OutlinedTextField(
                                    value = headline,
                                    onValueChange = { if (it.length <= 90) headline = it },
                                    label = { Text(stringResource(R.string.share_card_headline)) },
                                    supportingText = { Text(stringResource(R.string.share_card_headline_hint, headline.length)) },
                                    minLines = 2,
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            item(key = "description") {
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { if (it.length <= 240) description = it },
                                    label = { Text(stringResource(R.string.share_card_description)) },
                                    supportingText = {
                                        Text(stringResource(R.string.share_card_description_hint, description.length))
                                    },
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Title on the left; the two ways to get the card out of the app on the right. */
@Composable
private fun StudioHeader(
    isExporting: Boolean,
    canExport: Boolean,
    errorMessage: String?,
    onClose: () -> Unit,
    onCopy: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 24.dp, bottom = 16.dp),
    ) {
        IconButton(onClick = onClose, enabled = !isExporting) {
            Icon(Lucide.X, contentDescription = stringResource(R.string.share_card_close))
        }
        Column(modifier = Modifier.padding(start = 4.dp).weight(1f)) {
            Text(
                stringResource(R.string.share_card_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = errorMessage ?: stringResource(R.string.share_card_subtitle),
                color = if (errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedButton(onClick = onCopy, enabled = canExport) {
            Icon(Lucide.Copy, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.share_card_copy), modifier = Modifier.padding(start = 8.dp))
        }
        Button(onClick = onSave, enabled = canExport, modifier = Modifier.padding(start = 12.dp)) {
            if (isExporting) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(Lucide.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(
                text = stringResource(if (isExporting) R.string.share_card_preparing else R.string.share_card_save),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

private val StudioPanelWidth = 420.dp
private const val MaxVersionChoices = 12

@Composable
private fun StudioChoiceSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun PaletteChoice(
    palette: ShareCardPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (selected) colors.secondaryContainer else colors.surfaceContainer,
        animationSpec = RyntraDesign.effectsSpec(),
        label = "Palette tone",
    )
    Surface(
        selected = selected,
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
        ) {
            PalettePreview(palette = palette, selected = selected)
            Text(stringResource(palette.labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun PalettePreview(
    palette: ShareCardPalette,
    selected: Boolean,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(width = 54.dp, height = 34.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(palette.backgroundStart, palette.backgroundEnd)))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = shape,
            ),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 6.dp)
                .size(7.dp)
                .background(palette.accent, CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 7.dp, bottom = 10.dp)
                .size(width = 25.dp, height = 3.dp)
                .background(palette.foreground, CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 7.dp, bottom = 5.dp)
                .size(width = 17.dp, height = 2.dp)
                .background(palette.secondary, CircleShape),
        )
    }
}

private fun defaultShareCardHeadline(
    template: ShareCardTemplate,
    version: ProjectVersion?,
): String = when (template) {
    ShareCardTemplate.Release -> version?.versionNumber?.let {
        stringFor(R.string.share_card_default_release, it)
    } ?: stringFor(R.string.share_card_default_update)
    ShareCardTemplate.Milestone -> stringFor(R.string.share_card_default_milestone)
    ShareCardTemplate.Testers -> stringFor(R.string.share_card_default_testers)
}
private fun defaultShareCardDescription(
    project: Project,
    template: ShareCardTemplate,
    version: ProjectVersion?,
): String {
    val changelog = shareCardHighlights(version?.changelog.orEmpty())
    return if (template == ShareCardTemplate.Release && changelog.isNotEmpty()) {
        changelog.joinToString(separator = "\n") { "• $it" }
    } else {
        project.description.trim().take(240)
    }
}

