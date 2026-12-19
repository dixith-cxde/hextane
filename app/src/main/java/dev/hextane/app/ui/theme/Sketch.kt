package dev.hextane.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.annotation.FontRes
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.hextane.app.R
import dev.hextane.app.data.Look
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Pieces of the Sketch look. Components stay clean Material 3 Expressive in both looks; Sketch
 * only changes colors (Paper), the font, icons and the illustrations (empty states, onboarding):
 *  - paperScheme: warm ivory / warm charcoal surfaces, one terracotta accent, sage as tertiary.
 *  - lookTypography: the type scale in Inter (Sketch) or Rubik (Classic).
 *  - SketchShape: a rounded rectangle whose edges wobble a little, like a pen line. Stable for a
 *    given seed, so it never jitters between frames.
 *  - Modifier.sketchBorder: two slightly offset ink strokes along a SketchShape.
 */

private val InkLight = Color(0xFF1F1E1D)
private val InkDark = Color(0xFFECE7DD)

/** Hand-tuned warm scheme. [base] supplies the roles not listed (fixed colors). */
fun paperScheme(dark: Boolean, base: ColorScheme): ColorScheme = if (!dark) base.copy(
    primary = Color(0xFFC15F3C), onPrimary = Color.White,
    primaryContainer = Color(0xFFF4D9CC), onPrimaryContainer = Color(0xFF5A2412),
    inversePrimary = Color(0xFFF0A487),
    secondary = Color(0xFF6B655B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAD8C3), onSecondaryContainer = Color(0xFF3A2C20),
    tertiary = Color(0xFF55776A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE6DF), onTertiaryContainer = Color(0xFF1D2F28),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF6E2DA), onErrorContainer = Color(0xFF7A1F16),
    background = Color(0xFFF5F1E8), onBackground = InkLight,
    surface = Color(0xFFF5F1E8), onSurface = InkLight,
    surfaceVariant = Color(0xFFE6DFD1), onSurfaceVariant = Color(0xFF5E5A52),
    surfaceTint = Color(0xFFC15F3C),
    inverseSurface = Color(0xFF2B2A27), inverseOnSurface = Color(0xFFF5F1E8),
    outline = Color(0xFF8A847A), outlineVariant = Color(0xFFD3CBBC),
    surfaceBright = Color(0xFFFBF9F4), surfaceDim = Color(0xFFE2DBCD),
    surfaceContainerLowest = Color(0xFFFBF9F4), surfaceContainerLow = Color(0xFFF0EBE0),
    surfaceContainer = Color(0xFFEBE5D8), surfaceContainerHigh = Color(0xFFE6E0D2),
    surfaceContainerHighest = Color(0xFFDFD8C8),
) else base.copy(
    primary = Color(0xFFE08A6A), onPrimary = Color(0xFF3D1407),
    primaryContainer = Color(0xFF5C2A18), onPrimaryContainer = Color(0xFFFFDBCD),
    inversePrimary = Color(0xFFC15F3C),
    secondary = Color(0xFFC9C1B3), onSecondary = Color(0xFF2B2A27),
    secondaryContainer = Color(0xFF473D33), onSecondaryContainer = Color(0xFFF1E2D0),
    tertiary = Color(0xFFA6C4B7), onTertiary = Color(0xFF15241E),
    tertiaryContainer = Color(0xFF2E4038), onTertiaryContainer = Color(0xFFC9E3D8),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410),
    errorContainer = Color(0xFF3B2420), onErrorContainer = Color(0xFFF2B8B5),
    background = Color(0xFF1F1E1C), onBackground = InkDark,
    surface = Color(0xFF1F1E1C), onSurface = InkDark,
    surfaceVariant = Color(0xFF3A3732), onSurfaceVariant = Color(0xFFB5AEA2),
    surfaceTint = Color(0xFFE08A6A),
    inverseSurface = InkDark, inverseOnSurface = Color(0xFF2B2A27),
    outline = Color(0xFF8F887C), outlineVariant = Color(0xFF47443E),
    surfaceBright = Color(0xFF3A3834), surfaceDim = Color(0xFF1A1917),
    surfaceContainerLowest = Color(0xFF171614), surfaceContainerLow = Color(0xFF242320),
    surfaceContainer = Color(0xFF292825), surfaceContainerHigh = Color(0xFF302E2B),
    surfaceContainerHighest = Color(0xFF393733),
)

