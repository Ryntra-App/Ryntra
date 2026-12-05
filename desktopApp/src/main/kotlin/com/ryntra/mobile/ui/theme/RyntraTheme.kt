package com.ryntra.mobile.ui.theme

import dev.nucleusframework.darkmodedetector.isSystemInDarkMode
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.ryntra.mobile.preferences.AppearanceMode
import com.ryntra.mobile.preferences.ThemeStyle

// Windows has no Material You palette on the JVM runtime, so the platform
// style uses the same fallback scheme Android below API 31 gets.
private val PlatformDarkColors = darkColorScheme(
    primary = Color(0xFFA8DAB5),
    onPrimary = Color(0xFF0B3A22),
    primaryContainer = Color(0xFF245234),
    onPrimaryContainer = Color(0xFFC3F7CF),
    background = Color(0xFF101412),
    onBackground = Color(0xFFE0E4DF),
    surface = Color(0xFF101412),
    onSurface = Color(0xFFE0E4DF),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFC0C9C1),
)

private val PlatformLightColors = lightColorScheme(
    primary = Color(0xFF246B3C),
    onPrimary = Color(0xFFF7FFF7),
    primaryContainer = Color(0xFFA8F2B9),
    onPrimaryContainer = Color(0xFF08210F),
    background = Color(0xFFF7FBF6),
    onBackground = Color(0xFF191D1A),
    surface = Color(0xFFF7FBF6),
    onSurface = Color(0xFF191D1A),
    surfaceVariant = Color(0xFFDDE5DD),
    onSurfaceVariant = Color(0xFF414942),
)

@Immutable
data class RyntraSemanticColors(
    val isPlatformNative: Boolean,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val accent: Color,
    // Content drawn on an accent fill.
    val onAccent: Color,
    val destructive: Color,
    val chrome: Color,
    val chromeBorder: Color,
    val chromeHighlight: Color,
    val separator: Color,
    // Apple's fill: the tint a field, a switch track or a segmented control sits on.
    val fill: Color,
    // Sheets, menus and alerts.
    val sheet: Color,
    // What a pressed row or control is washed with in place of a ripple.
    val pressHighlight: Color,
    val positive: Color,
    val info: Color,
    val warning: Color,
)

@Immutable
data class RyntraMotion(
    val isReduced: Boolean,
) {
    fun duration(defaultMillis: Int): Int = if (isReduced) 0 else defaultMillis
}

private val LocalRyntraColors = staticCompositionLocalOf {
    RyntraSemanticColors(
        isPlatformNative = false,
        isDark = true,
        background = Color.Unspecified,
        surface = Color.Unspecified,
        surfaceRaised = Color.Unspecified,
        labelPrimary = Color.Unspecified,
        labelSecondary = Color.Unspecified,
        accent = Color.Unspecified,
        onAccent = Color.Unspecified,
        destructive = Color.Unspecified,
        chrome = Color.Unspecified,
        chromeBorder = Color.Unspecified,
        chromeHighlight = Color.Unspecified,
        separator = Color.Unspecified,
        fill = Color.Unspecified,
        sheet = Color.Unspecified,
        pressHighlight = Color.Unspecified,
        positive = Color.Unspecified,
        info = Color.Unspecified,
        warning = Color.Unspecified,
    )
}

private val LocalRyntraMotion = staticCompositionLocalOf { RyntraMotion(isReduced = false) }

val LocalPageGutter = compositionLocalOf { 16.dp }

object RyntraDesign {
    val colors: RyntraSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRyntraColors.current

    val motion: RyntraMotion
        @Composable
        @ReadOnlyComposable
        get() = LocalRyntraMotion.current

    val isPlatformNative: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalRyntraColors.current.isPlatformNative

    /**
     * Spec for content that moves, resizes or scales.
     *
     * The platform style takes Material's own motion tokens, so components and screens
     * share one physics. The Ryntra style uses a critically damped spring, the curve iOS
     * moves things with: it settles without the overshoot Material's expressive spring has.
     * Reduce-motion collapses either to a snap.
     */
    @Composable
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    fun <T> spatialSpec(): FiniteAnimationSpec<T> = when {
        motion.isReduced -> snap()
        isPlatformNative -> MaterialTheme.motionScheme.defaultSpatialSpec()
        else -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    }

    /** Spec for content that only changes colour or opacity. */
    @Composable
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    fun <T> effectsSpec(): FiniteAnimationSpec<T> = when {
        motion.isReduced -> snap()
        isPlatformNative -> MaterialTheme.motionScheme.defaultEffectsSpec()
        else -> tween(EFFECTS_MILLIS)
    }

    private const val EFFECTS_MILLIS = 180

    /**
     * Side margin of a scrolling page. The shell widens it on big windows so content
     * stays a readable column while the list itself, its scrollbar and the wheel still
     * span the whole page.
     */
    val pageGutter: Dp
        @Composable
        @ReadOnlyComposable
        get() = LocalPageGutter.current

