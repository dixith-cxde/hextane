package dev.hextane.app.ui

import androidx.annotation.DrawableRes
import dev.hextane.app.ui.components.Symbols
import androidx.compose.ui.res.painterResource
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import dev.hextane.app.ui.add.SearchSourcesScreen
import dev.hextane.app.ui.add.ImportUrlListSheet
import dev.hextane.app.ui.add.GitHubStarsScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import dev.hextane.app.data.AppStore
import dev.hextane.app.ui.add.AddAppScreen
import dev.hextane.app.ui.apps.AppsScreen
import dev.hextane.app.ui.settings.SettingsScreen
import dev.hextane.app.ui.updates.UpdatesScreen
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class Destination(
    val label: String,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    Apps("Apps", Symbols.Apps, Symbols.AppsFill),
    Updates("Updates", Symbols.Download, Symbols.DownloadFill),
    Settings("Settings", Symbols.Settings, Symbols.SettingsFill),
}

/** Room the floating toolbar takes at the bottom, so lists can scroll clear of it. */
private val ToolbarClearance = 112.dp

/** Selected tab is wide enough for icon + label; the others are icon-only. */
private val SelectedTabWidth = 128.dp
private val TabWidth = 56.dp

/** 48dp tall inside the 64dp toolbar leaves the same 8dp gap on every side, so the
 *  selected pill sits concentric with the toolbar edge. */
private val TabHeight = 48.dp
private val TabShapes = ToggleButtonShapes(
    shape = CircleShape,
    pressedShape = CircleShape,
    checkedShape = CircleShape,
)

private enum class AddFlow { Url, Search, Stars }

/** Space [FloatingActionButtonMenu] keeps around its toggle button. */
private val MenuInset = 16.dp

/** Gap between the floating toolbar and the FAB (matches the toolbar-with-FAB spec). */
private val ToolbarToFabGap = 8.dp
private val ToolbarBottomSpace = 16.dp
private val ToolbarHeight = 64.dp
private val FabSize = 56.dp
/** Gap the FAB menu leaves between its items and the FAB, on top of its own spacing. */
private val MenuItemsGap = 8.dp

