package com.ryntra.mobile.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * The Ryntra style's colours and type, taken from Apple's system palette and text styles
 * rather than invented: grouped backgrounds, label vibrancy levels, fills and separators
 * have the values UIKit gives them in each appearance, so screens built from these tokens
 * sit the way an iOS inset-grouped screen does in both light and dark mode.
 */

// systemGreen is the brand accent. In light mode Apple's own #34C759 is too pale to carry
// text on white, so the light accent is the accessible variant of the same green.
private val AccentDark = Color(0xFF30D158)
private val AccentLight = Color(0xFF248A3D)

internal fun ryntraSemanticColors(isDark: Boolean): RyntraSemanticColors = if (isDark) {
    RyntraSemanticColors(
        isPlatformNative = false,
        isDark = true,
        background = Color.Black, // systemGroupedBackground
        // A step below UIKit's #1C1C1E and #2C2C2E: on an OLED black page the stock greys
        // read as washed out, so cells and raised controls sit darker
        surface = Color(0xFF141416),
        surfaceRaised = Color(0xFF232326),
        labelPrimary = Color.White,
        labelSecondary = Color(0x99EBEBF5),
        accent = AccentDark,
        onAccent = Color.Black,
        destructive = Color(0xFFFF453A),
        chrome = Color(0xF0161618),
        chromeBorder = Color.White.copy(alpha = 0.14f),
        chromeHighlight = Color.White.copy(alpha = 0.06f),
        separator = Color(0xFF2C2C2F),
        fill = Color(0x2B767680),
        sheet = Color(0xFF161618),
        pressHighlight = Color.White.copy(alpha = 0.12f),
        positive = AccentDark,
        info = Color(0xFF0A84FF),
        warning = Color(0xFFFFD60A),
    )
} else {
    RyntraSemanticColors(
        isPlatformNative = false,
        isDark = false,
        background = Color(0xFFF2F2F7),
        surface = Color.White,
        surfaceRaised = Color(0xFFE5E5EA),
        labelPrimary = Color.Black,
        labelSecondary = Color(0x993C3C43),
        accent = AccentLight,
        onAccent = Color.White,
        destructive = Color(0xFFFF3B30),
        chrome = Color(0xF0F9F9F9),
        chromeBorder = Color.Black.copy(alpha = 0.08f),
        chromeHighlight = Color.White.copy(alpha = 0.70f),
        separator = Color(0xFFC6C6C8),
        fill = Color(0x1F767680),
        sheet = Color(0xFFF2F2F7),
        pressHighlight = Color.Black.copy(alpha = 0.08f),
        positive = AccentLight,
        info = Color(0xFF007AFF),
        warning = Color(0xFFFF9500),
    )
}

/**
 * Material's roles filled from the same palette, for the few Material components the
 * Ryntra style still hosts (text fields, sheets, menus). Nothing here should read as
 * Material: containers are Apple's grouped surfaces and the accent is the only hue.
 */
internal fun ryntraColorScheme(colors: RyntraSemanticColors): ColorScheme {
    val scheme = if (colors.isDark) darkColorScheme() else lightColorScheme()
    return scheme.copy(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.surfaceRaised,
        onPrimaryContainer = colors.accent,
        secondary = colors.labelSecondary,
        onSecondary = colors.background,
        secondaryContainer = colors.surfaceRaised,
        onSecondaryContainer = colors.labelPrimary,
        tertiary = colors.warning,
        onTertiary = Color.Black,
        tertiaryContainer = colors.surfaceRaised,
        onTertiaryContainer = colors.warning,
        background = colors.background,
        onBackground = colors.labelPrimary,
        surface = colors.surface,
        onSurface = colors.labelPrimary,
        surfaceVariant = colors.surfaceRaised,
        onSurfaceVariant = colors.labelSecondary,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = colors.background,
        surfaceContainerLow = colors.surface,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.surfaceRaised,
        surfaceContainerHighest = colors.surfaceRaised,
        inverseSurface = colors.labelPrimary,
        inverseOnSurface = colors.background,
        outline = colors.separator,
        outlineVariant = colors.separator,
        error = colors.destructive,
        onError = Color.White,
        errorContainer = colors.surfaceRaised,
        onErrorContainer = colors.destructive,
        scrim = Color.Black,
    )
}

// Apple's Dynamic Type sizes at the default "Large" setting, one Material slot each:
// headline* are the titles, titleMedium is Headline, body* are Body/Subheadline/Footnote,
// label* are Callout and the captions.
internal val RyntraTypography = Typography(
    headlineLarge = appleStyle(34, 41, FontWeight.Bold), // Large Title
    headlineMedium = appleStyle(28, 34, FontWeight.Bold), // Title 1
    headlineSmall = appleStyle(22, 28, FontWeight.Bold), // Title 2
    titleLarge = appleStyle(20, 25, FontWeight.SemiBold), // Title 3
    titleMedium = appleStyle(17, 22, FontWeight.SemiBold), // Headline
    titleSmall = appleStyle(15, 20, FontWeight.SemiBold), // Subheadline, emphasised
    bodyLarge = appleStyle(17, 22, FontWeight.Normal), // Body
    bodyMedium = appleStyle(15, 20, FontWeight.Normal), // Subheadline
    bodySmall = appleStyle(13, 18, FontWeight.Normal), // Footnote
    labelLarge = appleStyle(16, 21, FontWeight.SemiBold), // Callout, emphasised
    labelMedium = appleStyle(12, 16, FontWeight.Medium), // Caption 1
    labelSmall = appleStyle(11, 13, FontWeight.Medium), // Caption 2
)

private fun appleStyle(size: Int, lineHeight: Int, weight: FontWeight) = TextStyle(
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = 0.sp,
)