    // Trailing space a scrolling screen adds under its last row. The desktop shell
    // navigates from a side pane, so neither style has a bar to clear at the bottom.
    val bottomContentPadding
        @Composable
        @ReadOnlyComposable
        get() = 32.dp

    // Space a floating button keeps from the bottom of the content area.
    val floatingActionInset
        @Composable
        @ReadOnlyComposable
        get() = 24.dp

    /**
     * One outer surface language across project, organization and summary cards.
     *
     * The platform style defers to Material's own large-shape token, so the corners
     * follow whatever the active theme defines rather than a number pinned here. The
     * Ryntra style keeps its own radius.
     */
    val contentShape: Shape
        @Composable
        @ReadOnlyComposable
        get() = if (isPlatformNative) MaterialTheme.shapes.large else RyntraContentShape

    // Apple's text styles the Ryntra components draw with directly.
    val largeTitle = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
    val headline = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)
    val subheadline = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)
    val sectionLabel = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)
    val caption = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
    val tabLabel = TextStyle(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
}

@Composable
fun RyntraMotionProvider(
    reduceMotion: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalRyntraMotion provides RyntraMotion(isReduced = reduceMotion), content = content)
}

// Corner radii follow iOS 26: inset-grouped sections and cards round off at about
// 26pt, controls inside them at 12pt.
private val RyntraContentShape = RoundedCornerShape(22.dp)

// Rows and plain clickables round their hover wash off at the same radius as list rows.
private val DesktopIndicationRadius = 12.dp

private val RyntraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
fun RyntraTheme(
    themeStyle: ThemeStyle = ThemeStyle.Platform,
    appearanceMode: AppearanceMode = AppearanceMode.System,
    content: @Composable () -> Unit,
) {
    val isPlatformNative = themeStyle == ThemeStyle.Platform
    // Both styles follow the appearance setting.
    val isDark = when (appearanceMode) {
        // Nucleus's detector follows the OS live: the Windows setting, and on Linux the
        // XDG settings portal GNOME and KDE publish dark mode through. Compose's own
        // isSystemInDarkTheme() does not read the portal, so Linux always came up light.
        AppearanceMode.System -> isSystemInDarkMode()
        AppearanceMode.Light -> false
        AppearanceMode.Dark -> true
    }
    val ryntraColors = ryntraSemanticColors(isDark)
    val colorScheme = when {
        isDark -> PlatformDarkColors
        else -> PlatformLightColors
    }
    val semanticColors = if (isPlatformNative) {
        RyntraSemanticColors(
            isPlatformNative = true,
            isDark = isDark,
            background = colorScheme.background,
            surface = colorScheme.surfaceContainerLow,
            surfaceRaised = colorScheme.surfaceContainerHigh,
            labelPrimary = colorScheme.onBackground,
            labelSecondary = colorScheme.onSurfaceVariant,
            accent = colorScheme.primary,
            onAccent = colorScheme.onPrimary,
            destructive = colorScheme.error,
            chrome = colorScheme.surfaceContainer,
            chromeBorder = colorScheme.outlineVariant,
            chromeHighlight = colorScheme.surfaceTint.copy(alpha = 0.08f),
            separator = colorScheme.outlineVariant,
            fill = colorScheme.surfaceContainerHighest,
            sheet = colorScheme.surfaceContainerLow,
            pressHighlight = colorScheme.onSurface.copy(alpha = 0.10f),
            positive = colorScheme.primary,
            info = colorScheme.secondary,
            warning = colorScheme.tertiary,
        )
    } else {
        ryntraColors
    }

    CompositionLocalProvider(LocalRyntraColors provides semanticColors) {
        if (isPlatformNative) {
            // Expressive owns the shape, typography and motion tokens here on purpose:
            // the platform style is meant to be current Material 3, not a re-skin of it.
            // Components pick up spring motion from the scheme without any call site
            // asking for it.
            MaterialExpressiveTheme(
                colorScheme = colorScheme,
                motionScheme = MotionScheme.expressive(),
            ) {
                CompositionLocalProvider(
                    LocalIndication provides DesktopStateIndication(
                        hover = colorScheme.onSurface.copy(alpha = 0.06f),
                        press = colorScheme.onSurface.copy(alpha = 0.10f),
                        cornerRadius = DesktopIndicationRadius,
                    ),
                    content = content,
                )
            }
        } else {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = RyntraTypography,
                shapes = RyntraShapes,
            ) {
                // No ripples anywhere in this style, Material's own components included:
                // the ripple is switched off and presses use the highlight instead.
                CompositionLocalProvider(
                    LocalContentColor provides semanticColors.labelPrimary,
                    LocalRippleConfiguration provides null,
                    LocalIndication provides DesktopStateIndication(
                        hover = semanticColors.pressHighlight.copy(alpha = semanticColors.pressHighlight.alpha * 0.55f),
                        press = semanticColors.pressHighlight,
                        cornerRadius = DesktopIndicationRadius,
                    ),
                ) {
                    content()
                }
            }
        }
    }
}
