package com.ryntra.mobile.ui.dashboard.recap

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Share2
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.formatCurrency
import com.ryntra.shared.model.WALLET_CURRENCY
import com.ryntra.shared.model.YearInReview
import kotlinx.coroutines.launch

/**
 * The last story: the year as a 9:16 poster, which is also exactly the image that gets
 * shared, sized for a story on any network. Earnings are the one figure people often
 * keep to themselves, so they can be taken off the poster before it goes out.
 */
@Composable
internal fun SummaryStory(
    recap: YearInReview,
    shareLabel: String,
    onShare: suspend (ImageBitmap) -> Unit,
    onReplay: () -> Unit,
) {
    val poster = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var isSharing by remember { mutableStateOf(false) }
    var showsEarnings by rememberSaveable { mutableStateOf(true) }
    val hasEarnings = recap.hasEarnings
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 20.dp),
    ) {
        SummaryPoster(
            recap = recap,
            showsEarnings = showsEarnings && hasEarnings,
            modifier = Modifier
                .weight(1f, fill = false)
                .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                .recapReveal(0)
                .drawWithContent {
                    poster.record { this@drawWithContent.drawContent() }
                    drawLayer(poster)
                },
        )
        if (hasEarnings) {
            EarningsToggle(
                isShown = showsEarnings,
                onToggle = { showsEarnings = !showsEarnings },
                modifier = Modifier.padding(top = 14.dp).recapReveal(1),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp).recapReveal(2)) {
            TextButton(
                onClick = {
                    scope.launch {
                        isSharing = true
                        try {
                            onShare(poster.toImageBitmap())
                        } finally {
                            isSharing = false
                        }
                    }
                },
                enabled = !isSharing,
                modifier = Modifier.clip(CircleShape).background(Color.White),
            ) {
                if (isSharing) {
                    CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Lucide.Share2, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                }
                Text(shareLabel, color = Color.Black, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, end = 6.dp))
            }
            TextButton(onClick = onReplay, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.16f))) {
                Icon(Lucide.RotateCcw, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.recap_replay),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp, end = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun EarningsToggle(isShown: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val background by animateColorAsState(
        if (isShown) Color.White.copy(alpha = 0.12f) else RecapPalettes.summary.accent.copy(alpha = 0.22f),
        label = "Earnings toggle",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(if (isShown) Lucide.Eye else Lucide.EyeOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(if (isShown) R.string.recap_earnings_hide else R.string.recap_earnings_show),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun SummaryPoster(recap: YearInReview, showsEarnings: Boolean, modifier: Modifier = Modifier) {
    val palette = RecapPalettes.summary
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp)),
    ) {
        RecapBackdrop(palette, RecapScene.Poster, modifier = Modifier.matchParentSize())
        Column(modifier = Modifier.fillMaxSize().padding(22.dp)) {
            Text(
                text = stringResource(R.string.recap_kicker).uppercase(),
                color = palette.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.2.sp,
            )
            Text(
                text = recap.year.toString(),
                style = TextStyle(
                    brush = Brush.linearGradient(listOf(Color.White, palette.accent)),
                    fontSize = 84.sp,
                    lineHeight = 84.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-4).sp,
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                AsyncImage(
                    model = recap.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                )
                Text(
                    text = recap.username,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            recap.topProjects.firstOrNull()?.let { top ->
                PosterPanel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProjectIcon(top.project, size = 46, order = -1)
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text(
                                stringResource(R.string.recap_top_kicker).uppercase(),
                                color = palette.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.6.sp,
                            )
                            Text(top.project.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            PosterPanel {
                summaryStats(recap, showsEarnings).chunked(2).forEachIndexed { index, row ->
                    Row(modifier = Modifier.fillMaxWidth().padding(top = if (index == 0) 0.dp else 12.dp)) {
                        row.forEach { (label, value) ->
                            Column(modifier = Modifier.weight(1f)) {
                                Text(value, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(label, color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, maxLines = 1)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Text(
                text = "Ryntra · ryntra.sawiq.org",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/** A dark glass panel, so the figures stay readable over the brightest part of the scene. */
@Composable
private fun PosterPanel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        content = content,
    )
}

private val YearInReview.hasEarnings: Boolean get() = isRevenueAvailable && totals.revenue >= 0.01

/** Label and value for every figure the year actually has, in the order they matter. */
@Composable
private fun summaryStats(recap: YearInReview, showsEarnings: Boolean): List<Pair<String, String>> = buildList {
    add(stringResource(R.string.recap_stat_downloads) to formatRecapCount(recap.totals.downloads))
    if (recap.totals.views > 0) add(stringResource(R.string.recap_stat_views) to formatRecapCount(recap.totals.views))
    recap.busiestMonth?.let { add(stringResource(R.string.recap_stat_best_month) to recapMonthName(it.month)) }
    recap.releases?.let { add(stringResource(R.string.recap_stat_versions) to formatRecapCount(it.versionCount.toDouble())) }
    if (recap.newProjects.isNotEmpty()) {
        add(stringResource(R.string.recap_stat_new_projects) to recap.newProjects.size.toString())
    }
    if (showsEarnings) {
        add(stringResource(R.string.recap_stat_revenue) to formatCurrency(recap.totals.revenue, WALLET_CURRENCY))
    }
    if (recap.followers > 0) add(stringResource(R.string.recap_stat_followers) to formatRecapCount(recap.followers.toDouble()))
}.take(MAX_SUMMARY_STATS)

private const val MAX_SUMMARY_STATS = 6
