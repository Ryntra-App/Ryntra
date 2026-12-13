package com.ryntra.mobile.ui.dashboard.recap

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.YearInReview
import kotlinx.coroutines.CancellationException

private sealed interface RecapLoad {
    data object Loading : RecapLoad
    data class Ready(val recap: YearInReview) : RecapLoad
    data object Failed : RecapLoad
}

/**
 * Loads the year and plays it. On a phone the stories fill the screen; on anything wider
 * they keep a portrait frame in the middle, since every story is laid out for one.
 */
@Composable
internal fun YearInReviewContent(
    year: Int,
    load: suspend (Int) -> YearInReview,
    shareLabel: String,
    onShare: suspend (ImageBitmap) -> Unit,
    onClose: () -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<RecapLoad>(RecapLoad.Loading) }
    LaunchedEffect(attempt) {
        state = RecapLoad.Loading
        state = try {
            RecapLoad.Ready(load(year))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RecapLoad.Failed
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(Color.Black),
    ) {
        val isWide = maxWidth > maxHeight * 0.7f
        val frame = if (isWide) {
            Modifier
                .padding(vertical = 24.dp)
                .fillMaxHeight()
                .width(min(maxHeight * 0.5625f, 480.dp))
                .clip(RoundedCornerShape(28.dp))
        } else {
            Modifier.fillMaxSize()
        }
        Box(modifier = frame) {
            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) },
                contentKey = { it::class },
                label = "Recap load",
            ) { shown ->
                when (shown) {
                    RecapLoad.Loading -> RecapLoading(year)
                    RecapLoad.Failed -> RecapFailed(onRetry = { attempt++ }, onClose = onClose)
                    is RecapLoad.Ready -> RecapStoryPlayer(shown.recap, shareLabel = shareLabel, onShare = onShare, onClose = onClose)
                }
            }
        }
    }
}

@Composable
private fun RecapLoading(year: Int) {
    val pulse by rememberInfiniteTransition(label = "Recap loading").animateFloat(
        initialValue = 0.55f,
        targetValue = if (RyntraDesign.motion.isReduced) 0.55f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "Recap loading pulse",
    )
    Box(modifier = Modifier.fillMaxSize()) {
        RecapBackdrop(RecapPalettes.intro, RecapScene.Burst)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(32.dp),
        ) {
            Text(
                text = year.toString(),
                color = Color.White,
                fontSize = 96.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-4).sp,
                modifier = Modifier.graphicsLayer { alpha = pulse },
            )
            Text(
                text = stringResource(R.string.recap_loading),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                text = stringResource(R.string.recap_loading_hint),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun RecapFailed(onRetry: () -> Unit, onClose: () -> Unit) {
    val ink = RecapPalettes.topProject.ink
    Box(modifier = Modifier.fillMaxSize()) {
        RecapBackdrop(RecapPalettes.topProject, RecapScene.Spotlight)
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(32.dp),
        ) {
            Text(stringResource(R.string.recap_error), color = ink, fontSize = 28.sp, fontWeight = FontWeight.Black, lineHeight = 33.sp)
            Text(
                stringResource(R.string.recap_error_hint),
                color = ink.copy(alpha = 0.78f),
                fontSize = 16.sp,
                lineHeight = 22.sp,
                modifier = Modifier.padding(top = 12.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 24.dp)) {
                TextButton(onClick = onRetry, modifier = Modifier.clip(CircleShape).background(ink)) {
                    Text(stringResource(R.string.common_retry), color = RecapPalettes.topProject.base, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onClose, modifier = Modifier.clip(CircleShape).background(ink.copy(alpha = 0.14f))) {
                    Text(stringResource(R.string.recap_close), color = ink, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
