package dev.hextane.app.ui.add

import dev.hextane.app.ui.components.Symbols
import androidx.compose.ui.res.painterResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hextane.app.hextane
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.ListItemColors
import dev.hextane.app.data.GitHubApi
import dev.hextane.app.data.RepoResult
import dev.hextane.app.data.SourceDetector
import dev.hextane.app.data.SourceOptions
import dev.hextane.app.ui.components.LetterIcon
import dev.hextane.app.ui.components.SectionHeader
import dev.hextane.app.ui.components.groupedItemColors
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.pageTopBarColors
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.material3.toShape

private sealed interface LoadState {
    data object Idle : LoadState
    data object Loading : LoadState
    data class Done(val repos: List<RepoResult>) : LoadState
    data class Failed(val message: String) : LoadState
}

/** Search GitHub for apps by name; picking one opens the Add app page with its link filled in. */
@Composable
fun SearchSourcesScreen(
    onClose: () -> Unit,
    onPick: (url: String) -> Unit,
) {
    val query = rememberTextFieldState()
    var state by remember { mutableStateOf<LoadState>(LoadState.Idle) }
    val scope = rememberCoroutineScope()

    fun search() {
        val text = query.text.toString().trim()
        if (text.isEmpty()) return
        state = LoadState.Loading
        scope.launch {
            state = runCatching { GitHubApi.searchRepositories(text) }
                .fold({ LoadState.Done(it) }, { LoadState.Failed(it.message ?: "Search failed") })
        }
    }

    PickerScaffold(title = "Search sources", onClose = onClose) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item(key = "query") {
                OutlinedTextField(
                    state = query,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    label = { Text("App name") },
                    placeholder = { Text("e.g. weather, podcast, notes") },
                    leadingIcon = { Icon(painterResource(Symbols.Search), contentDescription = null) },
                    supportingText = { Text("Searches public GitHub repositories") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { search() },
                )
            }
            results(state, emptyText = "No apps found") { index, count, repo ->
                SegmentedListItem(
                    onClick = { onPick(repo.url) },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
                    colors = groupedItemColors(),
                    leadingContent = { LetterIcon(id = repo.url.lowercase(), name = repo.name) },
                    supportingContent = { RepoSupporting(repo) },
                ) { Text(repo.fullName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

/** Load a user's starred repos and add the chosen ones with default options. */
@Composable
fun GitHubStarsScreen(
    onClose: () -> Unit,
    onImported: (message: String) -> Unit,
) {
    val user = rememberTextFieldState()
    var state by remember { mutableStateOf<LoadState>(LoadState.Idle) }
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    val scope = rememberCoroutineScope()
    val hextane = LocalContext.current.hextane

    fun load() {
        val name = user.text.toString().trim()
        if (name.isEmpty()) return
        state = LoadState.Loading
        selected.clear()
        scope.launch {
            state = runCatching { GitHubApi.starredBy(name) }
                .fold({ LoadState.Done(it) }, { LoadState.Failed(it.message ?: "Could not load stars") })
        }
    }

    val chosen = (state as? LoadState.Done)?.repos.orEmpty()
        .filter { selected[it.url] == true && !hextane.store.contains(it.url) }

    PickerScaffold(
        title = "GitHub stars",
        onClose = onClose,
        bottomAction = if (chosen.isNotEmpty()) {
            {
                BigActionButton(text = if (chosen.size == 1) "Import 1 app" else "Import ${chosen.size} apps") {
                    var added = 0
                    val pre = hextane.settings.value.defaultPreReleases
                    chosen.forEach { repo ->
                        val detected = SourceDetector.detect(repo.url) ?: return@forEach
                        if (hextane.store.add(detected, detected.suggestedName, SourceOptions.defaultsFor(detected.type, pre)) != null) added++
                    }
                    hextane.appScope.launch { hextane.store.checkAll() }
                    onImported(if (added == 1) "1 app imported" else "$added apps imported")
                }
            }
        } else {
            null
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item(key = "user") {
                OutlinedTextField(
                    state = user,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    label = { Text("GitHub username") },
                    leadingIcon = { Icon(painterResource(Symbols.Person), contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = ::load) { Icon(painterResource(Symbols.Search), contentDescription = "Load stars") }
                    },
                    supportingText = { Text("Only public stars are listed. Pick the ones that ship APKs.") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Search),
                    onKeyboardAction = { load() },
                )
            }
            results(state, emptyText = "No public stars") { index, count, repo ->
                val added = hextane.store.contains(repo.url)
                val checked = selected[repo.url] == true
                SegmentedListItem(
                    onClick = { selected[repo.url] = !checked },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
                    colors = selectedColors(checked),
                    enabled = !added,
                    leadingContent = { PickIcon(repo, checked) },
                    supportingContent = {
                        if (added) Text("Already added") else RepoSupporting(repo)
                    },
                ) { Text(repo.fullName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

@Composable
private fun RepoSupporting(repo: RepoResult) {
    Text(
        text = listOfNotNull("★ ${repo.stars}", repo.description).joinToString(" · "),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun LazyListScope.results(
    state: LoadState,
    emptyText: String,
    row: @Composable (index: Int, count: Int, repo: RepoResult) -> Unit,
) {
    when (state) {
        LoadState.Idle -> Unit
        LoadState.Loading -> item(key = "loading") {
            Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                LoadingIndicator(modifier = Modifier.size(64.dp))
            }
        }
        is LoadState.Failed -> item(key = "error") {
            Text(
                state.message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
            )
        }
        is LoadState.Done -> {
            if (state.repos.isEmpty()) {
                item(key = "empty") {
                    Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp))
                }
            } else {
                item(key = "results-header") { SectionHeader("${state.repos.size} results") }
                itemsIndexed(state.repos, key = { _, repo -> repo.url }) { index, repo ->
                    row(index, state.repos.size, repo)
                }
            }
        }
    }
}

@Composable
private fun PickerScaffold(
    title: String,
    onClose: () -> Unit,
    bottomAction: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    BackHandler(onBack = onClose)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                        Icon(painterResource(Symbols.ArrowBack), contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = pageTopBarColors(),
            )
        },
        bottomBar = { bottomAction?.let { Surface(color = pageColor()) { it() } } },
    ) { inner ->
        content(
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = inner.calculateTopPadding(),
                bottom = inner.calculateBottomPadding() + 24.dp,
            ),
        )
    }
}

/** The large, primary call to action at the bottom of the add flow. */
@Composable
fun BigActionButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val height = ButtonDefaults.MediumContainerHeight
    Button(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapesFor(height),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 4.dp),
        contentPadding = ButtonDefaults.contentPaddingFor(height),
    ) {
        Icon(
            painterResource(Symbols.Add),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
        )
        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        Text(text, style = ButtonDefaults.textStyleFor(height))
    }
}

/** Picked rows fill with the secondary container; no checkboxes. */
@Composable
private fun selectedColors(checked: Boolean): ListItemColors {
    val c = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (checked) c.secondaryContainer else c.surfaceContainerHigh, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "pickBg")
    val fg by animateColorAsState(if (checked) c.onSecondaryContainer else c.onSurface, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "pickFg")
    val sub by animateColorAsState(if (checked) c.onSecondaryContainer else c.onSurfaceVariant, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "pickSub")
    return ListItemDefaults.segmentedColors(containerColor = bg, contentColor = fg, supportingContentColor = sub)
}

/** The repo's letter icon; picked, it turns into a check on a cookie shape. */
@Composable
private fun PickIcon(repo: RepoResult, checked: Boolean) {
    androidx.compose.animation.AnimatedContent(checked, label = "pick") { on ->
        if (on) Box(
            Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(Symbols.Check), "Selected", tint = MaterialTheme.colorScheme.onPrimary) }
        else LetterIcon(id = repo.url.lowercase(), name = repo.name)
    }
}
