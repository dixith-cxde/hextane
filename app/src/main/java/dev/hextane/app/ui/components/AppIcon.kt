package dev.hextane.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hextane.app.data.IconRepo
import dev.hextane.app.data.TrackedApp
import dev.hextane.app.hextane
import dev.hextane.app.ui.theme.SketchShape
import kotlin.math.absoluteValue

/** Varied, friendly shapes for letter icons (never a plain circle). */
private val letterShapes = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Clover8Leaf, MaterialShapes.Sunny,
    MaterialShapes.Cookie6Sided, MaterialShapes.Gem, MaterialShapes.Clover4Leaf,
    MaterialShapes.Pentagon, MaterialShapes.Cookie12Sided, MaterialShapes.Flower,
    MaterialShapes.SoftBurst, MaterialShapes.Cookie7Sided, MaterialShapes.Arch,
)

/**
 * An app's real icon when there is one (installed app, the repo's icon, or the icon read from
 * a downloaded APK). Otherwise its first letter on a vivid accent, in a shape picked from its id.
 * When [pressed] (the row it sits in is held down) it springs in a little on the expressive
 * motion scheme.
 */
@Composable
fun AppIcon(app: TrackedApp, installed: Boolean, modifier: Modifier = Modifier, size: Dp = 48.dp, pressed: Boolean = false) {
    val context = LocalContext.current
    val version by IconRepo.version.collectAsStateWithLifecycle()
    val icon by produceState<ImageBitmap?>(null, app.id, app.packageName, installed, version) {
        value = IconRepo.load(context, app, installed)
    }
    // Not loaded yet and never looked for: ask the source once.
    LaunchedEffect(app.id) {
        if (IconRepo.load(context, app, installed) == null) {
            IconRepo.fetchRemote(context, app)
        }
    }
    val scale by animateFloatAsState(
        if (pressed) 0.88f else 1f,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "appIconPress",
    )
    Crossfade(icon, modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }, label = "appIcon") { bmp ->
        if (bmp != null) {
            Image(
                bmp, contentDescription = null,
                // Installed icons come already masked by the launcher shape; repo icons get a soft squircle.
                modifier = Modifier.size(size).then(if (installed) Modifier else Modifier.clip(RoundedCornerShape(size * 0.3f))),
            )
        } else {
            LetterIcon(app.id, app.name, size = size)
        }
    }
}

/** Letter on a vivid accent in an expressive shape, stable per [id]. */
@Composable
fun LetterIcon(id: String, name: String, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val seed = id.hashCode().absoluteValue
    val sketch = Symbols.sketch
    // Sketch look: a hand-drawn rounded square, like the other drawn icons; Classic: an expressive shape.
    val shape = if (sketch) remember(seed, size) { SketchShape(radius = size * 0.32f, wobble = 1.4.dp, seed = seed and 0x7fff) }
        else letterShapes[seed % letterShapes.size].toShape()
    val c = MaterialTheme.colorScheme
    // Strong accent roles rather than pale containers, so the icons read as colorful. Sketch keeps
    // to the warm paper set (terracotta, sage, clay, sand), no greys.
    val pairs: List<Pair<Color, Color>> = if (sketch) listOf(
        c.primary to c.onPrimary,
        c.tertiary to c.onTertiary,
        c.primaryContainer to c.onPrimaryContainer,
        c.tertiaryContainer to c.onTertiaryContainer,
        c.secondaryContainer to c.onSecondaryContainer,
    ) else listOf(
        c.primary to c.onPrimary,
        c.tertiary to c.onTertiary,
        c.primaryFixedDim to c.onPrimaryFixed,
        c.tertiaryFixed to c.onTertiaryFixed,
        c.secondary to c.onSecondary,
        c.tertiaryContainer to c.onTertiaryContainer,
        c.primaryContainer to c.onPrimaryContainer,
    )
    val (container, content) = pairs[(seed / letterShapes.size) % pairs.size]
    Box(
        modifier = modifier.size(size).clip(shape).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().take(1).uppercase().ifBlank { "?" },
            style = MaterialTheme.typography.titleLargeEmphasized.copy(fontSize = (size.value * 0.42f).sp),
            color = content,
        )
    }
}

/** Icon for a search result or a repo not yet tracked. */
@Composable
fun RepoIcon(id: String, name: String, modifier: Modifier = Modifier, size: Dp = 48.dp) =
    LetterIcon(id, name, modifier, size)

/** Convenience: the app's icon with its installed state taken from the store. */
@Composable
fun TrackedAppIcon(app: TrackedApp, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val installed by LocalContext.current.hextane.store.installed.collectAsStateWithLifecycle()
    AppIcon(app, installed = app.packageName != null && installed.containsKey(app.packageName), modifier = modifier, size = size)
}
