package dev.hextane.app.ui.components

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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
