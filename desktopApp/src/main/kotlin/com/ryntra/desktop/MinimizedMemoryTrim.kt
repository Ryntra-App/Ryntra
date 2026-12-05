package com.ryntra.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.ryntra.mobile.platform.DesktopOs
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import dev.nucleusframework.application.NucleusWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A minimized Ryntra only needs to keep polling for notifications, so it gives memory
 * back the way Telegram and Discord do: decoded images are dropped (they reload from the
 * disk cache), the heap is collected and shrunk, and the freed pages go back to the
 * system. Restoring the window brings back in what it touches.
 *
 * Waits a few seconds first, so a quick minimize-and-restore costs nothing.
 */
@Composable
fun TrimMemoryWhenMinimized(window: NucleusWindow) {
    LaunchedEffect(window) {
        window.minimizedFlow.collectLatest { isMinimized ->
            if (!isMinimized) return@collectLatest
            delay(SETTLE_DELAY)
            withContext(Dispatchers.IO) {
                clearImageMemory()
                System.gc()
                // Let the collector's freed pages settle before handing them back.
                delay(GC_SETTLE_DELAY)
                ProcessWorkingSet.empty()
            }
        }
    }
}

/**
 * Hands freed memory back to the system: on Windows the working set is paged out; on
 * Linux glibc is asked to return the free heap pages it keeps, which is what a desktop
 * JVM process accumulates there.
 */
private object ProcessWorkingSet {
    private interface Kernel32 : Library {
        fun GetCurrentProcess(): Pointer
        fun K32EmptyWorkingSet(process: Pointer): Boolean
    }

    private interface LibC : Library {
        fun malloc_trim(pad: Long): Int
    }

    private val trim: (() -> Unit)? by lazy {
        runCatching<(() -> Unit)?> {
            when (DesktopOs.current) {
                DesktopOs.Windows -> Native.load("kernel32", Kernel32::class.java).let { api ->
                    { api.K32EmptyWorkingSet(api.GetCurrentProcess()) }
                }
                DesktopOs.Linux -> Native.load("c", LibC::class.java).let { libc -> { libc.malloc_trim(0) } }
                DesktopOs.Other -> null
            }
        }.getOrNull()
    }

    fun empty() {
        trim?.invoke()
    }
}

private val SETTLE_DELAY = 4.seconds
private val GC_SETTLE_DELAY = 300.milliseconds
