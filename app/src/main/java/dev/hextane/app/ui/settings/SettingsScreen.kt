package dev.hextane.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.TransformResult
import androidx.graphics.shapes.circle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.hextane.app.data.AppSettings
import dev.hextane.app.data.Palette
import dev.hextane.app.data.Look
import dev.hextane.app.data.PaletteStyle
import dev.hextane.app.data.ThemeMode
import dev.hextane.app.hextane
import dev.hextane.app.install.canInstallApks
import dev.hextane.app.install.installPermissionIntent
import dev.hextane.app.ui.apps.rememberAppActions
import dev.hextane.app.ui.add.rememberExportBackup
import dev.hextane.app.ui.add.rememberImportFile
import dev.hextane.app.ui.components.ConnectedGroup
import dev.hextane.app.ui.components.Gap
import dev.hextane.app.ui.components.Header
import dev.hextane.app.ui.components.RoundIcon
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.groupedItemColors
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.pageTopBarColors
import dev.hextane.app.ui.theme.isDark
import dev.hextane.app.ui.theme.paletteSwatch
import dev.hextane.app.update.SelfUpdateState
import dev.hextane.app.update.SelfUpdater
import dev.hextane.app.update.release
import dev.hextane.app.work.UpdateWorker

@Composable
fun SettingsScreen(bottomPadding: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.hextane
    val s by app.settings.settings.collectAsStateWithLifecycle()
    val apps by app.store.apps.collectAsStateWithLifecycle()
    val self by app.selfUpdater.state.collectAsStateWithLifecycle()
    val actions = rememberAppActions()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val c = MaterialTheme.colorScheme
    fun set(change: (AppSettings) -> AppSettings) = app.settings.update(change)
    fun reschedule(next: AppSettings) = UpdateWorker.schedule(context, next.checkHours, next.wifiOnly)

    // Permissions change outside the app: re-read them whenever Settings comes back.
    var resumes by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { resumes++ } }
    val canInstall = remember(resumes) { context.canInstallApks() }
    val notifyAllowed = remember(resumes) {
        Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        resumes++
        if (ok) set { it.copy(notify = true) }
    }
    val installPerm = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resumes++ }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            LargeFlexibleTopAppBar(title = { Text("Settings") }, scrollBehavior = scrollBehavior, colors = pageTopBarColors())
        },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(top = inner.calculateTopPadding()).padding(horizontal = 16.dp).padding(bottom = bottomPadding),
        ) {
            // Keyed on the colors: list items animate their own container color, so after a Theme or
            // Look switch they would fade in late. Starting them fresh makes the whole page switch at once.
            androidx.compose.runtime.key(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.primary) {
            // ---------- Appearance
            // Dynamic color only exists on Android 12+; without it the group has one row fewer.
            val hasDynamic = Build.VERSION.SDK_INT >= 31
            val appearanceRows = if (hasDynamic) 4 else 3
            Header("Appearance", Modifier.padding(top = 0.dp))
            Column(
                Modifier.fillMaxWidth().background(c.surfaceContainerHigh, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 4.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Look", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                // Picking a look also picks its usual colors (Sketch: Paper; Classic: wallpaper
                // colors where available); either can still be changed below.
                ConnectedGroup(Look.entries, s.look, { it.label }) { l ->
                    if (l != s.look) set {
                        if (l == Look.Sketch) it.copy(look = l, palette = Palette.Paper, dynamicColor = false)
                        else it.copy(look = l, palette = Palette.Indigo, dynamicColor = hasDynamic)
                    }
                }
                Text(
                    if (s.look == Look.Sketch) "Hand-drawn icons and illustrations, warm paper colors, Inter"
                    else "Material Symbols, expressive shapes, Rubik",
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                )
                Text("Theme", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                ConnectedGroup(ThemeMode.entries, s.theme, { it.label }) { t -> set { it.copy(theme = t) } }
            }
            Gap()
            if (hasDynamic) {
                SegmentedListItem(
                    onClick = { set { it.copy(dynamicColor = !it.dynamicColor) } },
                    shapes = ListItemDefaults.segmentedShapes(1, appearanceRows), colors = groupedItemColors(),
                    leadingContent = { RoundIcon(Symbols.Wallpaper) },
                    supportingContent = { Text("Colors from your wallpaper") },
                    trailingContent = { CheckSwitch(s.dynamicColor) { on -> set { it.copy(dynamicColor = on) } } },
                ) { Text("Dynamic color") }
                Gap()
            }
            val dark = isDark(s)
            Column(
                Modifier.fillMaxWidth().background(c.surfaceContainerHigh, RoundedCornerShape(4.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    if (s.dynamicColor && Build.VERSION.SDK_INT >= 31) "Or pick a palette (turns dynamic color off)" else "Palette · ${s.palette.label}",
                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
                )
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 7,
                ) {
                    Palette.entries.forEach { p ->
                        PaletteSwatch(
                            palette = p, dark = dark, style = s.style,
                            selected = !(s.dynamicColor && Build.VERSION.SDK_INT >= 31) && s.palette == p,
                            dimmed = s.dynamicColor && Build.VERSION.SDK_INT >= 31,
                        ) { set { it.copy(palette = p, dynamicColor = false) } }
                    }
                }
                Text("Palette style", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                ConnectedGroup(
                    PaletteStyle.entries, s.style, { it.label },
                    enabled = !(s.dynamicColor && Build.VERSION.SDK_INT >= 31),
                ) { st -> set { it.copy(style = st) } }
            }
            Gap()
            SegmentedListItem(
                onClick = { set { it.copy(pureBlack = !it.pureBlack) } },
                shapes = ListItemDefaults.segmentedShapes(appearanceRows - 1, appearanceRows), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.DarkMode) },
                supportingContent = { Text("Black background in dark theme, easier on OLED screens") },
                trailingContent = { CheckSwitch(s.pureBlack) { on -> set { it.copy(pureBlack = on) } } },
            ) { Text("Pure black") }

            // ---------- Updates
            Header("Checking for updates")
            Column(
                Modifier.fillMaxWidth().background(c.surfaceContainerHigh, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 4.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Check in the background", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                ConnectedGroup(listOf(0, 6, 12, 24), s.checkHours, { if (it == 0) "Off" else if (it == 24) "Daily" else "${it}h" }) { h ->
                    set { it.copy(checkHours = h) }; reschedule(app.settings.value)
                }
            }
            Gap()
            SegmentedListItem(
                onClick = { set { it.copy(wifiOnly = !it.wifiOnly) }; reschedule(app.settings.value) },
                enabled = s.checkHours > 0,
                shapes = ListItemDefaults.segmentedShapes(1, 5), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Wifi) },
                supportingContent = { Text("Skip background checks on mobile data") },
                trailingContent = { CheckSwitch(s.wifiOnly, enabled = s.checkHours > 0) { on -> set { it.copy(wifiOnly = on) }; reschedule(app.settings.value) } },
            ) { Text("Wi-Fi only") }
            Gap()
            val notifyOn = s.notify && notifyAllowed
            fun toggleNotify(on: Boolean) {
                if (on && !notifyAllowed && Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                else set { it.copy(notify = on) }
            }
            SegmentedListItem(
                onClick = { toggleNotify(!notifyOn) },
                shapes = ListItemDefaults.segmentedShapes(2, 5), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Notifications) },
                supportingContent = { Text(if (s.notify && !notifyAllowed) "Blocked by Android · tap to allow" else "When a background check finds new releases") },
                trailingContent = { CheckSwitch(notifyOn) { toggleNotify(it) } },
            ) { Text("Notify about updates") }
            Gap()
            SegmentedListItem(
                onClick = { set { it.copy(autoInstall = !it.autoInstall) } },
                enabled = s.checkHours > 0,
                shapes = ListItemDefaults.segmentedShapes(3, 5), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Bolt, tertiary = true) },
                supportingContent = {
                    Text("Background checks download updates for apps Hextane installed; tap the notification to install")
                },
                trailingContent = {
                    CheckSwitch(s.autoInstall, enabled = s.checkHours > 0) { on -> set { it.copy(autoInstall = on) } }
                },
            ) { Text("Download updates automatically") }
            Gap()
            SegmentedListItem(
                onClick = { set { it.copy(defaultPreReleases = !it.defaultPreReleases) } },
                shapes = ListItemDefaults.segmentedShapes(4, 5), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Science, tertiary = true) },
                supportingContent = { Text("Newly added apps track beta and rc releases too") },
                trailingContent = { CheckSwitch(s.defaultPreReleases) { on -> set { it.copy(defaultPreReleases = on) } } },
            ) { Text("Pre-releases by default") }

            // ---------- Installing
            Header("Installing")
            SegmentedListItem(
                onClick = { if (!canInstall) installPerm.launch(context.installPermissionIntent()) },
                shapes = ListItemDefaults.segmentedShapes(0, 1), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.InstallMobile) },
                supportingContent = { Text(if (canInstall) "Allowed · Hextane can install APKs" else "Not allowed yet · tap to allow") },
                trailingContent = if (canInstall) {
                    { Icon(painterResource(Symbols.CheckCircleFill), null, tint = c.primary) }
                } else null,
            ) { Text("Install unknown apps") }

            // ---------- Import and export
            Header("Import and export")
            val importFile = rememberImportFile()
            val exportBackup = rememberExportBackup()
            SegmentedListItem(
                onClick = importFile,
                shapes = ListItemDefaults.segmentedShapes(0, 3), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.FileOpen, tertiary = true) },
                supportingContent = { Text("An Obtainium export (its Import/Export tab → Export), a Hextane backup or a list of links") },
            ) { Text("Import from Obtainium or a backup") }
            Gap()
            SegmentedListItem(
                onClick = exportBackup,
                enabled = apps.isNotEmpty(),
                shapes = ListItemDefaults.segmentedShapes(1, 3), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Save) },
                supportingContent = { Text("Saves your ${apps.size} apps with their settings to a file") },
            ) { Text("Back up to a file") }
            Gap()
            SegmentedListItem(
                onClick = { if (apps.isNotEmpty()) actions.share(app.store.exportText()) },
                enabled = apps.isNotEmpty(),
                shapes = ListItemDefaults.segmentedShapes(2, 3), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Share) },
                supportingContent = { Text("Send the links as plain text") },
            ) { Text("Share app list") }

            // ---------- Hextane itself
            Header("Hextane")
            SegmentedListItem(
                onClick = {
                    // An update already found: bring its drawer back. Otherwise ask GitHub now.
                    if (self.release != null) app.selfUpdater.dismissed.value = null
                    else app.selfUpdater.check(app.appScope)
                },
                shapes = ListItemDefaults.segmentedShapes(0, 4), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.RocketLaunch, tertiary = self.release != null) },
                supportingContent = {
                    Text(when (val u = self) {
                        is SelfUpdateState.Checking -> "Checking…"
                        is SelfUpdateState.Available -> "Hextane ${u.release.version} is ready · tap to update"
                        is SelfUpdateState.Downloading -> "Downloading ${u.release.version}" + (u.progress?.let { " · ${(it * 100).toInt()}%" } ?: "…")
                        is SelfUpdateState.Installing -> "Installing ${u.release.version}…"
                        is SelfUpdateState.Failed -> u.message
                        is SelfUpdateState.UpToDate -> "Version ${app.selfUpdater.currentVersion} · up to date"
                        SelfUpdateState.Idle -> "Version ${app.selfUpdater.currentVersion} · tap to check"
                    })
                },
            ) { Text("App updates") }
            Gap()
            SegmentedListItem(
                onClick = { set { it.copy(selfCheckOnOpen = !it.selfCheckOnOpen) } },
                shapes = ListItemDefaults.segmentedShapes(1, 4), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Bolt) },
                supportingContent = { Text("Look for a new Hextane each time it opens") },
                trailingContent = { CheckSwitch(s.selfCheckOnOpen) { on -> set { it.copy(selfCheckOnOpen = on) } } },
            ) { Text("Check on open") }
            Gap()
            SegmentedListItem(
                onClick = { set { it.copy(selfPreReleases = !it.selfPreReleases) }; app.selfUpdater.check(app.appScope) },
                shapes = ListItemDefaults.segmentedShapes(2, 4), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Science, tertiary = true) },
                supportingContent = { Text("Get Hextane betas before they're final") },
                trailingContent = { CheckSwitch(s.selfPreReleases) { on -> set { it.copy(selfPreReleases = on) }; app.selfUpdater.check(app.appScope) } },
            ) { Text("Hextane pre-releases") }
            Gap()
            SegmentedListItem(
                onClick = { actions.openUrl(SelfUpdater.REPO_URL) },
                shapes = ListItemDefaults.segmentedShapes(3, 4), colors = groupedItemColors(),
                leadingContent = { RoundIcon(Symbols.Code) },
                supportingContent = { Text("github.com/${SelfUpdater.REPO}") },
                trailingContent = { Icon(painterResource(Symbols.OpenInNew), null, tint = c.onSurfaceVariant) },
            ) { Text("Source code") }
            Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CheckSwitch(checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    dev.hextane.app.ui.components.HexSwitch(checked, enabled, onChange)

/** A 0..1 circle with as many points as the cookie, so the morph is smooth. */
private val Circle = RoundedPolygon.circle(numVertices = 9)
    .let { it.transformed { x, y -> TransformResult(x * 0.5f + 0.5f, y * 0.5f + 0.5f) } }

private class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress)
        path.transform(Matrix().apply { scale(size.width, size.height) })
        return Outline.Generic(path)
    }
}

