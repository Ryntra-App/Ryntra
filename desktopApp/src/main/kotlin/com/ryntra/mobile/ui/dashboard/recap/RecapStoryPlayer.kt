package com.ryntra.mobile.ui.dashboard.recap

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.YearInReview
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays the stories one after another like the year-end recaps in music apps: segments
 * fill at the top, a tap on the right or left third moves on or back, holding pauses,
 * and a swipe down closes. Arrow keys, space and Escape do the same with a keyboard.
 * The summary at the end waits instead of timing out.
 */
@Composable
internal fun RecapStoryPlayer(
    recap: YearInReview,
    shareLabel: String,
    onShare: suspend (ImageBitmap) -> Unit,
    onClose: () -> Unit,
) {
    val stories = remember(recap) { recap.stories() }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var replays by remember { mutableIntStateOf(0) }
    var isPaused by remember { mutableStateOf(false) }
    val story = stories[index]
    val progress = remember(index, replays) { Animatable(0f) }
    val dismissOffset = remember { Animatable(0f) }
    val dismissThreshold = with(LocalDensity.current) { 140.dp.toPx() }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val haptics = LocalHapticFeedback.current
    val isReduced = RyntraDesign.motion.isReduced
    // The bar and close button switch to dark over the light stories, in step with the fade
    val chromeInk by animateColorAsState(story.palette.ink, tween(if (isReduced) 0 else 400), label = "Recap chrome ink")

    fun next() {
        if (index < stories.lastIndex) index++
    }
    fun previous() {
        if (index > 0) index-- else replays++
    }

    LaunchedEffect(progress, isPaused) {
        if (story == RecapStory.Summary || isPaused) return@LaunchedEffect
        val remaining = ((1f - progress.value) * story.durationMillis).toInt()
        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
        next()
    }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionRight, Key.Spacebar -> next()
                    Key.DirectionLeft -> previous()
                    Key.Escape -> onClose()
                    else -> return@onKeyEvent false
                }
                true
            }
            .graphicsLayer {
                val pulled = dismissOffset.value
                translationY = pulled
                val scale = 1f - (pulled / dismissThreshold).coerceIn(0f, 1f) * 0.08f
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(stories.size) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    },
                    // Without this a long hold to read would end in a tap and skip the story.
                    onLongPress = {},
                    onTap = { offset ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (offset.x < size.width / 3f) previous() else next()
                    },
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (dismissOffset.value > dismissThreshold) onClose() else dismissOffset.animateTo(0f, spring())
                        }
                    },
                    onDragCancel = { scope.launch { dismissOffset.animateTo(0f, spring()) } },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        scope.launch { dismissOffset.snapTo((dismissOffset.value + amount).coerceAtLeast(0f)) }
                    },
                )
            },
    ) {
        AnimatedContent(
            targetState = index to replays,
            transitionSpec = {
                if (isReduced) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (fadeIn(tween(520)) + scaleIn(tween(700, easing = RecapEaseOut), initialScale = 1.08f))
                        .togetherWith(fadeOut(tween(260)))
                }
            },
            label = "Recap story",
            modifier = Modifier.fillMaxSize(),
        ) { (shown, _) ->
            val shownStory = stories[shown]
            CompositionLocalProvider(LocalRecapPalette provides shownStory.palette) {
                Box(modifier = Modifier.fillMaxSize()) {
                    RecapBackdrop(shownStory.palette, shownStory.scene)
                    if (shownStory == RecapStory.Summary) {
                        SummaryStory(recap, shareLabel = shareLabel, onShare = onShare, onReplay = { index = 0; replays++ })
                    } else {
                        RecapStoryPage(shownStory, recap)
                    }
                    if (shown == 0) PauseHint(modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        StoryChrome(
            count = stories.size,
            index = index,
            progress = progress.value,
            year = recap.year,
            ink = chromeInk,
            onClose = onClose,
        )
    }
}

/** Tells first-time viewers that the stories can be held and tapped; it fades on its own. */
@Composable
private fun PauseHint(modifier: Modifier = Modifier) {
    val isReduced = RyntraDesign.motion.isReduced
    val visibility = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(PAUSE_HINT_DELAY_MILLIS)
        visibility.animateTo(1f, tween(if (isReduced) 0 else 500))
        delay(PAUSE_HINT_SHOWN_MILLIS)
        visibility.animateTo(0f, tween(if (isReduced) 0 else 700))
    }
    Text(
        text = stringResource(R.string.recap_hold_hint),
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .padding(bottom = 22.dp)
            .graphicsLayer { alpha = visibility.value }
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun StoryChrome(count: Int, index: Int, progress: Float, year: Int, ink: Color, onClose: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(end = 8.dp)) {
            repeat(count) { segment ->
                val fill = when {
                    segment < index -> 1f
                    segment == index -> progress
                    else -> 0f
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.28f)),
                ) {
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(fill).background(ink))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(
                text = "Ryntra · $year",
                color = ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Lucide.X, contentDescription = stringResource(R.string.recap_close), tint = ink, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/**
 * How long a story stays up before moving on. The first second or two is the build-up
 * animation, so seven seconds left too little to read; lists get the longest.
 */
private val RecapStory.durationMillis: Int
    get() = when (this) {
        RecapStory.Intro -> 9_000
        RecapStory.Ranking, RecapStory.Releases, RecapStory.NewProjects, RecapStory.Contributions -> 14_000
        else -> 11_000
    }

private const val PAUSE_HINT_DELAY_MILLIS = 1_500L
private const val PAUSE_HINT_SHOWN_MILLIS = 5_000L
