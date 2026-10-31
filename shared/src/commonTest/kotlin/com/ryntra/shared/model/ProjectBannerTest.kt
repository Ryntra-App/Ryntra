package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProjectBannerTest {
    @Test
    fun bannerUsesFeaturedGalleryImageBeforeOrdering() {
        val project = projectWithGallery(
            GalleryImage(url = "ordered-first", ordering = 0),
            GalleryImage(url = "featured", featured = true, ordering = 5),
        )

        assertEquals("featured", project.bannerUrl)
    }

    @Test
    fun noFeaturedImageMeansNoBannerAsOnModrinth() {
        val project = projectWithGallery(
            GalleryImage(url = "second", ordering = 2),
            GalleryImage(url = "first", ordering = 1),
        )

        assertNull(project.bannerUrl)
    }

    @Test
    fun missingColourGivesModrinthsBlackGradient() {
        assertEquals(BannerGradient(0, 0), ProjectBannerStyle.gradient(null))
    }

    @Test
    fun gradientEndHalvesOklabLightness() {
        val end = ProjectBannerStyle.gradient(0xFFFFFF).end
        val channels = listOf(end shr 16 and 0xFF, end shr 8 and 0xFF, end and 0xFF)
        // White has OKLab lightness 1; half of it is sRGB grey 99.
        channels.forEach { assertEquals(99.0, it.toDouble(), absoluteTolerance = 2.0) }
    }

    private fun projectWithGallery(vararg images: GalleryImage) = Project(
        id = "project-id",
        title = "Project",
        gallery = images.toList(),
    )
}