/**
 * From Kairo: a palette's primary / secondary / tertiary in quadrants, clipped to a shape that
 * morphs circle -> Cookie9 when selected.
 */
@Composable
private fun PaletteSwatch(palette: Palette, dark: Boolean, style: PaletteStyle, selected: Boolean, dimmed: Boolean, onClick: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    val progress by animateFloatAsState(if (selected) 1f else 0f, motion.defaultSpatialSpec(), label = "swatchMorph")
    val alpha by animateFloatAsState(if (dimmed) 0.45f else 1f, motion.defaultEffectsSpec(), label = "swatchAlpha")
    val morph = remember { Morph(Circle, MaterialShapes.Cookie9Sided) }
    val (p, sc, t) = remember(palette, dark, style) { paletteSwatch(palette, dark, style) }
    Box(
        Modifier
            .size(40.dp)
            .clip(MorphShape(morph, progress))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${palette.label} palette"; this.selected = selected },
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f)) {
                Box(Modifier.weight(1f).fillMaxSize().background(p.copy(alpha = alpha)))
                Box(Modifier.weight(1f).fillMaxSize().background(sc.copy(alpha = alpha)))
            }
            Box(Modifier.weight(1f).fillMaxWidth().background(t.copy(alpha = alpha)))
        }
        AnimatedVisibility(selected, modifier = Modifier.align(Alignment.Center)) {
            Box(Modifier.size(22.dp).background(Color.Black.copy(alpha = 0.38f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(Symbols.Check), null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}