@Composable
fun AppRoot(
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val apps = AppStore.apps
    val updateCount = apps.count { it.hasUpdate }
    val destinations = Destination.entries
    val pagerState = rememberPagerState { destinations.size }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pageSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val toolbarScroll = FloatingToolbarDefaults.exitAlwaysScrollBehavior(
        exitDirection = FloatingToolbarExitDirection.Bottom,
    )
    val bottomPadding =
        ToolbarClearance + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val snackbarHostState = remember { SnackbarHostState() }

    var addFlow by rememberSaveable { mutableStateOf<AddFlow?>(null) }
    var pendingUrl by rememberSaveable { mutableStateOf("") }
    var showUrlList by rememberSaveable { mutableStateOf(false) }

    // The FAB is the menu's own toggle button: it morphs + to x in place, no second button.
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var rootWidth by remember { mutableIntStateOf(0) }
    var toolbarWidth by remember { mutableIntStateOf(0) }

    fun goTo(index: Int) {
        scope.launch { pagerState.animateScrollToPage(index, animationSpec = pageSpec) }
    }

    fun finishAdd(message: String) {
        addFlow = null
        pendingUrl = ""
        showUrlList = false
        goTo(0)
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun openFromMenu(action: () -> Unit) {
        menuOpen = false
        action()
    }

    BackHandler(enabled = pagerState.currentPage != 0 && addFlow == null && !menuOpen) { goTo(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootWidth = it.width }
            .nestedScroll(toolbarScroll),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { destinations[it].name },
        ) { page ->
            when (destinations[page]) {
                Destination.Apps -> AppsScreen(
                    apps = apps,
                    bottomPadding = bottomPadding,
                    onOpenSettings = { goTo(destinations.indexOf(Destination.Settings)) },
                )
                Destination.Updates -> UpdatesScreen(apps = apps, bottomPadding = bottomPadding)
                Destination.Settings -> SettingsScreen(
                    dynamicColor = dynamicColor,
                    onDynamicColorChange = onDynamicColorChange,
                    bottomPadding = bottomPadding,
                )
            }
        }

        // Toolbar and FAB are placed side by side as one centred unit. They are separate
        // layouts so the FAB menu can grow upward and sideways without moving the toolbar.
        val sideSpace = with(density) {
            ((rootWidth - toolbarWidth).toDp() - ToolbarToFabGap - FabSize) / 2
        }.coerceAtLeast(0.dp)

        // The toolbar slides away on scroll; the FAB stays and grows a little.
        val hiddenFraction by remember {
            derivedStateOf {
                val limit = toolbarScroll.state.offsetLimit
                if (limit == 0f) 0f else (toolbarScroll.state.offset / limit).coerceIn(0f, 1f)
            }
        }
        HorizontalFloatingToolbar(
            expanded = true,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = sideSpace)
                // Bottom spacing lives on the toolbar itself so exit-on-scroll moves it fully off screen.
                .navigationBarsPadding()
                .padding(bottom = ToolbarBottomSpace)
                .alpha(if (toolbarWidth == 0) 0f else 1f)
                .onSizeChanged { toolbarWidth = it.width },
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            scrollBehavior = toolbarScroll,
        ) {
            destinations.forEachIndexed { index, destination ->
                NavTab(
                    destination = destination,
                    index = index,
                    pagerState = pagerState,
                    badgeCount = if (destination == Destination.Updates) updateCount else 0,
                    onClick = { goTo(index) },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp),
        )

        BackHandler(enabled = menuOpen) { menuOpen = false }
        val scrimAlpha by animateFloatAsState(
            targetValue = if (menuOpen) 0.5f else 0f,
            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        )
        if (scrimAlpha > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha))
                    .clickable(interactionSource = null, indication = null) { menuOpen = false },
            )
        }

        FloatingActionButtonMenu(
            expanded = menuOpen,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                // The menu keeps a 16dp inset around its button; offset it so the FAB lines up
                // with the toolbar (centred on its 64dp height).
                .padding(
                    end = (sideSpace - MenuInset).coerceAtLeast(0.dp),
                    bottom = (ToolbarBottomSpace + (ToolbarHeight - FabSize) / 2 - MenuInset).coerceAtLeast(0.dp),
                ),
            button = {
                // Extra room between the menu items and the FAB.
                Box(Modifier.padding(top = MenuItemsGap)) {
                    ToggleFloatingActionButton(
                        checked = menuOpen,
                        onCheckedChange = { menuOpen = it },
                        modifier = Modifier.graphicsLayer {
                            val scale = 1f + 0.12f * hiddenFraction
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(1f, 1f)
                        },
                        containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                            initialColor = MaterialTheme.colorScheme.primary,
                            finalColor = MaterialTheme.colorScheme.primary,
                        ),
                        containerSize = ToggleFloatingActionButtonDefaults.containerSize(initialSize = FabSize),
                    ) {
                        val icon by remember {
                            derivedStateOf { if (checkedProgress > 0.5f) Symbols.Close else Symbols.Add }
                        }
                        Icon(
                            painterResource(icon),
                            contentDescription = if (menuOpen) "Close menu" else "Add app",
                            modifier = with(ToggleFloatingActionButtonDefaults) {
                                Modifier.animateIcon(
                                    checkedProgress = { checkedProgress },
                                    color = iconColor(
                                        initialColor = MaterialTheme.colorScheme.onPrimary,
                                        finalColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                )
                            },
                        )
                    }
                }
            },
        ) {
            FloatingActionButtonMenuItem(
                onClick = { openFromMenu { addFlow = AddFlow.Url } },
                icon = { Icon(painterResource(Symbols.Link), contentDescription = null) },
                text = { Text("Add from URL") },
            )
            FloatingActionButtonMenuItem(
                onClick = { openFromMenu { addFlow = AddFlow.Search } },
                icon = { Icon(painterResource(Symbols.Search), contentDescription = null) },
                text = { Text("Search sources") },
            )
            FloatingActionButtonMenuItem(
                onClick = { openFromMenu { showUrlList = true } },
                icon = { Icon(painterResource(Symbols.UploadFile), contentDescription = null) },
                text = { Text("Import from URL list") },
            )
            FloatingActionButtonMenuItem(
                onClick = { openFromMenu { addFlow = AddFlow.Stars } },
                icon = { Icon(painterResource(Symbols.Star), contentDescription = null) },
                text = { Text("Import GitHub stars") },
            )
        }

        val slideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = addFlow,
            transitionSpec = {
                (slideInVertically(slideSpec) { it / 4 } + fadeIn(fadeSpec)) togetherWith
                    (slideOutVertically(slideSpec) { it / 4 } + fadeOut(fadeSpec))
            },
            label = "addFlow",
        ) { flow ->
            when (flow) {
                null -> Unit
                AddFlow.Url -> AddAppScreen(
                    initialUrl = pendingUrl,
                    onClose = {
                        addFlow = null
                        pendingUrl = ""
                    },
                    onAdded = ::finishAdd,
                )
                AddFlow.Search -> SearchSourcesScreen(
                    onClose = { addFlow = null },
                    onPick = { url ->
                        pendingUrl = url
                        addFlow = AddFlow.Url
                    },
                )
                AddFlow.Stars -> GitHubStarsScreen(
                    onClose = { addFlow = null },
                    onImported = ::finishAdd,
                )
            }
        }

        if (showUrlList) {
            ImportUrlListSheet(
                onDismiss = { showUrlList = false },
                onImported = { count -> finishAdd(if (count == 1) "1 app imported" else "$count apps imported") },
            )
        }
    }
}

/**
 * One tab in the floating toolbar. Its width follows the pager's scroll position, so the
 * tab growing and the tab shrinking always add up to the same total: the toolbar never
 * changes size and never drifts sideways while you swipe or tap.
 */
@Composable
private fun NavTab(
    destination: Destination,
    index: Int,
    pagerState: PagerState,
    badgeCount: Int,
    onClick: () -> Unit,
) {
    val emphasis by remember(pagerState, index) {
        derivedStateOf {
            val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
            (1f - abs(position - index)).coerceIn(0f, 1f)
        }
    }
    val selected = emphasis > 0.5f

    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        modifier = Modifier
            .width(lerp(TabWidth, SelectedTabWidth, emphasis))
            .height(TabHeight)
            .semantics {
                role = Role.Tab
                this.selected = selected
                contentDescription = destination.label
            },
        shapes = TabShapes,
        colors = ToggleButtonDefaults.colors(containerColor = Color.Transparent),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        val icon = if (selected) destination.selectedIcon else destination.icon
        if (badgeCount > 0 && !selected) {
            BadgedBox(badge = { Badge() }) { Icon(painterResource(icon), contentDescription = null) }
        } else {
            Icon(painterResource(icon), contentDescription = null)
        }
        Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing * emphasis))
        Text(
            text = destination.label,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.alpha(emphasis),
        )
    }
}
