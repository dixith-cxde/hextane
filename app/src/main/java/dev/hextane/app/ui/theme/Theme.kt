@file:SuppressLint("RestrictedApi")

package dev.hextane.app.ui.theme

import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.google.android.material.color.utilities.DynamicColor
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeExpressive
import com.google.android.material.color.utilities.SchemeFidelity
import com.google.android.material.color.utilities.SchemeTonalSpot
import com.google.android.material.color.utilities.SchemeVibrant
import com.google.android.material.color.utilities.TonalPalette
import dev.hextane.app.data.AppSettings
import dev.hextane.app.data.Palette
import dev.hextane.app.data.PaletteStyle
import dev.hextane.app.data.ThemeMode

/**
 * A complete Material scheme from a seed color, built with Material's own color utilities
 * (the same math Android uses for wallpaper colors), so every role is defined.
 *
 * Every accent (primary, secondary, tertiary and their containers, so icons, shapes, tags and
 * letter icons too) stays on the palette's own hue. Material's Vibrant and Expressive variants
 * rotate secondary/tertiary to other hues (Indigo + Expressive came out green and purple);
 * here the style only changes how colorful the accents are. Backgrounds and surfaces still come
 * from the style's own neutral palettes, unchanged.
 */
fun seedScheme(seed: Int, dark: Boolean, style: PaletteStyle): ColorScheme {
    val hct = Hct.fromInt(seed)
    val base: DynamicScheme = when (style) {
        PaletteStyle.Tonal -> SchemeTonalSpot(hct, dark, 0.0)
        PaletteStyle.Vibrant -> SchemeVibrant(hct, dark, 0.0)
        PaletteStyle.Expressive -> SchemeExpressive(hct, dark, 0.0)
        PaletteStyle.Fidelity -> SchemeFidelity(hct, dark, 0.0)
    }
    // Chroma (colorfulness) of primary / secondary / tertiary for each style, all at the seed's hue.
    val (pc, sc, tc) = when (style) {
        PaletteStyle.Tonal -> Triple(40.0, 18.0, 28.0)
        PaletteStyle.Vibrant -> Triple(maxOf(hct.chroma, 72.0), 30.0, 48.0)
        PaletteStyle.Expressive -> Triple(56.0, 26.0, 40.0)
        PaletteStyle.Fidelity -> Triple(hct.chroma, maxOf(hct.chroma - 32.0, hct.chroma * 0.5), hct.chroma * 0.75)
    }
    val hue = hct.hue
    val s = DynamicScheme(
        hct, base.variant, dark, 0.0,
        TonalPalette.fromHueAndChroma(hue, pc),
        TonalPalette.fromHueAndChroma(hue, sc),
        TonalPalette.fromHueAndChroma(hue, tc),
        base.neutralPalette,
        base.neutralVariantPalette,
    )
    val m = MaterialDynamicColors()
    fun c(d: DynamicColor) = Color(d.getArgb(s))
    return darkColorScheme().copy(
        primary = c(m.primary()), onPrimary = c(m.onPrimary()),
        primaryContainer = c(m.primaryContainer()), onPrimaryContainer = c(m.onPrimaryContainer()),
        inversePrimary = c(m.inversePrimary()),
        secondary = c(m.secondary()), onSecondary = c(m.onSecondary()),
        secondaryContainer = c(m.secondaryContainer()), onSecondaryContainer = c(m.onSecondaryContainer()),
        tertiary = c(m.tertiary()), onTertiary = c(m.onTertiary()),
        tertiaryContainer = c(m.tertiaryContainer()), onTertiaryContainer = c(m.onTertiaryContainer()),
        error = c(m.error()), onError = c(m.onError()),
        errorContainer = c(m.errorContainer()), onErrorContainer = c(m.onErrorContainer()),
        background = c(m.background()), onBackground = c(m.onBackground()),
        surface = c(m.surface()), onSurface = c(m.onSurface()),
        surfaceVariant = c(m.surfaceVariant()), onSurfaceVariant = c(m.onSurfaceVariant()),
        surfaceTint = c(m.surfaceTint()),
        inverseSurface = c(m.inverseSurface()), inverseOnSurface = c(m.inverseOnSurface()),
        outline = c(m.outline()), outlineVariant = c(m.outlineVariant()),
        scrim = Color.Black,
        surfaceBright = c(m.surfaceBright()), surfaceDim = c(m.surfaceDim()),
        surfaceContainerLowest = c(m.surfaceContainerLowest()), surfaceContainerLow = c(m.surfaceContainerLow()),
        surfaceContainer = c(m.surfaceContainer()), surfaceContainerHigh = c(m.surfaceContainerHigh()),
        surfaceContainerHighest = c(m.surfaceContainerHighest()),
        primaryFixed = c(m.primaryFixed()), primaryFixedDim = c(m.primaryFixedDim()),
        onPrimaryFixed = c(m.onPrimaryFixed()), onPrimaryFixedVariant = c(m.onPrimaryFixedVariant()),
        secondaryFixed = c(m.secondaryFixed()), secondaryFixedDim = c(m.secondaryFixedDim()),
        onSecondaryFixed = c(m.onSecondaryFixed()), onSecondaryFixedVariant = c(m.onSecondaryFixedVariant()),
        tertiaryFixed = c(m.tertiaryFixed()), tertiaryFixedDim = c(m.tertiaryFixedDim()),
        onTertiaryFixed = c(m.onTertiaryFixed()), onTertiaryFixedVariant = c(m.onTertiaryFixedVariant()),
    )
}

/** Paper is hand-tuned; every other palette comes from its seed. */
fun schemeFor(palette: Palette, dark: Boolean, style: PaletteStyle): ColorScheme {
    val seeded = seedScheme(palette.seed, dark, style)
    return if (palette == Palette.Paper) paperScheme(dark, seeded) else seeded
}

/** Pure black for OLED screens: the page goes black, containers stay a step above it. */
private fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = Color.Black, surface = Color.Black, surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = surfaceContainerLowest,
    surfaceContainer = surfaceContainerLow,
    surfaceContainerHigh = surfaceContainer,
    surfaceContainerHighest = surfaceContainerHigh,
)

@Composable
fun isDark(settings: AppSettings): Boolean = when (settings.theme) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

@Composable
fun HextaneTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = isDark(settings)
    val context = LocalContext.current
    val dynamic = settings.dynamicColor && Build.VERSION.SDK_INT >= 31
    val base = remember(dark, dynamic, settings.palette, settings.style) {
        if (dynamic) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            schemeFor(settings.palette, dark, settings.style)
        }
    }
    val scheme = if (dark && settings.pureBlack) base.pureBlack() else base
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        typography = remember(settings.look) { lookTypography(settings.look) },
        content = content,
    )
}

/** For the palette picker: a palette's three accents, without building the whole theme. */
fun paletteSwatch(palette: Palette, dark: Boolean, style: PaletteStyle): Triple<Color, Color, Color> {
    val s = schemeFor(palette, dark, style)
    return Triple(s.primary, s.secondaryContainer, s.tertiary)
}
