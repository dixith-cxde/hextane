package dev.hextane.app.ui.updates

import dev.hextane.app.ui.components.Symbols
import androidx.compose.ui.res.painterResource
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.groupedItemColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import dev.hextane.app.ui.components.pageTopBarColors
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hextane.app.data.TrackedApp
import dev.hextane.app.ui.components.AppIcon

@Composable
fun UpdatesScreen(
    apps: List<TrackedApp>,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val updates = apps.filter { it.hasUpdate }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Updates") },
                subtitle = { Text("${updates.size} ready to install") },
                scrollBehavior = scrollBehavior,
                colors = pageTopBarColors(),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            if (updates.isNotEmpty()) {
                item(key = "update-all") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Button(onClick = { }, shapes = ButtonDefaults.shapes()) {
                            Icon(
                                painterResource(Symbols.Download),
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                            Text("Update all")
                        }
                    }
                }
            }
            itemsIndexed(updates, key = { _, app -> app.id }) { index, app ->
                SegmentedListItem(
                    onClick = { },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = updates.size),
                    colors = groupedItemColors(),
                    modifier = Modifier.animateItem(),
                    leadingContent = { AppIcon(id = app.id, name = app.name) },
                    supportingContent = {
                        Text(
                            text = buildString {
                                append("${app.installedVersion} → ${app.latestVersion}")
                                if (app.isPreRelease) append(" · pre-release")
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingContent = {
                        FilledTonalIconButton(onClick = { }, shapes = IconButtonDefaults.shapes()) {
                            Icon(painterResource(Symbols.Download), contentDescription = "Update ${app.name}")
                        }
                    },
                ) {
                    Text(app.name, maxLines = 1)
                }
            }
        }
    }
}
