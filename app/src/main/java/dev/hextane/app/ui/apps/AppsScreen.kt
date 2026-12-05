package dev.hextane.app.ui.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hextane.app.data.AppStatus
import dev.hextane.app.data.InstalledInfo
import dev.hextane.app.data.SourceType
import dev.hextane.app.data.TrackedApp
import dev.hextane.app.data.status
import dev.hextane.app.hextane
import dev.hextane.app.install.InstallState
import dev.hextane.app.ui.components.AppIcon
import dev.hextane.app.ui.components.ChipOption
import dev.hextane.app.ui.components.DropdownChip
import dev.hextane.app.ui.components.EmptyState
import dev.hextane.app.ui.components.Header
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.Tag
import dev.hextane.app.ui.components.groupedItemColors
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.pageTopBarColors
import kotlinx.coroutines.launch

enum class SortOrder(val label: String) { Name("Name"), Added("Recently added"), Released("Latest release"), Status("Status") }
enum class StatusFilter(val label: String) { All("All apps"), Updates("Has update"), Installed("Installed"), NotInstalled("Not installed") }

/** Which flow the empty state's shortcuts open. */
enum class AddShortcut { Url, Search, Stars, List }

@Composable
fun AppsScreen(
    bottomPadding: Dp,
    onOpen: (TrackedApp) -> Unit,
    onAdd: (AddShortcut) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hextane = LocalContext.current.hextane
    val apps by hextane.store.apps.collectAsStateWithLifecycle()
    val installed by hextane.store.installed.collectAsStateWithLifecycle()
    val checking by hextane.store.checking.collectAsStateWithLifecycle()
    val states by hextane.installer.states.collectAsStateWithLifecycle()
    val actions = rememberAppActions()
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var sort by rememberSaveable { mutableStateOf(SortOrder.Name) }
    var filter by rememberSaveable { mutableStateOf(StatusFilter.All) }
    var source by rememberSaveable { mutableStateOf<SourceType?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val query = rememberTextFieldState()
    val q = query.text.toString().trim()

    fun statusOf(a: TrackedApp) = a.status(installed[a.packageName])
    val visible = apps
        .filter { source == null || it.source == source }
        .filter { q.isEmpty() || it.name.contains(q, true) || it.repo.contains(q, true) }
        .filter {
            when (filter) {
                StatusFilter.All -> true
                StatusFilter.Updates -> statusOf(it) == AppStatus.Update
                StatusFilter.Installed -> statusOf(it) != AppStatus.NotInstalled
                StatusFilter.NotInstalled -> statusOf(it) == AppStatus.NotInstalled
            }
        }
        .let { list ->
            when (sort) {
                SortOrder.Name -> list.sortedBy { it.name.lowercase() }
                SortOrder.Added -> list.sortedByDescending { it.addedAt }
                SortOrder.Released -> list.sortedByDescending { it.latest?.date ?: 0 }
                SortOrder.Status -> list.sortedWith(compareBy({ statusOf(it).ordinal }, { it.name.lowercase() }))
            }
        }
    val updateCount = apps.count { statusOf(it) == AppStatus.Update }
    val refreshing = checking.isNotEmpty()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Apps") },
                subtitle = {
                    Text(
                        when {
                            apps.isEmpty() -> "Nothing tracked yet"
                            updateCount > 0 -> "${apps.size} tracked · $updateCount update${if (updateCount == 1) "" else "s"}"
                            else -> "${apps.size} tracked · all up to date"
                        },
                    )
                },
                actions = {
                    if (apps.isNotEmpty()) {
                        IconButton(onClick = { searching = !searching; if (!searching) query.clearText() }, shapes = IconButtonDefaults.shapes()) {
                            Icon(painterResource(if (searching) Symbols.Close else Symbols.Search), if (searching) "Close search" else "Search")
                        }
                        IconButton(
                            onClick = { scope.launch { hextane.store.checkAll() } },
                            enabled = !refreshing,
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            if (refreshing) LoadingIndicator(Modifier.size(24.dp))
                            else Icon(painterResource(Symbols.Refresh), "Check for updates")
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = pageTopBarColors(),
            )
        },
    ) { inner ->
        if (apps.isEmpty()) {
            EmptyApps(Modifier.padding(top = inner.calculateTopPadding()).padding(bottom = bottomPadding), onAdd)
            return@Scaffold
        }
        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { scope.launch { hextane.store.checkAll() } },
            state = pullState,
            modifier = Modifier.padding(top = inner.calculateTopPadding()),
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(state = pullState, isRefreshing = refreshing, modifier = Modifier.align(Alignment.TopCenter))
            },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                if (searching) item(key = "search") {
                    OutlinedTextField(
                        state = query,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        placeholder = { Text("Search your apps") },
                        leadingIcon = { Icon(painterResource(Symbols.Search), null) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                }
                item(key = "filters") {
                    val sources = apps.map { it.source }.distinct()
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    ) {
                        item {
                            DropdownChip(
                                icon = Symbols.SwapVert, title = "Sort by",
                                options = SortOrder.entries.map { ChipOption(it, it.label) },
                                selected = sort, default = SortOrder.Name, onSelect = { sort = it },
                            )
                        }
                        item {
                            DropdownChip(
                                icon = Symbols.FilterList, title = "Show",
                                options = StatusFilter.entries.map { ChipOption(it, it.label) },
                                selected = filter, default = StatusFilter.All, onSelect = { filter = it },
                            )
                        }
                        if (sources.size > 1) item {
                            DropdownChip<SourceType?>(
                                icon = Symbols.Category, title = "Source",
                                options = listOf(ChipOption<SourceType?>(null, "All sources")) + sources.map { ChipOption<SourceType?>(it, it.label, sourceIcon(it)) },
                                selected = source, default = null, onSelect = { source = it },
                            )
                        }
                    }
                }
                if (visible.isEmpty()) {
                    item(key = "none") {
                        Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Nothing matches", style = MaterialTheme.typography.titleMediumEmphasized)
                            TextButton(onClick = { filter = StatusFilter.All; source = null; query.clearText() }) { Text("Clear filters") }
                        }
                    }
                } else if (sort == SortOrder.Name && filter == StatusFilter.All) {
                    val groups = visible.groupBy { statusOf(it) }
                    section("Updates", groups[AppStatus.Update].orEmpty(), installed, states, actions, onOpen)
                    section("Installed", groups[AppStatus.Installed].orEmpty(), installed, states, actions, onOpen)
                    section("Not installed", groups[AppStatus.NotInstalled].orEmpty(), installed, states, actions, onOpen)
                } else {
                    section(null, visible, installed, states, actions, onOpen)
                }
            }
        }
    }
}

