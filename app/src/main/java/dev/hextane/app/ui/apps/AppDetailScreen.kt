package dev.hextane.app.ui.apps

import androidx.compose.foundation.basicMarquee
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hextane.app.data.AppStatus
import dev.hextane.app.data.ReleasePicker
import dev.hextane.app.data.status
import dev.hextane.app.hextane
import dev.hextane.app.install.InstallState
import dev.hextane.app.ui.components.AppIcon
import dev.hextane.app.ui.components.Gap
import dev.hextane.app.ui.components.Header
import dev.hextane.app.ui.components.MarkdownText
import dev.hextane.app.ui.components.RoundIcon
import dev.hextane.app.ui.components.HextaneMark
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.ActionButton
import dev.hextane.app.ui.components.ActionTone
import dev.hextane.app.ui.components.UpdateButton
import dev.hextane.app.ui.components.Tag
import dev.hextane.app.ui.components.ago
import dev.hextane.app.ui.components.groupedItemColors
import dev.hextane.app.ui.components.mb
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.pageTopBarColors
import kotlinx.coroutines.launch

@Composable
fun AppDetailScreen(appId: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val hextane = LocalContext.current.hextane
    val apps by hextane.store.apps.collectAsStateWithLifecycle()
    val installedMap by hextane.store.installed.collectAsStateWithLifecycle()
    val checking by hextane.store.checking.collectAsStateWithLifecycle()
    val states by hextane.installer.states.collectAsStateWithLifecycle()
    val app = apps.firstOrNull { it.id == appId } ?: run { LaunchedEffect(Unit) { onClose() }; return }
    val installed = installedMap[app.packageName]
    val status = app.status(installed)
    val state = states[app.id]
    val actions = rememberAppActions()
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var menu by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var notesOpen by remember { mutableStateOf(false) }
    val isChecking = app.id in checking

    // Never checked (just added): look now.
    LaunchedEffect(app.id) { if (app.lastChecked == 0L) hextane.store.check(app.id) }

    fun recheck() = scope.launch { hextane.store.check(app.id) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            dev.hextane.app.ui.components.PageBar(
                title = "",
                onBack = onClose,
                scrollBehavior = scrollBehavior,
                actions = {
                    Box {
                        dev.hextane.app.ui.components.CircleButton(Symbols.MoreVert, "More", { menu = true }, size = 36.dp)
                        DropdownMenuPopup(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 2)) {
                                DropdownMenuItem(
                                    text = { Text("Open source page") }, shape = MenuDefaults.itemShape(0, 2).shape,
                                    leadingIcon = { Icon(painterResource(Symbols.OpenInNew), null) },
                                    onClick = { menu = false; actions.openUrl(app.url) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share link") }, shape = MenuDefaults.itemShape(1, 2).shape,
                                    leadingIcon = { Icon(painterResource(Symbols.Share), null) },
                                    onClick = { menu = false; actions.share(app.url) },
                                )
                            }
                            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                            DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 2)) {
                                DropdownMenuItem(
                                    text = { Text("Remove from Hextane") }, shape = MenuDefaults.itemShape(0, 1).shape,
                                    leadingIcon = { Icon(painterResource(Symbols.Delete), null) },
                                    onClick = { menu = false; confirmRemove = true },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = inner.calculateTopPadding(), bottom = 48.dp),
        ) {
            item(key = "hero") {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, installed = installed != null, size = 88.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // The app's name: one line; a name too long to fit scrolls by slowly instead
                        // of wrapping or being cut off.
                        Text(
                            app.name,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, softWrap = false,
                            modifier = Modifier.fillMaxWidth().basicMarquee(
                                iterations = Int.MAX_VALUE, initialDelayMillis = 1500, repeatDelayMillis = 2000,
                                spacing = androidx.compose.foundation.MarqueeSpacing(32.dp), velocity = 40.dp,
                            ),
                        )
                        Text(
                            app.repo.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            when (status) {
                                AppStatus.Update -> "Update available"
                                AppStatus.Installed -> "Installed · ${installed?.versionName}"
                                AppStatus.NotInstalled -> "Not installed"
                            },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = if (status == AppStatus.Update) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Tag(app.source.label, color = MaterialTheme.colorScheme.secondaryContainer, content = MaterialTheme.colorScheme.onSecondaryContainer)
                            app.latest?.let { Tag(it.version) }
                            if (app.latest?.prerelease == true) Tag("Pre-release")
                            if (app.includePreReleases) Tag("Tracks pre-releases", color = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }

            item(key = "actions") {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnimatedContent(state, Modifier.fillMaxWidth(), contentKey = { it?.javaClass }, label = "installStep") { s ->
                        when (s) {
                            is InstallState.Downloading -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val p = s.progress
                                if (p != null) LinearWavyProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                                else LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (p != null) "Downloading · ${(p * 100).toInt()}%" else "Downloading…",
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { actions.cancel(app.id) }) { Text("Cancel") }
                                }
                            }
                            InstallState.Installing -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                LoadingIndicator(Modifier.size(40.dp))
                                Text("Confirm on Android's screen", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                            else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (s is InstallState.Failed) Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val big = ButtonDefaults.MediumContainerHeight
                                    val canInstall = app.latestAsset != null
                                    when {
                                        status == AppStatus.Update && canInstall -> ActionButton(
                                            "Update to ${app.latest?.version}", ActionTone.Update, { actions.install(app) },
                                            Modifier.weight(1f), height = big,
                                        )
                                        status == AppStatus.NotInstalled && canInstall -> ActionButton(
                                            if (s is InstallState.Failed) "Try again" else "Install ${app.latest?.version}", if (s is InstallState.Failed) ActionTone.Retry else ActionTone.Install,
                                            { actions.install(app) }, Modifier.weight(1f), height = big,
                                            icon = if (s is InstallState.Failed) Symbols.Replay else Symbols.Download,
                                        )
                                        actions.canOpen(app.packageName) -> ActionButton(
                                            "Open", ActionTone.Update, { actions.open(app.packageName!!) },
                                            Modifier.weight(1f), height = big, icon = Symbols.OpenInNew,
                                        )
                                        else -> ActionButton(
                                            "Check again", ActionTone.Neutral, ::recheck,
                                            Modifier.weight(1f), height = big, icon = Symbols.Refresh,
                                        )
                                    }
                                    if (installed != null) ActionButton(
                                        "App info", ActionTone.Neutral, { actions.appInfo(app.packageName!!) },
                                        height = big, icon = Symbols.Info,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (app.error != null) item(key = "error") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp)
                        .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.large).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(Symbols.Error), null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text(app.error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
            }

            item(key = "about-h") { Header("About this version") }
            item(key = "about") {
                val rows = buildList {
                    add(Triple(Symbols.InstallMobile, "Installed", installed?.versionName ?: "Not installed"))
                    add(Triple(Symbols.NewReleases, "Latest", app.latest?.let { r -> r.version + (if (r.date > 0) " · ${ago(r.date)}" else "") } ?: "Not found yet"))
                    app.latestAsset?.let { a -> add(Triple(Symbols.Package, "File", a.name + if (a.size > 0) " · ${mb(a.size)}" else "")) }
                    add(Triple(Symbols.Schedule, "Last checked", ago(app.lastChecked)))
                }
                Column {
                    rows.forEachIndexed { i, (icon, label, value) ->
                        SegmentedListItem(
                            onClick = {},
                            shapes = ListItemDefaults.segmentedShapes(i, rows.size),
                            colors = groupedItemColors(),
                            leadingContent = { RoundIcon(icon) },
                            supportingContent = { Text(value, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        ) { Text(label) }
                        if (i < rows.lastIndex) Gap()
                    }
                }
            }

            val notes = app.latest?.notes.orEmpty()
            if (notes.isNotBlank()) {
                item(key = "notes-h") { Header("What's new in ${app.latest?.version}") }
                item(key = "notes") {
                    Column(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
                            .padding(16.dp).animateContentSize(),
                    ) {
                        MarkdownText(notes, maxLines = if (notesOpen) Int.MAX_VALUE else 8)
                        if (notes.lines().size > 8 || notes.length > 400) TextButton(onClick = { notesOpen = !notesOpen }) {
                            Text(if (notesOpen) "Show less" else "Show more")
                        }
                    }
                }
            }

            item(key = "opts-h") { Header("Tracking") }
            item(key = "opts") {
                Column {
                    SegmentedListItem(
                        onClick = { hextane.store.edit(app.id) { it.copy(options = it.options + ("includePreReleases" to (!it.includePreReleases).toString())) }; recheck() },
                        shapes = ListItemDefaults.segmentedShapes(0, 3), colors = groupedItemColors(),
                        leadingContent = { RoundIcon(Symbols.Science, tertiary = true) },
                        supportingContent = { Text("Offer beta, rc and other pre-release builds as updates") },
                        trailingContent = {
                            dev.hextane.app.ui.components.HexSwitch(app.includePreReleases, onChange = { on ->
                                hextane.store.edit(app.id) { it.copy(options = it.options + ("includePreReleases" to on.toString())) }; recheck()
                            })
                        },
                    ) { Text("Include pre-releases") }
                    Gap()
                    SegmentedListItem(
                        onClick = { hextane.store.edit(app.id) { it.copy(options = it.options + ("trackOnly" to (!it.flag("trackOnly")).toString())) } },
                        shapes = ListItemDefaults.segmentedShapes(1, 3), colors = groupedItemColors(),
                        leadingContent = { RoundIcon(Symbols.Notifications) },
                        supportingContent = { Text("Show new releases without offering to install them") },
                        trailingContent = {
                            dev.hextane.app.ui.components.HexSwitch(app.flag("trackOnly"), onChange = { on ->
                                hextane.store.edit(app.id) { it.copy(options = it.options + ("trackOnly" to on.toString())) }
                            })
                        },
                    ) { Text("Track only") }
                    Gap()
                    SegmentedListItem(
                        onClick = { linking = true },
                        shapes = ListItemDefaults.segmentedShapes(2, 3), colors = groupedItemColors(),
                        leadingContent = { RoundIcon(Symbols.Link) },
                        supportingContent = {
                            Text(app.packageName?.let { "$it · tap to change" } ?: "Already installed from elsewhere? Pick it here")
                        },
                    ) { Text("Installed app") }
                }
            }

            if (app.releases.isNotEmpty()) {
                item(key = "rel-h") { Header("Releases") }
                itemsIndexed(app.releases, key = { _, r -> "rel-" + r.tag + r.date }) { i, r ->
                    val asset = remember(r, app.options) { ReleasePicker.pickApk(r.assets, app.options) }
                    val current = r.tag == app.installedTag && installed != null
                    Column {
                        SegmentedListItem(
                            onClick = { actions.openUrl(r.pageUrl.ifBlank { app.url }) },
                            shapes = ListItemDefaults.segmentedShapes(i, app.releases.size), colors = groupedItemColors(),
                            supportingContent = {
                                Text(
                                    listOfNotNull(
                                        r.date.takeIf { it > 0 }?.let { ago(it) },
                                        asset?.let { a -> a.name + if (a.size > 0) " · ${mb(a.size)}" else "" } ?: "No APK for this phone",
                                    ).joinToString(" · "),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingContent = {
                                if (asset != null && state == null) FilledTonalIconButton(
                                    onClick = { actions.install(app, r, asset) },
                                    shapes = IconButtonDefaults.shapes(),
                                ) { Icon(painterResource(Symbols.InstallMobile), "Install ${r.version}") }
                            },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(r.title.ifBlank { r.tag }, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (r.prerelease) Tag("Pre")
                                if (current) Tag("Installed", color = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        if (i < app.releases.lastIndex) Gap()
                    }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }

    if (linking) LinkAppSheet(
        current = app.packageName,
        onDismiss = { linking = false },
        onPick = { pkg -> linking = false; hextane.store.link(app.id, pkg) },
    )
    if (confirmRemove) RemoveSheet(
        name = app.name,
        onDismiss = { confirmRemove = false },
        onConfirm = { confirmRemove = false; hextane.store.remove(app.id); onClose() },
    )
}

@Composable
private fun BtnLabel(icon: Int, text: String) {
    Icon(painterResource(icon), null, Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)))
    Spacer(Modifier.width(8.dp))
    Text(text, style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight), maxLines = 1, overflow = TextOverflow.Ellipsis)
}
