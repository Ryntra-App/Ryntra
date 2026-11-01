package com.ryntra.mobile.ui.dashboard.live

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.DropdownMenu
import com.ryntra.mobile.ui.components.formatExactCount
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.LiveDownloadCounter
import com.ryntra.shared.model.LiveTotals
import com.ryntra.shared.model.Project
import androidx.compose.material3.DropdownMenuItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The whole screen given to one number: total downloads, ticking live the way realtime
 * subscriber counters do. System bars hide, the screen stays on, and the controls fade
 * away until the screen is tapped.
 *
 * The ticking between Modrinth's batched recounts is [LiveDownloadCounter]'s estimate; the
 * real total replaces it every [LiveDownloadCounter.REFRESH_MILLIS].
 */
@Composable
fun LiveDownloadsScreen(
    projects: List<Project>,
    loadTotals: suspend (projectId: String?) -> LiveTotals,
    loadRate: suspend (projectId: String?) -> Double,
    onClose: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        ImmersiveWindow()
        LiveCounterContent(projects, loadTotals, loadRate, onClose)
    }
}

/** Hides the system bars and keeps the display awake for as long as the counter is open. */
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
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun LiveCounterContent(
    projects: List<Project>,
    loadTotals: suspend (String?) -> LiveTotals,
    loadRate: suspend (String?) -> Double,
    onClose: () -> Unit,
) {
    val colors = RyntraDesign.colors
    var projectId by rememberSaveable { mutableStateOf<String?>(null) }
    val scoped = projects.filter { projectId == null || it.id == projectId }
    val counter = remember(projectId) {
        LiveDownloadCounter(initialTotal = scoped.sumOf { it.downloads }, ratePerSecond = 0.0)
    }
    var displayed by remember(projectId) { mutableLongStateOf(counter.displayed) }
    var followers by remember(projectId) { mutableLongStateOf(scoped.sumOf { it.followers }) }
    var isConnected by remember(projectId) { mutableStateOf(true) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var controlsTouch by remember { mutableLongStateOf(0L) }

    LaunchedEffect(projectId) {
        launch {
            while (true) {
                attempt { loadRate(projectId) }?.let(counter::updateRate)
                delay(LiveDownloadCounter.RATE_REFRESH_MILLIS)
            }
        }
        launch {
            while (true) {
                val totals = attempt { loadTotals(projectId) }
                isConnected = totals != null
                if (totals != null) {
                    displayed = counter.confirm(totals.downloads)
                    followers = totals.followers
                }
                delay(LiveDownloadCounter.REFRESH_MILLIS)
            }
        }
        while (true) {
            val wait = counter.nextTickDelayMillis()
            if (wait == null) {
                // Nothing to estimate yet, or the estimate leads; wait for the next recount
                delay(IDLE_POLL_MILLIS)
            } else {
                delay(wait)
                displayed = counter.tick()
            }
        }
    }
    LaunchedEffect(areControlsVisible, controlsTouch) {
        if (areControlsVisible) {
            delay(CONTROLS_VISIBLE_MILLIS)
            areControlsVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                areControlsVisible = !areControlsVisible
                controlsTouch++
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        ) {
            LiveBadge(isConnected)
            RollingNumber(
                value = displayed,
                modifier = Modifier.padding(top = 18.dp),
            )
            Text(
                text = stringResource(R.string.live_downloads_label),
                color = colors.labelSecondary,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(top = 28.dp)) {
                Text(
                    text = stringResource(R.string.live_session_gain, formatExactCount(counter.sessionGain)),
                    color = colors.accent,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.live_followers, formatExactCount(followers)),
                    color = colors.labelSecondary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        AnimatedVisibility(
            visible = areControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
                ProjectScope(
                    projects = projects,
                    selectedId = projectId,
                    onSelect = { projectId = it },
                    modifier = Modifier.align(Alignment.TopStart),
                )
                IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(Lucide.X, contentDescription = stringResource(R.string.live_close), tint = colors.labelPrimary)
                }
                Text(
                    text = stringResource(R.string.live_estimate_hint),
                    color = colors.labelSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * The total with each digit rolling on its own, like a split-flap counter: only the
 * digits that change move. Digits are keyed from the right so a new thousands place
 * slides in at the left without disturbing the rest. The size shrinks to fit the width.
 */
@Composable
private fun RollingNumber(value: Long, modifier: Modifier = Modifier) {
    val text = formatExactCount(value)
    val reduceMotion = RyntraDesign.motion.isReduced
    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = modifier) {
        val fontSize = (maxWidth.value / (text.length * DIGIT_WIDTH_EM)).coerceIn(40f, 132f).sp
        val style = TextStyle(
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = RyntraDesign.colors.labelPrimary,
            fontFeatureSettings = "tnum",
        )
        Row(
            modifier = Modifier.semantics {
                contentDescription = text
                liveRegion = LiveRegionMode.Polite
            },
        ) {
            text.forEachIndexed { index, char ->
                key(text.length - index) {
                    AnimatedContent(
                        targetState = char,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                (slideInVertically(tween(ROLL_MILLIS)) { it } + fadeIn(tween(ROLL_MILLIS))) togetherWith
                                    (slideOutVertically(tween(ROLL_MILLIS)) { -it } + fadeOut(tween(ROLL_MILLIS)))
                            }
                        },
                        label = "Digit",
                    ) { digit ->
                        Text(text = digit.toString(), style = style)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveBadge(isConnected: Boolean) {
    val pulse by rememberInfiniteTransition(label = "Live pulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "Live dot",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .alpha(if (isConnected && !RyntraDesign.motion.isReduced) pulse else 1f)
                .background(if (isConnected) LiveRed else RyntraDesign.colors.labelSecondary, CircleShape),
        )
        Text(
            text = stringResource(if (isConnected) R.string.live_badge else R.string.live_reconnecting),
            color = if (isConnected) LiveRed else RyntraDesign.colors.labelSecondary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun ProjectScope(
    projects: List<Project>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isOpen by remember { mutableStateOf(false) }
    val allLabel = stringResource(R.string.live_all_projects)
    val label = projects.firstOrNull { it.id == selectedId }?.title ?: allLabel
    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(RyntraDesign.colors.surface, CircleShape)
                .clickable { isOpen = true }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(label, color = RyntraDesign.colors.labelPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Icon(
                Lucide.ChevronDown,
                contentDescription = null,
                tint = RyntraDesign.colors.labelSecondary,
                modifier = Modifier.padding(start = 6.dp).size(16.dp),
            )
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(text = { Text(allLabel) }, onClick = { isOpen = false; onSelect(null) })
            projects.sortedByDescending { it.downloads }.forEach { project ->
                DropdownMenuItem(text = { Text(project.title) }, onClick = { isOpen = false; onSelect(project.id) })
            }
        }
    }
}

/** A failed refresh keeps the last number on screen; the badge says it is reconnecting. */
private suspend fun <T> attempt(block: suspend () -> T): T? = try {
    block()
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    null
}

private val LiveRed = androidx.compose.ui.graphics.Color(0xFFFF3B30)
private const val ROLL_MILLIS = 320
private const val DIGIT_WIDTH_EM = 0.62f
private const val IDLE_POLL_MILLIS = 1_000L
private const val CONTROLS_VISIBLE_MILLIS = 3_500L
