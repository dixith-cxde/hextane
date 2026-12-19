package dev.hextane.app.ui.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import dev.hextane.app.data.TrackedApp
import dev.hextane.app.data.status
import dev.hextane.app.hextane
import dev.hextane.app.install.InstallState
import dev.hextane.app.ui.apps.AppRow
import dev.hextane.app.ui.apps.rememberAppActions
import dev.hextane.app.ui.components.EmptyState
import dev.hextane.app.ui.components.Header
import dev.hextane.app.ui.components.RoundIcon
import dev.hextane.app.ui.components.HextaneMark
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.UpdateButton
import dev.hextane.app.ui.components.ago
import dev.hextane.app.ui.components.groupedItemColors
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.pageTopBarColors
import dev.hextane.app.update.SelfUpdateState
import dev.hextane.app.update.release
import kotlinx.coroutines.launch

@Composable
fun UpdatesScreen(bottomPadding: Dp, onOpen: (TrackedApp) -> Unit, onShowSelfUpdate: () -> Unit, modifier: Modifier = Modifier) {
    val hextane = LocalContext.current.hextane
    val apps by hextane.store.apps.collectAsStateWithLifecycle()
    val installed by hextane.store.installed.collectAsStateWithLifecycle()
    val checking by hextane.store.checking.collectAsStateWithLifecycle()
    val lastCheck by hextane.store.lastCheck.collectAsStateWithLifecycle()
    val states by hextane.installer.states.collectAsStateWithLifecycle()
    val self by hextane.selfUpdater.state.collectAsStateWithLifecycle()
    val actions = rememberAppActions()
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val refreshing = checking.isNotEmpty()

    // Busy apps stay in the list until they finish, so progress doesn't vanish mid-install.
    val updates = apps.filter { (it.status(installed[it.packageName]) == AppStatus.Update || states.containsKey(it.id)) && !it.flag("trackOnly") }
        .sortedBy { it.name.lowercase() }
    val tracked = apps.filter { it.flag("trackOnly") && it.status(installed[it.packageName]) == AppStatus.Update }
    val selfRelease = self.release
    // A failed install isn't "busy": it can be retried with the rest.
    fun busy(id: String) = states[id].let { it is InstallState.Downloading || it is InstallState.Installing }
    val checkedAt = maxOf(lastCheck, apps.maxOfOrNull { it.lastChecked } ?: 0L)
    fun checkAll() = scope.launch { hextane.store.checkAll() }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Updates") },
                subtitle = { Text(if (refreshing) "Checking ${checking.size} app${if (checking.size == 1) "" else "s"}…" else "Last checked ${ago(checkedAt)} · pull down to check") },
                scrollBehavior = scrollBehavior,
                colors = pageTopBarColors(),
            )
        },
    ) { inner ->
        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { checkAll() },
            state = pullState,
            modifier = Modifier.padding(top = inner.calculateTopPadding()),
            indicator = { PullToRefreshDefaults.LoadingIndicator(state = pullState, isRefreshing = refreshing, modifier = Modifier.align(Alignment.TopCenter)) },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                if (selfRelease != null && self !is SelfUpdateState.UpToDate) item(key = "self") {
                    SegmentedListItem(
                        onClick = onShowSelfUpdate,
                        shapes = ListItemDefaults.segmentedShapes(0, 1),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            supportingContentColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        ),
                        leadingContent = { RoundIcon(Symbols.RocketLaunch, tertiary = true) },
                        supportingContent = { Text("You have ${hextane.selfUpdater.currentVersion} · tap to update") },
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) { Text("Hextane ${selfRelease.version} is ready") }
                }
                if (updates.isNotEmpty()) {
                    item(key = "all") {
                        val busyCount = updates.count { busy(it.id) }
                        UpdateButton(
                            text = if (updates.size == 1) "Update ${updates[0].name}" else "Update all ${updates.size}",
                            onClick = { actions.installAll(updates.filterNot { busy(it.id) }) },
                            enabled = busyCount < updates.size,
                            height = ButtonDefaults.MediumContainerHeight,
                            modifier = Modifier.padding(bottom = 4.dp).fillMaxWidth(),
                        )
                    }
                    item(key = "h") { Header("Ready to install") }
                    itemsIndexed(updates, key = { _, a -> a.id }) { i, app ->
                        AppRow(app, installed[app.packageName], states[app.id], actions, i, updates.size, Modifier.animateItem()) { onOpen(app) }
                    }
                } else {
                    item(key = "empty") {
                        Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
                            if (apps.isEmpty()) {
                                EmptyState(
                                    icon = Symbols.Update,
                                    title = "Nothing to update yet",
                                    body = "Add apps from the + button. Their new releases show up here.",
                                )
                            } else {
                                // Apps whose last check failed aren't "on the latest release": count only the rest.
                                val unchecked = apps.count { it.error != null && it.latest == null }
                                val ok = apps.size - unchecked
                                EmptyState(
                                    icon = if (ok == 0) Symbols.CloudOff else Symbols.CheckCircle,
                                    title = if (ok == 0) "Couldn't check" else "All caught up",
                                    body = when {
                                        ok == 0 -> "None of your apps could be checked. They're listed below."
                                        unchecked == 0 -> "${apps.size} app${if (apps.size == 1) " is" else "s are"} on the latest release."
                                        else -> "$ok of ${apps.size} apps ${if (ok == 1) "is" else "are"} on the latest release."
                                    },
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilledTonalButton(onClick = ::checkAll, enabled = !refreshing, shapes = ButtonDefaults.shapes()) {
                                            Icon(painterResource(Symbols.Refresh), null, Modifier.size(ButtonDefaults.IconSize))
                                            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                                            Text("Check now")
                                        }
                                        Text(
                                            "Checked ${ago(checkedAt)} · background checks in Settings",
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (tracked.isNotEmpty()) {
                    item(key = "th") { Header("New releases (track only)") }
                    itemsIndexed(tracked, key = { _, a -> "t-" + a.id }) { i, app ->
                        AppRow(app, installed[app.packageName], states[app.id], actions, i, tracked.size, Modifier.animateItem()) { onOpen(app) }
                    }
                }
                val failed = apps.filter { it.error != null && it.latest == null }
                if (failed.isNotEmpty()) {
                    item(key = "fh") { Header("Couldn't check") }
                    itemsIndexed(failed, key = { _, a -> "f-" + a.id }) { i, app ->
                        SegmentedListItem(
                            onClick = { onOpen(app) },
                            shapes = ListItemDefaults.segmentedShapes(i, failed.size),
                            colors = groupedItemColors(),
                            leadingContent = { RoundIcon(Symbols.CloudOff, tertiary = true) },
                            supportingContent = { Text(app.error.orEmpty(), color = MaterialTheme.colorScheme.error, maxLines = 2) },
                        ) { Text(app.name) }
                    }
                }
            }
        }
    }
}
