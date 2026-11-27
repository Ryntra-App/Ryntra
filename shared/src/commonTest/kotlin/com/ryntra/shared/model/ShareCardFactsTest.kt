package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShareCardFactsTest {
    @Test
    fun spanSortsReleasesByNumberNotText() {
        assertEquals("1.20.1–1.21.10", ShareCardFacts.gameVersionSpan(listOf("1.21.10", "1.20.1", "1.21.4", "24w14a")))
    }

    @Test
    fun spanFallsBackToTheFirstLabelWithoutReleases() {
        assertEquals("24w14a", ShareCardFacts.gameVersionSpan(listOf("24w14a")))
        assertNull(ShareCardFacts.gameVersionSpan(emptyList()))
        assertEquals("1.21", ShareCardFacts.gameVersionSpan(listOf("1.21")))
    }

    @Test
    fun accentStaysLightOnADarkProject() {
        val accent = ProjectBannerStyle.accent(0x101010)
        val green = accent shr 8 and 0xFF
        assertTrue(green > 180, "accent channel was $green")
    }
}
