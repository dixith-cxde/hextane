package dev.hextane.app.ui.components

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/*
 * Page and list colors used everywhere. Pages sit on `surface`; grouped list items sit on
 * [dev.hextane.app.ui.theme.cardColor] (white in light mode, a step up in dark mode), so each
 * group reads as one soft card.
 */

@Composable
fun pageColor(): Color = MaterialTheme.colorScheme.surface

@Composable
fun pageTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = pageColor(),
    scrolledContainerColor = pageColor(),
)

@Composable
fun groupedItemColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = dev.hextane.app.ui.theme.cardColor(),
)

/**
 * Shapes for a row in a bubbly group: 28dp outer corners on the group's first and last rows,
 * 8dp where rows meet, and every corner squeezes to 20dp while pressed.
 */
@Composable
fun bubbleShapes(index: Int, count: Int): androidx.compose.material3.ListItemShapes {
    val outer = 28.dp
    val inner = 8.dp
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = if (index == 0) outer else inner, topEnd = if (index == 0) outer else inner,
        bottomStart = if (index == count - 1) outer else inner, bottomEnd = if (index == count - 1) outer else inner,
    )
    val pressed = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    return ListItemDefaults.shapes(shape = shape, pressedShape = pressed)
}
