package dev.hextane.app.ui.add

import dev.hextane.app.ui.components.Symbols
import androidx.compose.ui.res.painterResource
import dev.hextane.app.ui.components.pageColor
import dev.hextane.app.ui.components.groupedItemColors
import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.hextane.app.data.ReleasePicker
import dev.hextane.app.data.Sources
import dev.hextane.app.hextane
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LoadingIndicator
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import dev.hextane.app.ui.components.RoundIcon
import dev.hextane.app.ui.components.mb
import kotlinx.coroutines.delay
import dev.hextane.app.data.OptionSpec
import dev.hextane.app.data.SourceDetector
import dev.hextane.app.data.SourceOptions
import dev.hextane.app.data.SourceType
import dev.hextane.app.ui.components.LetterIcon
import dev.hextane.app.ui.components.SectionHeader
import dev.hextane.app.ui.components.pageTopBarColors
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.TextFieldLineLimits

@Composable
fun AddAppScreen(
    onClose: () -> Unit,
    initialUrl: String = "",
    onAdded: (message: String, appId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val hextane = LocalContext.current.hextane
    val store = hextane.store

    val urlState = rememberTextFieldState(SourceDetector.detect(initialUrl)?.url ?: initialUrl)
    val focus = remember { FocusRequester() }
    // Empty: put the cursor in the link field right away.
    LaunchedEffect(Unit) { if (initialUrl.isBlank()) runCatching { focus.requestFocus() } }
    val nameState = rememberTextFieldState()
    val url = urlState.text.toString()
    val name = nameState.text.toString().trim()
    var sourceOverride by rememberSaveable { mutableStateOf<SourceType?>(null) }
    // Per-source values are kept apart ("GitHub.token"), so switching source keeps what you typed.
    val values = remember { mutableStateMapOf<String, String>() }

    val detected = remember(url) { SourceDetector.detect(url) }
    LaunchedEffect(detected?.type) { sourceOverride = null }
    val source = sourceOverride ?: detected?.type
    val alreadyAdded = detected != null && store.contains(detected.url)

    fun key(spec: OptionSpec, perSource: Boolean) =
        if (perSource && source != null) "${source.name}.${spec.key}" else spec.key

    fun valueOf(spec: OptionSpec, perSource: Boolean) = values[key(spec, perSource)]
        ?: if (spec.key == "includePreReleases") hextane.settings.value.defaultPreReleases.toString() else spec.defaultValue

    val sourceSpecs = source?.let { SourceOptions.forSource(it) }.orEmpty()
    val canAdd = detected != null && source != null && !alreadyAdded

    // Look the link up while the user fills in the rest: proof it works before adding it.
    val preReleases = sourceSpecs.firstOrNull { it.key == "includePreReleases" }?.let { valueOf(it, true) }
    var lookup by remember { mutableStateOf<Lookup>(Lookup.Idle) }
    LaunchedEffect(detected?.url, source, preReleases) {
        val d = detected ?: run { lookup = Lookup.Idle; return@LaunchedEffect }
        val type = source ?: return@LaunchedEffect
        delay(400)
        lookup = Lookup.Loading
        val opts = SourceOptions.defaultsFor(type) + sourceSpecs.associate { it.key to valueOf(it, true) }
        lookup = runCatching { Sources.releases(type, d.url, d.id, opts) }.fold(
            onSuccess = { rel ->
                val pick = ReleasePicker.pick(rel, opts)
                when {
                    rel.isEmpty() -> Lookup.Failed("No releases published yet. You can still add it and check later.")
                    pick == null -> Lookup.Failed("${rel.size} releases, but none with an APK for this phone. Try including pre-releases or changing the filters.")
                    else -> Lookup.Found(pick.release.version, pick.asset.name, pick.asset.size, pick.release.prerelease, rel.size)
                }
            },
            onFailure = { Lookup.Failed(it.message ?: "Couldn't reach the source") },
        )
    }

    fun addApp() {
        val target = detected ?: return
        val type = source ?: return
        val options = sourceSpecs.associate { it.key to valueOf(it, true) } +
            SourceOptions.common.flatMap { it.options }.associate { it.key to valueOf(it, false) }
        val appName = name.ifBlank { target.suggestedName }
        val added = store.add(target.copy(type = type), appName, options) ?: return
        hextane.appScope.launch { store.check(added.id) }
        onAdded("$appName added", added.id)
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("Add app") },
                navigationIcon = {
                    IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                        Icon(painterResource(Symbols.Close), contentDescription = "Close")
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = pageTopBarColors(),
            )
        },
        bottomBar = {
            if (detected != null) {
                Surface(color = pageColor()) {
                    BigActionButton(
                        text = when {
                            alreadyAdded -> "Already added"
                            else -> "Add app"
                        },
                        enabled = canAdd,
                        onClick = ::addApp,
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item(key = "url") {
                OutlinedTextField(
                    state = urlState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .padding(top = 8.dp, bottom = 8.dp),
                    label = { Text("App source URL") },
                    placeholder = { Text("https://github.com/owner/repo") },
                    leadingIcon = { Icon(painterResource(Symbols.Link), contentDescription = null) },
                    trailingIcon = {
                        if (url.isEmpty()) {
                            IconButton(onClick = {
                                scope.launch {
                                    val clip = clipboard.getClipEntry()?.clipData
                                    val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text
                                    if (!text.isNullOrBlank()) urlState.setTextAndPlaceCursorAtEnd(text.toString().trim())
                                }
                            }) {
                                Icon(painterResource(Symbols.ContentPaste), contentDescription = "Paste")
                            }
                        } else {
                            IconButton(onClick = { urlState.clearText() }) {
                                Icon(painterResource(Symbols.Close), contentDescription = "Clear")
                            }
                        }
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    isError = alreadyAdded,
                    supportingText = {
                        Text(
                            when {
                                alreadyAdded -> "This app is already in your list"
                                url.isNotBlank() && detected == null -> "Not a link we recognise yet"
                                else -> "Public GitHub, GitLab, Codeberg, Forgejo, Bitbucket, F-Droid or IzzyOnDroid link, or any page with APK links"
                            },
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                )
            }

            if (detected != null && source != null) {
                item(key = "detected") {
                    SegmentedListItem(
                        onClick = { },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = groupedItemColors(),
                        leadingContent = { LetterIcon(id = detected.url.lowercase(), name = name.ifBlank { detected.suggestedName }) },
                        supportingContent = { Text("${source.label} · ${detected.id}") },
                    ) { Text(name.ifBlank { detected.suggestedName }) }
                }
                item(key = "lookup") { LookupCard(lookup) }
                item(key = "name") {
                    OutlinedTextField(
                        state = nameState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        label = { Text("App name") },
                        placeholder = { Text(detected.suggestedName) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                }

                item(key = "source-header") { SectionHeader("Source type") }
                item(key = "source-group") {
                    SourceTypeGroup(selected = source, onSelect = { sourceOverride = it })
                }

                optionGroup(
                    title = "${source.label} options",
                    keyPrefix = source.name,
                    specs = sourceSpecs,
                    value = { valueOf(it, true) },
                    onChange = { spec, v -> values[key(spec, true)] = v },
                )
                SourceOptions.common.forEach { group ->
                    optionGroup(
                        title = group.title,
                        keyPrefix = "common",
                        specs = group.options,
                        value = { valueOf(it, false) },
                        onChange = { spec, v -> values[key(spec, false)] = v },
                    )
                }
            }
        }
    }
}

private fun LazyListScope.optionGroup(
    title: String,
    keyPrefix: String,
    specs: List<OptionSpec>,
    value: (OptionSpec) -> String,
    onChange: (OptionSpec, String) -> Unit,
) {
    if (specs.isEmpty()) return
    item(key = "header-$keyPrefix-$title") { SectionHeader(title, Modifier.animateItem()) }
    itemsIndexed(specs, key = { _, spec -> "$keyPrefix.${spec.key}" }) { index, spec ->
        OptionRow(
            spec = spec,
            value = value(spec),
            onValueChange = { onChange(spec, it) },
            index = index,
            count = specs.size,
            modifier = Modifier.animateItem(),
        )
    }
}

/**
 * Material 3 Expressive connected button group for the source type, wrapped onto rows of
 * three so every label fits. Exactly one source is selected, since an app has one origin.
 */
@Composable
private fun SourceTypeGroup(selected: SourceType, onSelect: (SourceType) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        SourceType.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                row.forEachIndexed { index, type ->
                    val checked = type == selected
                    ToggleButton(
                        checked = checked,
                        onCheckedChange = { onSelect(type) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { role = Role.RadioButton },
                        shapes = when {
                            row.size == 1 -> ToggleButtonDefaults.shapesFor(ButtonDefaults.MinHeight)
                            index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            index == row.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    ) {
                        Text(type.label, maxLines = 1)
                    }
                }
            }
        }
    }
}

private sealed interface Lookup {
    data object Idle : Lookup
    data object Loading : Lookup
    data class Found(val version: String, val file: String, val size: Long, val pre: Boolean, val count: Int) : Lookup
    data class Failed(val message: String) : Lookup
}

@Composable
private fun LookupCard(lookup: Lookup) {
    val c = MaterialTheme.colorScheme
    when (lookup) {
        Lookup.Idle -> Unit
        Lookup.Loading -> SegmentedListItem(
            onClick = {}, shapes = ListItemDefaults.segmentedShapes(0, 1), colors = groupedItemColors(),
            leadingContent = { Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(36.dp)) } },
            supportingContent = { Text("Reading the releases") },
            modifier = Modifier.padding(top = 8.dp),
        ) { Text("Looking it up…") }
        is Lookup.Found -> SegmentedListItem(
            onClick = {}, shapes = ListItemDefaults.segmentedShapes(0, 1),
            colors = groupedItemColors(),
            leadingContent = { Icon(painterResource(Symbols.CheckCircleFill), null, tint = c.primary, modifier = Modifier.size(40.dp)) },
            supportingContent = {
                Text(listOfNotNull(lookup.file, lookup.size.takeIf { it > 0 }?.let { mb(it) }, "${lookup.count} releases").joinToString(" · "))
            },
            modifier = Modifier.padding(top = 8.dp),
        ) { Text("Found ${lookup.version}" + if (lookup.pre) " (pre-release)" else "") }
        is Lookup.Failed -> SegmentedListItem(
            onClick = {}, shapes = ListItemDefaults.segmentedShapes(0, 1),
            colors = ListItemDefaults.segmentedColors(
                containerColor = c.errorContainer,
                contentColor = c.onErrorContainer,
                supportingContentColor = c.onErrorContainer,
            ),
            leadingContent = { RoundIcon(Symbols.Error, tertiary = true) },
            supportingContent = { Text(lookup.message) },
            modifier = Modifier.padding(top = 8.dp),
        ) { Text("Heads up") }
    }
}
