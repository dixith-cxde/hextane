package dev.hextane.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hextane.app.MainActivity
import dev.hextane.app.data.AppStatus
import dev.hextane.app.data.status
import dev.hextane.app.hextane
import dev.hextane.app.ui.add.AddAppScreen
import dev.hextane.app.ui.add.GitHubStarsScreen
import dev.hextane.app.ui.add.ImportUrlListSheet
import dev.hextane.app.ui.add.SearchSourcesScreen
import dev.hextane.app.ui.add.LocalMessage
import dev.hextane.app.ui.add.rememberImportFile
import dev.hextane.app.ui.onboarding.OnboardingScreen
import androidx.compose.runtime.CompositionLocalProvider
import dev.hextane.app.ui.apps.AddShortcut
import dev.hextane.app.ui.apps.AppDetailScreen
import dev.hextane.app.ui.apps.AppsScreen
import dev.hextane.app.ui.settings.SettingsScreen
import dev.hextane.app.ui.update.SelfUpdatePrompt
import dev.hextane.app.ui.nav.FloatingNavBar
import dev.hextane.app.ui.nav.Tab
import dev.hextane.app.ui.components.Symbols
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import dev.hextane.app.ui.updates.UpdatesScreen
import kotlinx.coroutines.launch

/** Full-screen pages shown over the tabs, newest last. */
private sealed interface Overlay {
    data class Add(val url: String = "") : Overlay
    data object Search : Overlay
    data object Stars : Overlay
    data class Detail(val id: String) : Overlay
}

/** Room the floating nav takes at the bottom, so lists can scroll clear of it. */
private val NavClearance = 112.dp

