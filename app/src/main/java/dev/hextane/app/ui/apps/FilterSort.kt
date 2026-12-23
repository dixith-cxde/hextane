package dev.hextane.app.ui.apps

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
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
 * The switcher at the top of home: a small tonal pill naming what is shown ("All apps ▾"). It
 * opens one sheet to pick what to show, from which source, and the order.
 */
@Composable
fun ViewSwitcher(
    filter: StatusFilter,
    source: SourceType?,
    sort: SortOrder,
    sources: List<SourceType>,
    onFilter: (StatusFilter, SourceType?) -> Unit,
    onSort: (SortOrder) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val label = listOfNotNull(filter.label, source?.label).joinToString(" · ")
    val h = 46.dp
    val c = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = { open = true },
        shapes = ButtonDefaults.shapesFor(h),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.surfaceContainerHigh, contentColor = c.onSurface),
        contentPadding = PaddingValues(start = 16.dp, end = 12.dp),
        modifier = Modifier.heightIn(min = h).widthIn(min = 150.dp),
    ) {
        Icon(painterResource(filter.icon()), null, Modifier.size(20.dp), tint = c.primary)
        Spacer(Modifier.width(8.dp))
        Text(
            label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        Icon(painterResource(Symbols.KeyboardArrowDown), null, Modifier.size(20.dp), tint = c.onSurfaceVariant)
    }

    if (open) ChoiceSheet(title = "View", onDismiss = { open = false }) {
        Header("Show")
        CardGroup(
            StatusFilter.entries, selected = { it == filter }, title = { it.label }, icon = { it.icon() },
        ) { onFilter(it, source); open = false }
        if (sources.size > 1) {
            Header("Source")
            CardGroup(
                listOf<SourceType?>(null) + sources, selected = { it == source },
                title = { it?.label ?: "All sources" }, icon = { it?.let(::sourceIcon) ?: Symbols.Category },
            ) { onFilter(filter, it); open = false }
        }
        Header("Sort by")
        CardGroup(
            SortOrder.entries, selected = { it == sort }, title = { it.label }, icon = { it.icon() }, hint = { it.hint() },
        ) { onSort(it); open = false }
    }
}

@Composable
private fun ChoiceSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
        ) {
            dev.hextane.app.ui.components.SheetTitle(title, onDismiss)
            content()
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { i, o ->
            val on = selected(o)
            val bg by animateColorAsState(if (on) c.primaryContainer else dev.hextane.app.ui.theme.cardColor(), MaterialTheme.motionScheme.defaultEffectsSpec(), label = "cardBg")
            // Roomy, bubbly cards: big outer corners on the group, more height per option.
            SegmentedListItem(
                onClick = { onPick(o) },
                shapes = dev.hextane.app.ui.components.bubbleShapes(i, options.size),
                colors = ListItemDefaults.segmentedColors(containerColor = bg),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
                leadingContent = { RoundIcon(icon(o), tertiary = on) },
                supportingContent = hint?.let { h -> { Text(h(o)) } },
                trailingContent = if (on) {
                    { Icon(painterResource(Symbols.CheckCircleFill), "Selected", tint = c.primary) }
                } else null,
            ) { Text(title(o)) }
        }
    }
}
