package dev.hextane.app.ui.apps

import dev.hextane.app.ui.components.Symbols
import androidx.compose.ui.res.painterResource
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.groupedItemColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import dev.hextane.app.ui.components.pageTopBarColors
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import dev.hextane.app.data.TrackedApp
import dev.hextane.app.ui.components.AppIcon
import dev.hextane.app.ui.components.SectionHeader
import kotlinx.coroutines.delay

private enum class SortOrder(val label: String) {
    Name("Sort by name"),
    RecentlyAdded("Sort by recently added"),
}

@Composable
fun AppsScreen(
    apps: List<TrackedApp>,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var sortOrder by rememberSaveable { mutableStateOf(SortOrder.Name) }
    var menuExpanded by remember { mutableStateOf(false) }
    val sorted = when (sortOrder) {
        SortOrder.Name -> apps.sortedBy { it.name.lowercase() }
        SortOrder.RecentlyAdded -> apps.reversed()
    }
    val updates = sorted.filter { it.hasUpdate }
    val installed = sorted.filter { it.isInstalled && !it.hasUpdate }
    val notInstalled = sorted.filter { !it.isInstalled }

    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(1_500) // placeholder for the real update check
            refreshing = false
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Apps") },
                subtitle = { Text("${apps.size} tracked · ${updates.size} updates") },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(painterResource(Symbols.MoreVert), contentDescription = "More options")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    onClick = {
                                        sortOrder = order
                                        menuExpanded = false
                                    },
                                    trailingIcon = if (order == sortOrder) {
                                        { Icon(painterResource(Symbols.Check), contentDescription = "Selected") }
                                    } else {
                                        null
                                    },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(painterResource(Symbols.Settings), contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenSettings()
                                },
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = pageTopBarColors(),
            )
        },
    ) { innerPadding ->
        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { refreshing = true },
            state = pullState,
            modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullState,
                    isRefreshing = refreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                appSection("Updates", updates)
                appSection("Installed", installed)
                appSection("Not installed", notInstalled)
            }
        }
    }
}

private fun LazyListScope.appSection(title: String, apps: List<TrackedApp>) {
    if (apps.isEmpty()) return
    item(key = "header-$title", contentType = "header") {
        SectionHeader(title, Modifier.animateItem())
    }
    itemsIndexed(apps, key = { _, app -> app.id }, contentType = { _, _ -> "app" }) { index, app ->
        AppRow(app, index, apps.size, Modifier.animateItem())
    }
}

@Composable
private fun AppRow(app: TrackedApp, index: Int, count: Int, modifier: Modifier = Modifier) {
    SegmentedListItem(
        onClick = { },
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = groupedItemColors(),
        modifier = modifier,
        leadingContent = { AppIcon(id = app.id, name = app.name) },
        supportingContent = {
            Text(
                text = when {
                    app.hasUpdate -> "${app.latestVersion} available"
                    else -> app.installedVersion ?: app.latestVersion ?: "Not checked yet"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = if (app.hasUpdate) {
            {
                FilledTonalIconButton(
                    onClick = { },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(painterResource(Symbols.Download), contentDescription = "Update ${app.name}")
                }
            }
        } else {
            null
        },
    ) {
        Text(app.name, maxLines = 1)
    }
}