@Composable
fun AppRoot(activity: MainActivity) {
    val context = LocalContext.current
    val hextane = context.hextane
    val apps by hextane.store.apps.collectAsStateWithLifecycle()
    val installed by hextane.store.installed.collectAsStateWithLifecycle()
    val updateCount = apps.count { it.status(installed[it.packageName]) == AppStatus.Update && !it.flag("trackOnly") }
    val scope = rememberCoroutineScope()
    val tabs = Tab.entries
    val pager = rememberPagerState { tabs.size }
    val pageSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val bottomPadding = NavClearance + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    fun goTo(tab: Tab) = scope.launch { pager.animateScrollToPage(tab.ordinal, animationSpec = pageSpec) }
    val snackbar = remember { SnackbarHostState() }

    var stack by remember { mutableStateOf(listOf<Overlay>()) }
    fun push(o: Overlay) { stack = stack + o }
    fun pop() { stack = stack.dropLast(1) }
    fun replaceTop(o: Overlay) { stack = stack.dropLast(1) + o }
    var showUrlList by rememberSaveable { mutableStateOf(false) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }

    val showMessage: (String) -> Unit = { msg -> scope.launch { snackbar.showSnackbar(msg) } }
    val importFile = rememberImportFile { msg -> stack = emptyList(); goTo(Tab.Apps); showMessage(msg) }

    // First launch (nothing tracked yet): one welcome page. Existing users skip it.
    val prefs = remember { context.getSharedPreferences("store", Context.MODE_PRIVATE) }
    var onboarded by remember { mutableStateOf(prefs.getBoolean("onboarded", false) || apps.isNotEmpty()) }
    val onboardedThisSession = remember { !onboarded }
    fun finishOnboarding() { onboarded = true; prefs.edit().putBoolean("onboarded", true).apply() }
    fun added(message: String) {
        stack = emptyList()
        showUrlList = false
        goTo(Tab.Apps)
        scope.launch { snackbar.showSnackbar(message) }
    }
    fun openAdd(shortcut: AddShortcut) {
        menuOpen = false
        when (shortcut) {
            AddShortcut.Url -> push(Overlay.Add())
            AddShortcut.Search -> push(Overlay.Search)
            AddShortcut.Stars -> push(Overlay.Stars)
            AddShortcut.List -> showUrlList = true
            AddShortcut.File -> importFile()
        }
    }

    // A link shared from another app opens the Add page; a notification opens Updates.
    val shared by activity.sharedUrl.collectAsStateWithLifecycle()
    LaunchedEffect(shared) { shared?.let { stack = listOf(Overlay.Add(it)); activity.sharedUrl.value = null } }
    val tab by activity.openTab.collectAsStateWithLifecycle()
    LaunchedEffect(tab) { if (tab == "updates") { stack = emptyList(); goTo(Tab.Updates); activity.openTab.value = null } }

    // Once there's something to watch, ask (once) for permission to notify about updates.
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(apps.isNotEmpty()) {
        if (apps.isEmpty() || Build.VERSION.SDK_INT < 33) return@LaunchedEffect
        val prefs = context.getSharedPreferences("store", Context.MODE_PRIVATE)
        if (prefs.getBoolean("askedNotify", false)) return@LaunchedEffect
        prefs.edit().putBoolean("askedNotify", true).apply()
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Scrolling down tucks the nav away and grows the +; scrolling up brings it back.
    val scrollWatch = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -6f) collapsed = true else if (consumed.y > 6f) collapsed = false
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(pager.currentPage) { collapsed = false; if (pager.currentPage != 0) searching = false }

    // Back: closes search, then returns to Apps. Pages (Add, Detail, pickers) handle their own
    // back and are composed later, so theirs wins.
    BackHandler(enabled = pager.currentPage != 0 && stack.isEmpty() && !menuOpen) { goTo(Tab.Apps) }
    BackHandler(enabled = searching && pager.currentPage == 0 && stack.isEmpty()) { searching = false }

    // Pages, overlays and onboarding sit in a plain Box: give them the page's content color,
    // or anything without its own Surface falls back to black text in dark mode.
    CompositionLocalProvider(LocalMessage provides showMessage, LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize().nestedScroll(scrollWatch),
            beyondViewportPageCount = 2, // all three tabs stay composed: jumps are instant
            key = { tabs[it].name },
        ) { page ->
            when (tabs[page]) {
                Tab.Apps -> AppsScreen(
                    bottomPadding = bottomPadding,
                    searching = searching,
                    onSearching = { searching = it },
                    onOpen = { push(Overlay.Detail(it.id)) },
                )
                Tab.Updates -> UpdatesScreen(
                    bottomPadding,
                    onOpen = { push(Overlay.Detail(it.id)) },
                    onShowSelfUpdate = { hextane.selfUpdater.dismissed.value = null },
                )
                Tab.Settings -> SettingsScreen(bottomPadding)
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp))

        // Scrim behind the open menu; tapping it closes the menu.
        BackHandler(enabled = menuOpen) { menuOpen = false }
        val scrim by animateFloatAsState(if (menuOpen) 0.45f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "scrim")
        if (scrim > 0f) Box(
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrim))
                .clickable(interactionSource = null, indication = null) { menuOpen = false },
        )

        FloatingNavBar(
            selected = tabs[pager.targetPage],
            onSelect = { goTo(it) },
            badges = mapOf(Tab.Updates to updateCount),
            menuOpen = menuOpen,
            onMenu = { menuOpen = it },
            collapsed = collapsed,
            showFab = true,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FloatingActionButtonMenuItem(
                onClick = { openAdd(AddShortcut.Url) },
                icon = { Icon(painterResource(Symbols.Link), null) },
                text = { Text("Add from link") },
            )
            FloatingActionButtonMenuItem(
                onClick = { openAdd(AddShortcut.Search) },
                icon = { Icon(painterResource(Symbols.Search), null) },
                text = { Text("Search GitHub") },
            )
            FloatingActionButtonMenuItem(
                onClick = { openAdd(AddShortcut.List) },
                icon = { Icon(painterResource(Symbols.UploadFile), null) },
                text = { Text("Import a list of links") },
            )
            FloatingActionButtonMenuItem(
                onClick = { openAdd(AddShortcut.Stars) },
                icon = { Icon(painterResource(Symbols.Star), null) },
                text = { Text("Import GitHub stars") },
            )
            FloatingActionButtonMenuItem(
                onClick = { openAdd(AddShortcut.File) },
                icon = { Icon(painterResource(Symbols.FileOpen), null) },
                text = { Text("Import from Obtainium") },
            )
        }

        val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = stack.lastOrNull(),
            transitionSpec = {
                (slideInVertically(slide) { it / 5 } + fadeIn(fade)) togetherWith (slideOutVertically(slide) { it / 5 } + fadeOut(fade))
            },
            contentKey = {
                when (it) {
                    null -> "none"
                    is Overlay.Add -> "add:" + it.url
                    is Overlay.Detail -> "detail:" + it.id
                    else -> it.javaClass.name
                }
            },
            label = "overlay",
        ) { o ->
            when (o) {
                null -> Unit
                is Overlay.Add -> AddAppScreen(
                    initialUrl = o.url,
                    onClose = ::pop,
                    onAdded = { message, id -> added(message); if (id != null) push(Overlay.Detail(id)) },
                )
                Overlay.Search -> SearchSourcesScreen(onClose = ::pop, onPick = { replaceTop(Overlay.Add(it)) })
                Overlay.Stars -> GitHubStarsScreen(onClose = ::pop, onImported = ::added)
                is Overlay.Detail -> AppDetailScreen(o.id, onClose = ::pop)
            }
        }


        if (showUrlList) ImportUrlListSheet(
            onDismiss = { showUrlList = false },
            onImported = { n -> added(if (n == 1) "1 app imported" else "$n apps imported") },
        )

        // Not on the very first launch: someone who just installed Hextane doesn't need an update
        // prompt over the welcome page or the import dialog. It shows from the next launch on.
        if (onboarded && !onboardedThisSession) SelfUpdatePrompt()

        androidx.compose.animation.AnimatedVisibility(
            visible = !onboarded,
            enter = fadeIn(fade),
            exit = fadeOut(fade) + slideOutVertically(slide) { it / 6 },
        ) {
            OnboardingScreen(
                onStart = ::finishOnboarding,
                onImportObtainium = { finishOnboarding(); importFile() },
            )
        }
    }
    }
}