private fun LazyListScope.section(
    title: String?,
    apps: List<TrackedApp>,
    installed: Map<String, InstalledInfo>,
    states: Map<String, InstallState>,
    actions: AppActions,
    onOpen: (TrackedApp) -> Unit,
) {
    if (apps.isEmpty()) return
    if (title != null) item(key = "h-$title", contentType = "header") { Header(title, Modifier.animateItem()) }
    itemsIndexed(apps, key = { _, a -> a.id }, contentType = { _, _ -> "app" }) { i, app ->
        AppRow(app, installed[app.packageName], states[app.id], actions, i, apps.size, Modifier.animateItem()) { onOpen(app) }
    }
}

@Composable
fun AppRow(
    app: TrackedApp,
    installed: InstalledInfo?,
    state: InstallState?,
    actions: AppActions,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val status = app.status(installed)
    val c = MaterialTheme.colorScheme
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = groupedItemColors(),
        modifier = modifier,
        leadingContent = { AppIcon(app, installed = installed != null) },
        supportingContent = {
            val line = when {
                state is InstallState.Failed -> state.message
                state is InstallState.Downloading -> "Downloading" + (state.progress?.let { " · ${(it * 100).toInt()}%" } ?: "…")
                state is InstallState.Installing -> "Installing…"
                status == AppStatus.Update -> "${installed?.versionName} → ${app.latest?.version}"
                installed != null -> installed.versionName
                app.error != null && app.latest == null -> app.error
                app.latest != null -> "${app.latest.version} available"
                app.lastChecked == 0L -> "Checking…"
                else -> "No release yet"
            }
            Text(
                line,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = when {
                    state is InstallState.Failed || (app.error != null && app.latest == null) -> c.error
                    status == AppStatus.Update -> c.primary
                    else -> c.onSurfaceVariant
                },
            )
        },
        trailingContent = { RowAction(app, status, state, actions) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(app.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (app.latest?.prerelease == true) Tag("Pre")
        }
    }
}

fun sourceIcon(s: SourceType): Int = when (s) {
    SourceType.GitHub, SourceType.GitLab, SourceType.Codeberg, SourceType.Forgejo, SourceType.Bitbucket -> Symbols.Code
    SourceType.FDroid -> Symbols.Storefront
    SourceType.Html -> Symbols.Language
}

/** First run: what Hextane does, and one-tap ways to add the first app. */
@Composable
private fun EmptyApps(modifier: Modifier, onAdd: (AddShortcut) -> Unit) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyState(
            icon = Symbols.Package,
            title = "No apps yet",
            body = "Track Android apps straight from where they're published. Hextane checks their releases and installs updates for you.",
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Shortcut(Symbols.Link, "Paste a link") { onAdd(AddShortcut.Url) }
                Shortcut(Symbols.Search, "Search GitHub") { onAdd(AddShortcut.Search) }
                Shortcut(Symbols.Star, "Import stars") { onAdd(AddShortcut.Stars) }
            }
        }
        Text(
            "Works with GitHub, GitLab, Codeberg, Forgejo, F-Droid, IzzyOnDroid and web pages with APK links. Pre-releases too.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
    }
}

@Composable
private fun Shortcut(icon: Int, label: String, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(painterResource(icon), null, Modifier.size(AssistChipDefaults.IconSize)) },
        shape = MaterialTheme.shapes.large,
    )
}