/** A variable font as a family, one entry per weight the type scale uses. */
@OptIn(ExperimentalTextApi::class)
private fun variableFamily(@FontRes res: Int): FontFamily = FontFamily(
    listOf(300, 400, 500, 600, 700, 800).map { w ->
        Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private val InterFamily by lazy { variableFamily(R.font.inter) }
private val RubikFamily by lazy { variableFamily(R.font.rubik) }

/**
 * The Material 3 type scale (regular and emphasized) set in one Google Font: Inter for the
 * Sketch look (quiet, neutral, lets the drawings carry the character), Rubik for Classic
 * (slightly rounded, matches the expressive shapes). Bundled, so no download at runtime.
 */
fun lookTypography(look: Look): Typography {
    val f = if (look == Look.Sketch) InterFamily else RubikFamily
    val t = Typography()
    fun TextStyle.f() = copy(fontFamily = f)
    return Typography(
        displayLarge = t.displayLarge.f(), displayMedium = t.displayMedium.f(), displaySmall = t.displaySmall.f(),
        headlineLarge = t.headlineLarge.f(), headlineMedium = t.headlineMedium.f(), headlineSmall = t.headlineSmall.f(),
        titleLarge = t.titleLarge.f(), titleMedium = t.titleMedium.f(), titleSmall = t.titleSmall.f(),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(),
        labelLarge = t.labelLarge.f(), labelMedium = t.labelMedium.f(), labelSmall = t.labelSmall.f(),
        displayLargeEmphasized = t.displayLargeEmphasized.f(), displayMediumEmphasized = t.displayMediumEmphasized.f(),
        displaySmallEmphasized = t.displaySmallEmphasized.f(), headlineLargeEmphasized = t.headlineLargeEmphasized.f(),
        headlineMediumEmphasized = t.headlineMediumEmphasized.f(), headlineSmallEmphasized = t.headlineSmallEmphasized.f(),
        titleLargeEmphasized = t.titleLargeEmphasized.f(), titleMediumEmphasized = t.titleMediumEmphasized.f(),
        titleSmallEmphasized = t.titleSmallEmphasized.f(), bodyLargeEmphasized = t.bodyLargeEmphasized.f(),
        bodyMediumEmphasized = t.bodyMediumEmphasized.f(), bodySmallEmphasized = t.bodySmallEmphasized.f(),
        labelLargeEmphasized = t.labelLargeEmphasized.f(), labelMediumEmphasized = t.labelMediumEmphasized.f(),
        labelSmallEmphasized = t.labelSmallEmphasized.f(),
    )
}

/** Smooth, repeatable noise in [-1, 1] for a position along the outline. */
private fun wobble(t: Float, seed: Int): Float {
    val s = seed * 0.6180339f
    return (0.55f * sin(t * 2.1f + s * 7f) + 0.30f * sin(t * 4.7f + s * 13f) + 0.15f * sin(t * 9.3f + s * 3f))
}

/**
 * A rounded rectangle drawn by hand: the outline is sampled every few dp and nudged in and out
 * by up to [wobble], then smoothed. [radius] is clamped to half the short side, so a large radius
 * gives a hand-drawn pill or circle. Same [seed], same line.
 */
@Immutable
class SketchShape(
    val radius: Dp = 16.dp,
    val wobble: Dp = 1.2.dp,
    val seed: Int = 1,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(sketchPath(size, with(density) { radius.toPx() }, with(density) { wobble.toPx() }, with(density) { 6.dp.toPx() }, seed))

    override fun equals(other: Any?) = other is SketchShape && other.radius == radius && other.wobble == wobble && other.seed == seed
    override fun hashCode() = (radius.hashCode() * 31 + wobble.hashCode()) * 31 + seed
}

/** The wobbly outline as a path, inset by [inset] so a stroke stays inside the bounds. */
fun sketchPath(size: Size, radiusPx: Float, wobblePx: Float, stepPx: Float, seed: Int, inset: Float = 0f): Path {
    val w = size.width - inset * 2
    val h = size.height - inset * 2
    val path = Path()
    if (w <= 0f || h <= 0f) return path
    val r = min(radiusPx, min(w, h) / 2f)
    val amp = min(wobblePx, min(w, h) / 12f)
    // Walk the rounded rect: four straight edges and four quarter arcs, collecting points.
    val pts = ArrayList<Offset>(128)
    fun line(x0: Float, y0: Float, x1: Float, y1: Float) {
        val len = kotlin.math.hypot(x1 - x0, y1 - y0)
        val n = max(1, (len / stepPx).toInt())
        for (i in 0 until n) { val f = i / n.toFloat(); pts += Offset(x0 + (x1 - x0) * f, y0 + (y1 - y0) * f) }
    }
    fun arc(cx: Float, cy: Float, from: Double) {
        val n = max(2, (r * PI / 2 / stepPx).toInt())
        for (i in 0 until n) { val a = from + (PI / 2) * i / n; pts += Offset(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat()) }
    }
    val l = inset; val t = inset; val rr = inset + w; val b = inset + h
    line(l + r, t, rr - r, t); arc(rr - r, t + r, -PI / 2)
    line(rr, t + r, rr, b - r); arc(rr - r, b - r, 0.0)
    line(rr - r, b, l + r, b); arc(l + r, b - r, PI / 2)
    line(l, b - r, l, t + r); arc(l + r, t + r, PI)
    // Push each point along the direction from the center, by a smooth noise amount.
    val cx = inset + w / 2; val cy = inset + h / 2
    val total = pts.size.toFloat()
    val moved = pts.mapIndexed { i, p ->
        val dx = p.x - cx; val dy = p.y - cy
        val d = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
        val k = wobble(i / total * 6.2831855f * 3f, seed) * amp
        Offset(p.x + dx / d * k, p.y + dy / d * k)
    }
    // Smooth with quadratic curves through midpoints.
    val first = (moved.last() + moved.first()) / 2f
    path.moveTo(first.x, first.y)
    for (i in moved.indices) {
        val p = moved[i]; val next = moved[(i + 1) % moved.size]
        val mid = (p + next) / 2f
        path.quadraticTo(p.x, p.y, mid.x, mid.y)
    }
    path.close()
    return path
}

/**
 * Two pen strokes along a wobbly outline: a firm one in [color] and a fainter one shifted a
 * hair off it, the way a sketch gets traced twice. Draws over the content's background, not
 * the content's children, so put it before `.background` or after `.clip` as needed.
 */
fun Modifier.sketchBorder(
    color: Color,
    radius: Dp = 16.dp,
    width: Dp = 1.3.dp,
    wobble: Dp = 1.2.dp,
    seed: Int = 1,
    doubleLine: Boolean = true,
): Modifier = drawWithCache {
    val stroke = width.toPx()
    val step = 6.dp.toPx()
    val main = sketchPath(size, radius.toPx(), wobble.toPx(), step, seed, inset = stroke)
    val ghost = if (doubleLine) sketchPath(size, radius.toPx(), wobble.toPx(), step, seed + 17, inset = stroke) else null
    val dx = 0.9.dp.toPx(); val dy = 0.6.dp.toPx()
    onDrawWithContent {
        drawContent()
        if (ghost != null) translate(dx, dy) {
            drawPath(ghost, color.copy(alpha = color.alpha * 0.38f), style = Stroke(stroke * 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        drawPath(main, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Default ink for outlines: the text color, softened a little so outlines don't shout. */
@Composable
fun inkColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)

/** Seed from any key (an app id, a position), so each card's line differs but stays stable. */
fun sketchSeed(key: Any?): Int = (key?.hashCode() ?: 0) and 0x7fff
