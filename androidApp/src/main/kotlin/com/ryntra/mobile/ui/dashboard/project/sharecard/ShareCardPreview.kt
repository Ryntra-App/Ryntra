package com.ryntra.mobile.ui.dashboard.project.sharecard

import android.icu.text.CompactDecimalFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.ryntra.mobile.R
import com.ryntra.shared.model.Project
import com.ryntra.shared.model.ProjectBannerStyle
import com.ryntra.shared.model.ProjectVersion
import com.ryntra.shared.model.ShareCardFacts
import com.ryntra.shared.model.modrinthPath
import java.text.NumberFormat
import java.util.Locale

/**
 * [exportWidthPx] is the width of the image that is shared, whatever the screen: twice the
 * sizes feeds and stories display (1080, 1200x628, 1080x1920), so they stay sharp after the
 * platforms recompress them.
 */
internal enum class ShareCardFormat(
    val ratio: Float,
    @StringRes val labelRes: Int,
    val exportWidthPx: Int,
) {
    Square(1f, R.string.share_card_format_square, 2160),
    Post(1.91f, R.string.share_card_format_post, 2400),
    Story(9f / 16f, R.string.share_card_format_story, 1440),
}

internal enum class ShareCardTemplate(@StringRes val labelRes: Int) {
    Release(R.string.share_card_template_release),
    Milestone(R.string.share_card_template_milestone),
    Testers(R.string.share_card_template_testers),
}

internal data class ShareCardPalette(
    val id: String,
    @StringRes val labelRes: Int,
    val backgroundStart: Color,
    val backgroundEnd: Color,
    val foreground: Color,
    val secondary: Color,
    val accent: Color,
    val chip: Color,
    // The project palette lays the project's featured image under its colours.
    val showsBanner: Boolean = false,
)

/**
 * The project's own look first, built from the colour Modrinth derives from its icon with the
 * same gradient its banners use, then the fixed styles.
 */
internal fun shareCardPalettes(project: Project): List<ShareCardPalette> {
    val gradient = ProjectBannerStyle.gradient(project.color)
    val projectPalette = ShareCardPalette(
        id = PROJECT_PALETTE_ID,
        labelRes = R.string.share_card_style_project,
        backgroundStart = opaque(gradient.start),
        backgroundEnd = opaque(gradient.end),
        foreground = Color.White,
        secondary = Color.White.copy(alpha = 0.76f),
        accent = opaque(ProjectBannerStyle.accent(project.color)),
        chip = Color.White.copy(alpha = 0.16f),
        showsBanner = true,
    )
    return listOf(projectPalette) + fixedShareCardPalettes
}

internal const val PROJECT_PALETTE_ID = "project"

private fun opaque(rgb: Int) = Color(0xFF000000.toInt() or rgb)

private val fixedShareCardPalettes = listOf(
    ShareCardPalette(
        id = "midnight",
        labelRes = R.string.share_card_style_midnight,
        backgroundStart = Color(0xFF171B32),
        backgroundEnd = Color(0xFF090B17),
        foreground = Color(0xFFF4F2FF),
        secondary = Color(0xFFB9B8CF),
        accent = Color(0xFFA9B7FF),
        chip = Color(0xFF272D4B),
    ),
    ShareCardPalette(
        id = "moss",
        labelRes = R.string.share_card_style_moss,
        backgroundStart = Color(0xFF2A362A),
        backgroundEnd = Color(0xFF171F18),
        foreground = Color(0xFFF2F2E8),
        secondary = Color(0xFFC1C6B4),
        accent = Color(0xFFD7B26D),
        chip = Color(0xFF3B4938),
    ),
    ShareCardPalette(
        id = "paper",
        labelRes = R.string.share_card_style_paper,
        backgroundStart = Color(0xFFF4F1E8),
        backgroundEnd = Color(0xFFFFFCF3),
        foreground = Color(0xFF1D2A22),
        secondary = Color(0xFF59645D),
        accent = Color(0xFF296447),
        chip = Color(0xFFE0E8E1),
    ),
)

/**
 * The card itself. Every size is a fraction of the card's shorter side, so the same card
 * lays out identically in the narrow on-screen preview and in the full-width copy that is
 * exported: sizes in fixed dp made the story preview wrap differently from the image.
 */
