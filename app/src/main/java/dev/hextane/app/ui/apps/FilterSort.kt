package dev.hextane.app.ui.apps

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hextane.app.data.SourceType
import dev.hextane.app.ui.components.Header
import dev.hextane.app.ui.components.RoundIcon
import dev.hextane.app.ui.components.Symbols

private fun StatusFilter.icon() = when (this) {
    StatusFilter.All -> Symbols.GridView
    StatusFilter.Updates -> Symbols.Update
    StatusFilter.Installed -> Symbols.InstallMobile
    StatusFilter.NotInstalled -> Symbols.MobileOff
}

private fun SortOrder.icon() = when (this) {
    SortOrder.Name -> Symbols.SortByAlpha
    SortOrder.Added -> Symbols.History
    SortOrder.Released -> Symbols.NewReleases
    SortOrder.Status -> Symbols.Category
}

private fun SortOrder.hint() = when (this) {
    SortOrder.Name -> "A to Z, grouped by updates, installed and not installed"
    SortOrder.Added -> "Newest additions first"
    SortOrder.Released -> "Most recent release first"
    SortOrder.Status -> "Updates first, then installed, then the rest"
}

/**
 * Filter on the left, sort on the right: two halves of one connected M3 Expressive button group.
 * Each half shows its current choice; pressing springs it wider, and it fills in while it isn't
 * the default. Tapping opens a sheet of grouped cards to choose from.
 */
@Composable
fun FilterSortBar(
    filter: StatusFilter,
    source: SourceType?,
    sort: SortOrder,
    sources: List<SourceType>,
    onFilter: (StatusFilter, SourceType?) -> Unit,
    onSort: (SortOrder) -> Unit,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    val filterLabel = listOfNotNull(filter.label, source?.label).joinToString(" · ")
    ButtonGroup(
        overflowIndicator = {},
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        customItem(
            buttonGroupContent = {
                val interaction = remember { MutableInteractionSource() }
                HalfButton(
                    "Filter", filterLabel, Symbols.FilterList,
                    on = filter != StatusFilter.All || source != null,
                    leading = true, interaction = interaction,
                    modifier = Modifier.weight(1f).animateWidth(interaction),
                ) { sheet = "filter" }
            },
            menuContent = {},
        )
        customItem(
            buttonGroupContent = {
                val interaction = remember { MutableInteractionSource() }
                HalfButton(
                    "Sort", sort.label, Symbols.SwapVert,
                    on = sort != SortOrder.Name,
                    leading = false, interaction = interaction,
                    modifier = Modifier.weight(1f).animateWidth(interaction),
                ) { sheet = "sort" }
            },
            menuContent = {},
        )
    }

    when (sheet) {
        "filter" -> ChoiceSheet(onDismiss = { sheet = null }) {
            Header("Show", Modifier.padding(top = 0.dp))
            CardGroup(
                StatusFilter.entries, selected = { it == filter }, title = { it.label }, icon = { it.icon() },
            ) { onFilter(it, source); sheet = null }
            if (sources.size > 1) {
                Header("Source")
                CardGroup(
                    listOf<SourceType?>(null) + sources, selected = { it == source },
                    title = { it?.label ?: "All sources" }, icon = { it?.let(::sourceIcon) ?: Symbols.Category },
                ) { onFilter(filter, it); sheet = null }
            }
        }
        "sort" -> ChoiceSheet(onDismiss = { sheet = null }) {
            Header("Sort by", Modifier.padding(top = 0.dp))
            CardGroup(
                SortOrder.entries, selected = { it == sort }, title = { it.label }, icon = { it.icon() }, hint = { it.hint() },
            ) { onSort(it); sheet = null }
        }
    }
}

@Composable
private fun HalfButton(
    label: String,
    value: String,
    icon: Int,
    on: Boolean,
    leading: Boolean,
    interaction: MutableInteractionSource,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    ToggleButton(
        checked = on,
        onCheckedChange = { onClick() },
        interactionSource = interaction,
        shapes = if (leading) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedTrailingButtonShapes(),
        colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier.height(64.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChoiceSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
        ) { content() }
    }
}

/** Options as one rounded group of cards; the chosen card fills in and shows a check. */
@Composable
private fun <T> CardGroup(
    options: List<T>,
    selected: (T) -> Boolean,
    title: (T) -> String,
    icon: (T) -> Int,
    hint: ((T) -> String)? = null,
    onPick: (T) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        options.forEachIndexed { i, o ->
            val on = selected(o)
            val bg by animateColorAsState(if (on) c.secondaryContainer else c.surfaceContainerHigh, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "cardBg")
            SegmentedListItem(
                onClick = { onPick(o) },
                shapes = ListItemDefaults.segmentedShapes(i, options.size),
                colors = ListItemDefaults.segmentedColors(containerColor = bg),
                leadingContent = { RoundIcon(icon(o), tertiary = on) },
                supportingContent = hint?.let { h -> { Text(h(o)) } },
                trailingContent = if (on) {
                    { Icon(painterResource(Symbols.CheckCircleFill), "Selected", tint = c.primary) }
                } else null,
            ) { Text(title(o)) }
        }
    }
}
