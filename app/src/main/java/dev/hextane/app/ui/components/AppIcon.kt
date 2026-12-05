package dev.hextane.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.absoluteValue

/** Only soft, rounded shapes: four-sided cookie, four-leaf clover and circle. */
private val iconShapes = listOf(
    MaterialShapes.Cookie4Sided,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Circle,
)

/**
 * Stand-in icon until real APK icons are loaded: the app's first letter inside a
 * soft M3 Expressive shape, picked from the app's id so it stays stable.
 */
@Composable
fun AppIcon(
    id: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    val seed = id.hashCode().absoluteValue
    val shape = iconShapes[seed % iconShapes.size].toShape()
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (seed % 3) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.take(1).uppercase(),
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = content,
        )
    }
}
