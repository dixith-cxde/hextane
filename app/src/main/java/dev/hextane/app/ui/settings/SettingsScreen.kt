package dev.hextane.app.ui.settings

import dev.hextane.app.ui.components.Symbols
import androidx.compose.ui.res.painterResource
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.groupedItemColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import dev.hextane.app.ui.components.pageTopBarColors
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Settings") },
                scrollBehavior = scrollBehavior,
                colors = pageTopBarColors(),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item {
                SegmentedListItem(
                    onClick = { onDynamicColorChange(!dynamicColor) },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    colors = groupedItemColors(),
                    leadingContent = { Icon(painterResource(Symbols.Palette), contentDescription = null) },
                    supportingContent = { Text("Use colors from your wallpaper") },
                    trailingContent = {
                        Switch(
                            checked = dynamicColor,
                            onCheckedChange = onDynamicColorChange,
                            thumbContent = if (dynamicColor) {
                                { Icon(painterResource(Symbols.Check), contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                            } else {
                                null
                            },
                        )
                    },
                ) { Text("Dynamic color") }
            }
            item {
                SegmentedListItem(
                    onClick = { },
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                    colors = groupedItemColors(),
                    leadingContent = { Icon(painterResource(Symbols.Schedule), contentDescription = null) },
                    supportingContent = { Text("Every 6 hours") },
                ) { Text("Update check interval") }
            }
        }
    }
}
