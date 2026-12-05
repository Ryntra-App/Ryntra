package com.ryntra.mobile.platform

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Windows' middle-button autoscroll. Hold the wheel and move the mouse away from where it
 * was pressed: the page scrolls that way, faster the further the pointer goes. A click
 * without moving latches the mode until the next click, as in Windows' own lists.
 */
fun Modifier.middleClickAutoscroll(state: ScrollableState): Modifier = pointerInput(state) {
    val deadZone = DeadZone.toPx()
    coroutineScope {
        var scrolling: Job? = null
        var anchorY = 0f
        var pointerY = 0f

        fun startScrolling() = launch {
            var lastFrame = 0L
            while (isActive) {
                val delta = withFrameNanos { now ->
                    val elapsedMs = if (lastFrame == 0L) FRAME_MILLIS else (now - lastFrame) / 1_000_000f
                    lastFrame = now
                    val distance = pointerY - anchorY
                    val beyond = abs(distance) - deadZone
                    if (beyond <= 0f) {
                        0f
                    } else {
                        // Pixels per millisecond, growing faster the further the pointer goes.
                        val speed = beyond / SPEED_DIVISOR * (1f + beyond / ACCELERATION_RANGE)
                        sign(distance) * speed * elapsedMs
                    }
                }
                if (delta != 0f) state.scrollBy(delta)
            }
        }

        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                pointerY = event.changes.firstOrNull()?.position?.y ?: continue
                if (event.type != PointerEventType.Press) continue
                val latched = scrolling
                if (latched != null) {
                    // Any click ends a latched autoscroll and goes no further.
                    latched.cancel()
                    scrolling = null
                    event.consumeAll()
                    continue
                }
                if (!event.buttons.isTertiaryPressed) continue

                event.consumeAll()
                anchorY = pointerY
                val pressedAt = event.changes.first().uptimeMillis
                scrolling = startScrolling()
                val releasedAt = awaitTertiaryRelease { pointerY = it }
                val isClick = releasedAt - pressedAt < CLICK_MILLIS && abs(pointerY - anchorY) <= deadZone
                if (!isClick) {
                    scrolling?.cancel()
                    scrolling = null
                }
            }
        }
    }
}

/** Follows the pointer until the middle button comes up; returns when it did. */
private suspend fun AwaitPointerEventScope.awaitTertiaryRelease(onMove: (Float) -> Unit): Long {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.firstOrNull()?.position?.y?.let(onMove)
        if (event.type == PointerEventType.Release && !event.buttons.isTertiaryPressed) {
            event.consumeAll()
            return event.changes.first().uptimeMillis
        }
    }
}

private fun PointerEvent.consumeAll() = changes.forEach { it.consume() }

private val DeadZone = 12.dp
private const val FRAME_MILLIS = 16f
private const val SPEED_DIVISOR = 90f
private const val ACCELERATION_RANGE = 400f
private const val CLICK_MILLIS = 250L
