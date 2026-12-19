package dev.hextane.app.ui.apps

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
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
import androidx.compose.runtime.remember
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
import dev.hextane.app.ui.components.Pill
import dev.hextane.app.ui.components.HextaneMark
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.singleLineBaseline
import dev.hextane.app.ui.components.UpdateButton
import dev.hextane.app.ui.components.Tag
import dev.hextane.app.ui.components.groupedItemColors
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.pageTopBarColors
import kotlinx.coroutines.launch

enum class SortOrder(val label: String) { Name("Name"), Added("Recently added"), Released("Latest release"), Status("Status") }
enum class StatusFilter(val label: String) { All("All apps"), Updates("Has update"), Installed("Installed"), NotInstalled("Not installed") }

/** Which flow the empty state's shortcuts open. */
enum class AddShortcut { Url, Search, Stars, List, File }

@Composable
fun AppsScreen(
    bottomPadding: Dp,
    onOpen: (TrackedApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hextane = LocalContext.current.hextane
    val apps by hextane.store.apps.collectAsStateWithLifecycle()
    val installed by hextane.store.installed.collectAsStateWithLifecycle()
    val checking by hextane.store.checking.collectAsStateWithLifecycle()
    val states by hextane.installer.states.collectAsStateWithLifecycle()
    val actions = rememberAppActions()
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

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
    val updates = apps.filter { statusOf(it) == AppStatus.Update }
    val updateCount = updates.size
    // What "Update all" may start: has a downloadable asset, isn't track-only, isn't already busy.
    val installable = updates.filter { a ->
        a.latestAsset != null && !a.flag("trackOnly") &&
            states[a.id].let { it !is InstallState.Downloading && it != InstallState.Installing }
    }
    val refreshing = checking.isNotEmpty()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            // The home page: a compact bar at the top with the app's mark and name, and the summary
            // line right under it (no large collapsing title).
            TopAppBar(
                navigationIcon = {
                    HextaneMark(Modifier.padding(start = 16.dp, end = 4.dp).size(26.dp))
                },
                title = {
                    Column {
                        Text("Hextane", style = MaterialTheme.typography.titleMediumEmphasized)
                        Text(
                            when {
                                apps.isEmpty() -> "Your apps, straight from the source"
                                updateCount > 0 -> "${apps.size} tracked · $updateCount update${if (updateCount == 1) "" else "s"}"
                                else -> "${apps.size} tracked · all up to date"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (apps.isNotEmpty()) {
                        IconButton(onClick = { searching = !searching; if (!searching) query.clearText() }, shapes = IconButtonDefaults.shapes()) {
                            Icon(painterResource(if (searching) Symbols.Close else Symbols.Search), if (searching) "Close search" else "Search")
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = pageTopBarColors(),
            )
        },
    ) { inner ->
        if (apps.isEmpty()) {
            EmptyApps(Modifier.padding(top = inner.calculateTopPadding()).padding(bottom = bottomPadding))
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding + 16.dp),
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
                if (updates.isNotEmpty() && filter == StatusFilter.All && !searching) item(key = "updates-card") {
                    UpdatesCard(updates, installable, onUpdateAll = { actions.installAll(installable) }, modifier = Modifier.animateItem())
                }
                item(key = "filters") {
                    FilterSortBar(
                        filter = filter, source = source, sort = sort,
                        sources = apps.map { it.source }.distinct(),
                        onFilter = { f, src -> filter = f; source = src },
                        onSort = { sort = it },
                    )
                }
                if (visible.isEmpty()) {
                    item(key = "none") {
                        Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Nothing matches", style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.onSurface)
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
    if (title != null) item(key = "h-$title", contentType = "header") { Header(title, apps.size, Modifier.animateItem()) }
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
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = groupedItemColors(),
        interactionSource = interaction,
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { AppIcon(app, installed = installed != null, pressed = pressed) },
        supportingContent = { VersionLine(app, installed, state, status) },
        trailingContent = { RowAction(app, status, state, actions) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                app.name,
                style = MaterialTheme.typography.titleMedium,
                color = c.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (app.latest?.prerelease == true) Tag("Pre")
        }
    }
}

/**
 * The line under an app's name: what is happening right now, or its versions. An update reads
 * "installed → [latest]" with the new version in an accent pill.
 */
@Composable
private fun VersionLine(app: TrackedApp, installed: InstalledInfo?, state: InstallState?, status: AppStatus) {
    val c = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyMedium
    @Composable
    fun line(text: String, color: androidx.compose.ui.graphics.Color = c.onSurfaceVariant) =
        Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)

    when {
        state is InstallState.Failed -> line(state.message, c.error)
        state is InstallState.Downloading -> line("Downloading" + (state.progress?.let { " · ${(it * 100).toInt()}%" } ?: "…"), c.primary)
        state is InstallState.Installing -> line("Installing…", c.primary)
        status == AppStatus.Update -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.singleLineBaseline(),
        ) {
            Text(
                installed?.versionName.orEmpty(), style = style, color = c.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            Text("→", style = style, color = c.onSurfaceVariant)
            Pill(app.latest?.version.orEmpty(), Modifier.weight(1f, fill = false), color = c.primaryContainer, content = c.onPrimaryContainer)
        }
        installed != null -> line(installed.versionName.orEmpty())
        app.error != null && app.latest == null -> line(app.error, c.error)
        app.latest != null -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.singleLineBaseline(),
        ) {
            Pill(app.latest.version, Modifier.weight(1f, fill = false), color = c.surfaceContainerHighest, content = c.onSurfaceVariant)
            Text("available", style = style, color = c.onSurfaceVariant, maxLines = 1)
        }
        app.lastChecked == 0L -> line("Checking…")
        else -> line("No release yet")
    }
}

/**
 * Top of the list when updates are waiting: a tinted card with an expressive shape, how many
 * there are and which, and one button to update everything that can be installed directly.
 */
@Composable
private fun UpdatesCard(updates: List<TrackedApp>, installable: List<TrackedApp>, onUpdateAll: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(
        color = c.primaryContainer,
        contentColor = c.onPrimaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(48.dp).background(c.primary, MaterialShapes.Cookie9Sided.toShape()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(Symbols.UpdateFill), null, tint = c.onPrimary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "${updates.size} update${if (updates.size == 1) "" else "s"} available",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = c.onPrimaryContainer,
                )
                Text(
                    updates.joinToString(", ") { it.name },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onPrimaryContainer.copy(alpha = 0.8f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (installable.isNotEmpty()) {
                UpdateButton(if (installable.size == updates.size) "Update all" else "Update ${installable.size}", onUpdateAll)
            }
        }
    }
}

fun sourceIcon(s: SourceType): Int = when (s) {
    SourceType.GitHub, SourceType.GitLab, SourceType.Codeberg, SourceType.Forgejo, SourceType.Bitbucket -> Symbols.Code
    SourceType.FDroid -> Symbols.Storefront
    SourceType.Html -> Symbols.Language
}

/** First run: just the illustration and a title; the + button is the way in. Scrolls on short screens. */
@Composable
private fun EmptyApps(modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = maxHeight).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(icon = Symbols.Package, title = "No apps yet", body = null)
        }
    }
}
