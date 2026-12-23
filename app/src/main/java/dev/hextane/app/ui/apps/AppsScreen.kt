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
import dev.hextane.app.ui.components.CircleButton
import androidx.compose.ui.focus.focusRequester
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
    searching: Boolean,
    onSearching: (Boolean) -> Unit,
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
    val query = rememberTextFieldState()
    androidx.compose.runtime.LaunchedEffect(searching) { if (!searching) query.clearText() }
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
            // Home's bar: the mark, the view switcher beside it, search on the right.
            TopAppBar(
                navigationIcon = {
                    HextaneMark(Modifier.padding(start = 16.dp, end = 10.dp).size(24.dp))
                },
                title = {
                    if (apps.isNotEmpty()) ViewSwitcher(
                        filter = filter, source = source, sort = sort,
                        sources = apps.map { it.source }.distinct(),
                        onFilter = { f, src -> filter = f; source = src },
                        onSort = { sort = it },
                    ) else Text("Hextane", style = MaterialTheme.typography.titleMediumEmphasized)
                },
                actions = {
                    // Search: a bare bold glyph, no button background; it turns into × while searching.
                    if (apps.isNotEmpty()) androidx.compose.material3.IconButton(
                        onClick = { onSearching(!searching) },
                        shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                        modifier = Modifier.padding(end = 8.dp).size(48.dp),
                    ) {
                        androidx.compose.animation.Crossfade(searching, label = "searchIcon") { on ->
                            Icon(
                                painterResource(if (on) Symbols.CloseBold else Symbols.SearchBold),
                                if (on) "Close search" else "Search your apps",
                                Modifier.size(26.dp),
                            )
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
                    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
                    dev.hextane.app.ui.components.RoundField(
                        state = query, placeholder = "Search your apps",
                        leadingIcon = Symbols.Search,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        fieldModifier = Modifier.focusRequester(focus),
                    )
                }
                if (updates.isNotEmpty() && filter == StatusFilter.All && !searching) item(key = "updates-card") {
                    UpdatesStrip(updates, installable, onShow = { filter = StatusFilter.Updates }, onUpdateAll = { actions.installAll(installable) }, modifier = Modifier.animateItem())
                }
                if (filter != StatusFilter.All || source != null) item(key = "active-filter") {
                    ActiveFilter(listOfNotNull(filter.takeIf { it != StatusFilter.All }?.label, source?.label).joinToString(" · "), visible.size, Modifier.animateItem()) {
                        filter = StatusFilter.All; source = null
                    }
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
    flat: Boolean = false,
    onClick: () -> Unit,
) {
    val status = app.status(installed)
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    SegmentedListItem(
        onClick = onClick,
        shapes = dev.hextane.app.ui.components.bubbleShapes(index, count),
        colors = if (flat) ListItemDefaults.segmentedColors(containerColor = androidx.compose.ui.graphics.Color.Transparent) else groupedItemColors(),
        interactionSource = interaction,
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        // Roomy rows: more air above and below, a bigger icon, so each group reads as a solid card.
        contentPadding = PaddingValues(start = 16.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
        leadingContent = { AppIcon(app, installed = installed != null, pressed = pressed, size = if (flat) 40.dp else 52.dp) },
        supportingContent = { VersionLine(app, installed, state, status) },
        trailingContent = { RowAction(app, status, state, actions) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                app.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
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
    val style = MaterialTheme.typography.bodySmall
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
 * Top of the list when updates are waiting: a tinted accent card with the count and names (tap it
 * to show only those), and a solid Update all button.
 */
@Composable
private fun UpdatesStrip(updates: List<TrackedApp>, installable: List<TrackedApp>, onShow: () -> Unit, onUpdateAll: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        onClick = onShow,
        shape = MaterialTheme.shapes.extraLarge,
        color = c.primaryContainer,
        contentColor = c.onPrimaryContainer,
        modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(c.primary, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(Symbols.Upgrade), null, Modifier.size(22.dp), tint = c.onPrimary)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    "${updates.size} update${if (updates.size == 1) "" else "s"} ready",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), maxLines = 1,
                )
                Text(
                    updates.joinToString(", ") { it.name },
                    style = MaterialTheme.typography.bodySmall, color = c.onPrimaryContainer.copy(alpha = 0.75f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (installable.isNotEmpty()) dev.hextane.app.ui.components.ActionButton(
                if (installable.size == updates.size) "Update all" else "Update ${installable.size}",
                dev.hextane.app.ui.components.ActionTone.Update, onUpdateAll, icon = null,
            )
        }
    }
}

/** A chip naming the filter in use and how many it shows, with a × to clear it. */
@Composable
private fun ActiveFilter(label: String, count: Int, modifier: Modifier = Modifier, onClear: () -> Unit) {
    val h = ButtonDefaults.ExtraSmallContainerHeight
    Row(modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
        Button(
            onClick = onClear,
            shapes = ButtonDefaults.shapesFor(h),
            contentPadding = PaddingValues(start = 12.dp, end = 8.dp),
            modifier = Modifier.heightIn(min = h),
        ) {
            Text("$label  $count", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
            Icon(painterResource(Symbols.Close), "Clear filter", Modifier.size(14.dp))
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