@Composable
internal fun ShareCardPreview(
    project: Project,
    version: ProjectVersion?,
    template: ShareCardTemplate,
    format: ShareCardFormat,
    palette: ShareCardPalette,
    headline: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val deviceDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density = deviceDensity.density, fontScale = 1f),
    ) {
        BoxWithConstraints(modifier = modifier) {
            val unit = minOf(maxWidth, maxHeight) / 100f
            val scale = CardScale(unit)
            val isWide = format == ShareCardFormat.Post
            val isStory = format == ShareCardFormat.Story
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(unit * 6))
                    .background(Brush.linearGradient(listOf(palette.backgroundStart, palette.backgroundEnd))),
            ) {
                CardBackdrop(project, palette)
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxSize().padding(unit * if (isStory) 8 else 7),
                ) {
                    CardHeader(project, template, palette, scale, iconSize = unit * if (isStory) 18 else 15)
                    CardMessage(project, template, palette, scale, headline, description, isWide, isStory)
                    CardFooter(project, version, template, palette, scale, isWide)
                }
            }
        }
    }
}

/** Sizes as fractions of the card's shorter side; `sp` equals `dp` here, font scale is pinned to 1. */
private class CardScale(private val unit: Dp) {
    fun text(percent: Float): TextUnit = (unit.value * percent).sp
    fun space(percent: Float): Dp = unit * percent
}

@Composable
private fun CardBackdrop(project: Project, palette: ShareCardPalette) {
    val bannerUrl = project.bannerUrl
    if (palette.showsBanner && bannerUrl != null) {
        SoftwareImage(url = bannerUrl, modifier = Modifier.fillMaxSize())
        // Darken towards the text so any artwork stays readable, keeping the art visible up top.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to palette.backgroundEnd.copy(alpha = 0.45f),
                        0.45f to palette.backgroundEnd.copy(alpha = 0.72f),
                        1f to palette.backgroundEnd.copy(alpha = 0.96f),
                    ),
                ),
        )
    } else {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = palette.accent.copy(alpha = 0.14f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.92f, size.height * 0.08f),
            )
            drawCircle(
                color = palette.foreground.copy(alpha = 0.05f),
                radius = size.minDimension * 0.26f,
                center = Offset(size.width * 0.06f, size.height * 0.96f),
            )
        }
    }
}

@Composable
private fun CardHeader(
    project: Project,
    template: ShareCardTemplate,
    palette: ShareCardPalette,
    scale: CardScale,
    iconSize: Dp,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        ProjectMark(project = project, palette = palette, size = iconSize)
        Column(modifier = Modifier.padding(start = scale.space(3.5f)).weight(1f)) {
            Text(
                text = stringResource(template.eyebrowRes()),
                style = cardText(scale.text(3.2f), FontWeight.Bold, palette.accent, letterSpacing = 0.08f),
            )
            Text(
                text = project.title,
                style = cardText(scale.text(5.4f), FontWeight.Bold, palette.foreground),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = scale.space(0.6f)),
            )
        }
    }
}

@Composable
private fun CardMessage(
    project: Project,
    template: ShareCardTemplate,
    palette: ShareCardPalette,
    scale: CardScale,
    headline: String,
    description: String,
    isWide: Boolean,
    isStory: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (template == ShareCardTemplate.Milestone) {
            // A milestone leads with the number itself, the way a celebration post would.
            Text(
                text = NumberFormat.getIntegerInstance().format(project.downloads),
                style = cardText(scale.text(if (isStory) 19f else 17f), FontWeight.Black, palette.accent),
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.share_card_milestone_unit),
                style = cardText(scale.text(4.2f), FontWeight.SemiBold, palette.secondary),
                modifier = Modifier.padding(bottom = scale.space(3f)),
            )
        }
        Text(
            text = headline,
            style = cardText(
                scale.text(if (template == ShareCardTemplate.Milestone) 6.4f else if (isStory) 9.6f else 8.4f),
                FontWeight.Black,
                palette.foreground,
                lineHeight = 1.08f,
            ),
            maxLines = if (isWide) 2 else 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (description.isNotBlank()) {
            Text(
                text = description,
                style = cardText(scale.text(if (isStory) 4.0f else 3.6f), FontWeight.Normal, palette.secondary, lineHeight = 1.35f),
                maxLines = when {
                    isStory -> 8
                    isWide -> 2
                    else -> 4
                },
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = scale.space(3f)),
            )
        }
    }
}

