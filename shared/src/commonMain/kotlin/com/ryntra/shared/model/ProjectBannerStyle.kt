package com.ryntra.shared.model

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Two packed `0xRRGGBB` colours, top-left to bottom-right. */
data class BannerGradient(
    val start: Int,
    val end: Int,
)

/**
 * How modrinth.com fills a project card's 2:1 banner when the project has no featured
 * gallery image (`ProjectCard.vue`): a gradient built from the project colour in OKLCH,
 * with Modrinth's landing artwork laid over it at 70% opacity and 200% scale.
 */
object ProjectBannerStyle {
    const val ASPECT_RATIO = 2f
    const val PLACEHOLDER_URL = "https://cdn.modrinth.com/landing-new/landing.webp"
    const val PLACEHOLDER_ALPHA = 0.7f
    const val PLACEHOLDER_SCALE = 2f

    /** `.bg-project-gradient`: start at 80% lightness and chroma with hue +15, end at 50%/90%. */
    fun gradient(color: Int?): BannerGradient {
        val base = color ?: 0x000000
        return BannerGradient(
            start = adjust(base, lightness = 0.8, chroma = 0.8, hueShift = 15.0),
            end = adjust(base, lightness = 0.5, chroma = 0.9, hueShift = 0.0),
        )
    }

    /**
     * A light tint of the project colour that reads on its own dark gradient, for accents
     * drawn over the banner. Modrinth's brand green stands in when the project has no colour.
     */
    fun accent(color: Int?): Int {
        val (l, a, b) = toOklab(color ?: MODRINTH_GREEN)
        val c = sqrt(a * a + b * b)
        val h = atan2(b, a)
        val chroma = c.coerceIn(0.06, 0.16)
        return fromOklab(l.coerceAtLeast(0.82), chroma * cos(h), chroma * sin(h))
    }

    private const val MODRINTH_GREEN = 0x1BD96A

    private fun adjust(rgb: Int, lightness: Double, chroma: Double, hueShift: Double): Int {
        val (l, a, b) = toOklab(rgb)
        val c = sqrt(a * a + b * b) * chroma
        val h = atan2(b, a) + hueShift * PI / 180
        return fromOklab(l * lightness, c * cos(h), c * sin(h))
    }

    private fun toOklab(rgb: Int): Triple<Double, Double, Double> {
        val r = linear((rgb shr 16) and 0xFF)
        val g = linear((rgb shr 8) and 0xFF)
        val bl = linear(rgb and 0xFF)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * bl)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * bl)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * bl)
        return Triple(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
        )
    }

    private fun fromOklab(l: Double, a: Double, b: Double): Int {
        val lp = (l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val mp = (l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val sp = (l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        val r = encode(4.0767416621 * lp - 3.3077115913 * mp + 0.2309699292 * sp)
        val g = encode(-1.2684380046 * lp + 2.6097574011 * mp - 0.3413193965 * sp)
        val bl = encode(-0.0041960863 * lp - 0.7034186147 * mp + 1.7076147010 * sp)
        return (r shl 16) or (g shl 8) or bl
    }

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun encode(linear: Double): Int {
        val clamped = linear.coerceIn(0.0, 1.0)
        val c = if (clamped <= 0.0031308) clamped * 12.92 else 1.055 * clamped.pow(1 / 2.4) - 0.055
        return (c * 255).roundToInt().coerceIn(0, 255)
    }
}
