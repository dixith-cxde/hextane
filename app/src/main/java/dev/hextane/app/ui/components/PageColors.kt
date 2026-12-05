package dev.hextane.app.ui.components

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/*
 * Page and list colors used everywhere. Pages sit on `surface`; grouped list items are one
 * step up (`surfaceContainerHigh`), so each group reads as a single soft card in both
 * light and dark mode.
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
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
)