@Composable
private fun CardFooter(
    project: Project,
    version: ProjectVersion?,
    template: ShareCardTemplate,
    palette: ShareCardPalette,
    scale: CardScale,
    isWide: Boolean,
) {
    val prereleaseLabel = when (version?.versionType) {
        "beta" -> stringResource(R.string.share_card_beta)
        "alpha" -> stringResource(R.string.share_card_alpha)
        else -> null
    }
    val tags = buildList {
        if (template != ShareCardTemplate.Milestone) {
            version?.versionNumber?.takeIf(String::isNotBlank)?.let(::add)
            prereleaseLabel?.let(::add)
        }
        version?.let { addAll(ShareCardFacts.loaderLabels(it.loaders)) }
        version?.let { ShareCardFacts.gameVersionSpan(it.gameVersions) }?.let(::add)
    }.take(if (isWide) 3 else 5)
    val compact = remember { CompactDecimalFormat.getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT) }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(scale.space(1.6f)),
                verticalArrangement = Arrangement.spacedBy(scale.space(1.6f)),
                maxLines = 2,
            ) {
                tags.forEach { tag -> ShareCardTag(tag, palette, scale) }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = scale.space(if (tags.isEmpty()) 0f else 3f)),
        ) {
            if (template != ShareCardTemplate.Milestone) {
                Text(
                    text = stringResource(
                        R.string.share_card_stats,
                        compact.format(project.downloads),
                        compact.format(project.followers),
                    ),
                    style = cardText(scale.text(3.1f), FontWeight.SemiBold, palette.foreground),
                    maxLines = 1,
                    modifier = Modifier.padding(end = scale.space(3f)),
                )
            }
            Text(
                text = "modrinth.com${project.modrinthPath()}",
                style = cardText(scale.text(3.1f), FontWeight.Normal, palette.secondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "RYNTRA",
                style = cardText(scale.text(3.1f), FontWeight.Bold, palette.secondary, letterSpacing = 0.12f),
                modifier = Modifier.padding(start = scale.space(2.5f)),
            )
        }
    }
}

@Composable
private fun ProjectMark(project: Project, palette: ShareCardPalette, size: Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(palette.chip),
    ) {
        Text(
            text = project.title.take(1).uppercase(),
            style = cardText((size.value * 0.46f).sp, FontWeight.Black, palette.foreground),
        )
        project.iconUrl?.let { url -> SoftwareImage(url = url, modifier = Modifier.fillMaxSize()) }
    }
}

/** Hardware bitmaps cannot be read back when the card is exported, so images load in software. */
@Composable
private fun SoftwareImage(url: String, modifier: Modifier) {
    val context = LocalContext.current
    val request = remember(context, url) {
        ImageRequest.Builder(context).data(url).allowHardware(false).build()
    }
    AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
}

@Composable
private fun ShareCardTag(text: String, palette: ShareCardPalette, scale: CardScale) {
    Text(
        text = text,
        style = cardText(scale.text(3.1f), FontWeight.SemiBold, palette.foreground),
        maxLines = 1,
        modifier = Modifier
            .background(palette.chip, CircleShape)
            .padding(horizontal = scale.space(2.6f), vertical = scale.space(1.3f)),
    )
}

private fun cardText(
    size: TextUnit,
    weight: FontWeight,
    color: Color,
    letterSpacing: Float = 0f,
    lineHeight: Float = 1.2f,
) = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = size,
    fontWeight = weight,
    color = color,
    letterSpacing = (size.value * letterSpacing).sp,
    lineHeight = (size.value * lineHeight).sp,
)

internal fun shareCardHighlights(changelog: String): List<String> = changelog
    .lineSequence()
    .map(String::trim)
    .map { it.removePrefix("-").removePrefix("*").removePrefix("+").trim() }
    .filter { it.isNotBlank() && !it.startsWith("#") }
    .map(::stripInlineMarkdown)
    .filter(String::isNotBlank)
    .map { if (it.length > 86) it.take(83).trimEnd() + "…" else it }
    .take(3)
    .toList()

private fun stripInlineMarkdown(value: String): String = value
    .replace(Regex("""!\[([^]]*)]\([^)]*\)"""), "")
    .replace(Regex("""\[([^]]+)]\([^)]*\)"""), "$1")
    .replace("**", "")
    .replace("__", "")
    .replace("`", "")
    .trim()

@StringRes
private fun ShareCardTemplate.eyebrowRes(): Int = when (this) {
    ShareCardTemplate.Release -> R.string.share_card_eyebrow_release
    ShareCardTemplate.Milestone -> R.string.share_card_eyebrow_milestone
    ShareCardTemplate.Testers -> R.string.share_card_eyebrow_testers
}
