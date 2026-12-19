package dev.hextane.app.ui.splash

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.pageColor
import kotlinx.coroutines.delay
import kotlin.math.max

/** The Hextane mark's outline (same path as ic_hextane), in its own units, y pointing down. */
private const val MARK = "M4125 7911 c-260 -57 -430 -267 -430 -531 0 -301 201 -509 519 -539 174 -17 187 -27 317 -245 234 -392 253 -467 136 -528 -75 -40 -265 -23 -712 62 -425 81 -435 85 -536 206 -113 135 -190 178 -319 177 -308 -3 -459 -376 -241 -594 105 -105 225 -127 401 -74 146 44 152 43 515 -77 176 -59 379 -125 450 -148 232 -73 255 -105 238 -329 -6 -81 -12 -188 -12 -239 -3 -155 -38 -237 -156 -362 -60 -64 -169 -198 -258 -316 -111 -149 -135 -165 -291 -205 -300 -76 -443 -364 -314 -629 147 -302 578 -328 760 -46 56 87 70 147 72 301 1 157 13 183 128 285 265 237 398 311 583 324 109 8 453 79 545 112 386 138 645 394 780 769 73 202 134 276 306 369 272 147 495 326 730 587 138 153 165 171 313 204 181 40 285 113 349 245 182 375 -211 772 -583 590 -172 -84 -246 -215 -249 -444 -2 -162 -14 -186 -144 -296 -258 -217 -555 -370 -719 -370 -71 1 -116 14 -285 84 -123 51 -258 83 -391 95 -177 15 -273 45 -347 108 -18 15 -112 122 -209 237 -97 115 -204 242 -237 282 -80 93 -89 122 -78 238 24 267 -5 391 -126 528 -115 131 -337 205 -505 169z m1418 -1976 c281 -59 471 -350 412 -628 -89 -422 -585 -580 -898 -287 -395 369 -45 1028 486 915z"

/** The mark's contours, flipped upright, with their lengths for drawing the outline in stages. */
private class Mark {
    val path: Path = PathParser.createPathFromPathData(MARK).apply { transform(Matrix().apply { setScale(1f, -1f) }) }
    val bounds = RectF().also { path.computeBounds(it, true) }
    val contours: List<Pair<Path, Float>> = buildList {
        val pm = PathMeasure(path, false)
        do {
            val c = Path(); val len = pm.length
            pm.getSegment(0f, len, c, true)
            add(c to len)
        } while (pm.nextContour())
    }
    val total = contours.sumOf { it.second.toDouble() }.toFloat()

    /** The first [fraction] of the outline, contour after contour, as if drawn by one pen. */
    fun trimmed(fraction: Float, out: Path) {
        out.reset()
        var left = total * fraction.coerceIn(0f, 1f)
        for ((c, len) in contours) {
            if (left <= 0f) break
            val pm = PathMeasure(c, false)
            pm.getSegment(0f, minOf(left, len), out, true)
            left -= len
        }
    }
}

/**
 * Launch splash, drawn over the app on a cold start. Minimal and hand-made: the mark's outline is
 * sketched in ink (with a faint second pencil pass trailing it), the shape fills with terracotta
 * while the line turns the same color, then it all fades into the app. About 1.3 s. Skipped when
 * the system's animations are off. Classic draws it in the palette's primary color instead.
 */
@Composable
fun SplashOverlay(onDone: () -> Unit) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val sketch = Symbols.sketch
    val ink = if (sketch) c.onSurface else c.primary
    val accent = if (sketch) Color(0xFFD97757) else c.primary
    val bg = pageColor()

    val draw = remember { Animatable(0f) }
    val fill = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    val mark = remember { Mark() }
    val seg = remember { Path() }
    val seg2 = remember { Path() }
    val stroke = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    }
    val solid = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }

    LaunchedEffect(Unit) {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (scale == 0f) { onDone(); return@LaunchedEffect }
        draw.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
        fill.animateTo(1f, tween(260, easing = LinearOutSlowInEasing))
        delay(140)
        exit.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        onDone()
    }

    Canvas(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - exit.value }
            .background(bg),
    ) {
        val b = mark.bounds
        val target = 120.dp.toPx() * (1f + 0.08f * exit.value)
        val s = target / max(b.width(), b.height())
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            nc.save()
            nc.translate(size.width / 2f, size.height / 2f)
            nc.scale(s, s)
            nc.translate(-b.centerX(), -b.centerY())

            if (fill.value > 0f) {
                solid.color = accent.copy(alpha = fill.value).toArgb()
                nc.drawPath(mark.path, solid)
            }
            val width = 2.4.dp.toPx() / s
            // Faint second pass, a little behind and a hair off the line: the pencil feel.
            if (sketch && fill.value < 1f) {
                mark.trimmed(((draw.value - 0.12f) / 0.88f), seg2)
                stroke.strokeWidth = width * 0.7f
                stroke.color = ink.copy(alpha = 0.28f * (1f - fill.value)).toArgb()
                nc.save(); nc.translate(1.1f / s * 2f, 0.8f / s * 2f); nc.drawPath(seg2, stroke); nc.restore()
            }
            mark.trimmed(draw.value, seg)
            stroke.strokeWidth = width
            stroke.color = lerp(ink, accent, fill.value).toArgb()
            nc.drawPath(seg, stroke)
            nc.restore()
        }
    }
}
