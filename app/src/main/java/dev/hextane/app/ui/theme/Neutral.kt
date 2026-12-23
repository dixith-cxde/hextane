package dev.hextane.app.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import dev.hextane.app.R

/*
 * The default look: quiet neutral greys with no hue in them, one clear blue accent, green for
 * "good" (tertiary). Pages are near-black / soft grey; grouped rows sit on their own card color
 * (white in light mode, one step up in dark mode). Components are stock Material 3 Expressive.
 */

/** Hand-tuned neutral scheme. [base] supplies the roles not listed (fixed colors). */
fun neutralScheme(dark: Boolean, base: ColorScheme): ColorScheme = if (!dark) base.copy(
    primary = Color(0xFF1F6FEB), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E5FD), onPrimaryContainer = Color(0xFF0B3A86),
    inversePrimary = Color(0xFF9CC0FF),
    secondary = Color(0xFF5C5F68), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E4EA), onSecondaryContainer = Color(0xFF1F2228),
    tertiary = Color(0xFF128A52), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD2F3E1), onTertiaryContainer = Color(0xFF04391F),
    error = Color(0xFFC62828), onError = Color.White,
    errorContainer = Color(0xFFFDE3E1), onErrorContainer = Color(0xFF7A1410),
    background = Color(0xFFF4F4F6), onBackground = Color(0xFF18181B),
    surface = Color(0xFFF4F4F6), onSurface = Color(0xFF18181B),
    surfaceVariant = Color(0xFFE2E2E6), onSurfaceVariant = Color(0xFF62626A),
    surfaceTint = Color(0xFF1F6FEB),
    inverseSurface = Color(0xFF2A2A2D), inverseOnSurface = Color(0xFFF2F2F4),
    outline = Color(0xFF8E8E96), outlineVariant = Color(0xFFD6D6DC),
    surfaceBright = Color.White, surfaceDim = Color(0xFFDCDCE0),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEEEEF1),
    surfaceContainer = Color(0xFFE9E9EC), surfaceContainerHigh = Color(0xFFE3E3E7),
    surfaceContainerHighest = Color(0xFFDCDCE1),
) else base.copy(
    primary = Color(0xFF4A86F0), onPrimary = Color.White,
    primaryContainer = Color(0xFF1B2F55), onPrimaryContainer = Color(0xFFD8E4FF),
    inversePrimary = Color(0xFF1A5FD0),
    secondary = Color(0xFFB4B8C2), onSecondary = Color(0xFF1E2026),
    secondaryContainer = Color(0xFF2C2F36), onSecondaryContainer = Color(0xFFE2E4EA),
    tertiary = Color(0xFF3DD68C), onTertiary = Color(0xFF00391E),
    tertiaryContainer = Color(0xFF133A28), onTertiaryContainer = Color(0xFFB6F2D2),
    error = Color(0xFFFF8A80), onError = Color(0xFF4A0905),
    errorContainer = Color(0xFF3A1A19), onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111113), onBackground = Color(0xFFECECEE),
    surface = Color(0xFF111113), onSurface = Color(0xFFECECEE),
    surfaceVariant = Color(0xFF2C2C30), onSurfaceVariant = Color(0xFFA1A1A8),
    surfaceTint = Color(0xFF4A86F0),
    inverseSurface = Color(0xFFECECEE), inverseOnSurface = Color(0xFF2A2A2D),
    outline = Color(0xFF6E6E75), outlineVariant = Color(0xFF2E2E33),
    surfaceBright = Color(0xFF37373B), surfaceDim = Color(0xFF111113),
    surfaceContainerLowest = Color(0xFF0B0B0D), surfaceContainerLow = Color(0xFF18181B),
    surfaceContainer = Color(0xFF1C1C1F), surfaceContainerHigh = Color(0xFF222225),
    surfaceContainerHighest = Color(0xFF2B2B2F),
)

/**
 * Color of grouped rows and cards: white on the grey page in light mode, one step up from the
 * page in dark mode (so groups read as soft cards in both).
 */
@Composable
fun cardColor(): Color {
    val c = MaterialTheme.colorScheme
    return if (c.surface.luminance() > 0.5f) c.surfaceContainerLowest else c.surfaceContainerHigh
}

/** A variable font as a family, one entry per weight the type scale uses. */
@OptIn(ExperimentalTextApi::class)
private fun variableFamily(@FontRes res: Int): FontFamily = FontFamily(
    listOf(300, 400, 500, 600, 700, 800).map { w ->
        Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private val InterFamily by lazy { variableFamily(R.font.inter) }

/**
 * The Material 3 type scale (regular and emphasized) in Inter, bundled. Large sizes are tracked
 * in a little, as clean grotesk UIs do; emphasized styles stay one step heavier.
 */
fun appTypography(): Typography {
    val t = Typography()
    fun TextStyle.f(track: Double = 0.0) = copy(fontFamily = InterFamily, letterSpacing = if (track != 0.0) track.em else letterSpacing)
    return Typography(
        displayLarge = t.displayLarge.f(-0.02), displayMedium = t.displayMedium.f(-0.02), displaySmall = t.displaySmall.f(-0.02),
        headlineLarge = t.headlineLarge.f(-0.015), headlineMedium = t.headlineMedium.f(-0.015), headlineSmall = t.headlineSmall.f(-0.01),
        titleLarge = t.titleLarge.f(-0.01), titleMedium = t.titleMedium.f(-0.005), titleSmall = t.titleSmall.f(),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(),
        labelLarge = t.labelLarge.f(), labelMedium = t.labelMedium.f(), labelSmall = t.labelSmall.f(),
        displayLargeEmphasized = t.displayLargeEmphasized.f(-0.02), displayMediumEmphasized = t.displayMediumEmphasized.f(-0.02),
        displaySmallEmphasized = t.displaySmallEmphasized.f(-0.02), headlineLargeEmphasized = t.headlineLargeEmphasized.f(-0.015),
        headlineMediumEmphasized = t.headlineMediumEmphasized.f(-0.015), headlineSmallEmphasized = t.headlineSmallEmphasized.f(-0.01),
        titleLargeEmphasized = t.titleLargeEmphasized.f(-0.01), titleMediumEmphasized = t.titleMediumEmphasized.f(-0.005),
        titleSmallEmphasized = t.titleSmallEmphasized.f(), bodyLargeEmphasized = t.bodyLargeEmphasized.f(),
        bodyMediumEmphasized = t.bodyMediumEmphasized.f(), bodySmallEmphasized = t.bodySmallEmphasized.f(),
        labelLargeEmphasized = t.labelLargeEmphasized.f(), labelMediumEmphasized = t.labelMediumEmphasized.f(),
        labelSmallEmphasized = t.labelSmallEmphasized.f(),
    )
}
