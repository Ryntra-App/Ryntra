package com.ryntra.desktop

import com.ryntra.mobile.platform.DesktopOs
import com.sun.jna.Library
import com.sun.jna.Native

/**
 * Windows ticks its default timer every 15.6 ms. Frame pacing that waits on that timer
 * cannot keep a high refresh rate: measured here, the window ran at about 130 fps on a
 * 200 Hz display in front and exactly 64 fps behind other windows. Asking for 1 ms
 * resolution while Ryntra runs lets frames land on the display's own cadence, as games
 * and browsers do. Windows drops the request when the process exits.
 */
internal object WindowsTimerResolution {
    private interface Winmm : Library {
        fun timeBeginPeriod(milliseconds: Int): Int
    }

    fun request() {
        // Linux schedulers already wake at fine granularity; this is a Windows quirk.
        if (DesktopOs.current != DesktopOs.Windows) return
        runCatching {
            Native.load("winmm", Winmm::class.java).timeBeginPeriod(1)
        }.onFailure { System.err.println("Ryntra could not raise the timer resolution: ${it.message}") }
    }
}
