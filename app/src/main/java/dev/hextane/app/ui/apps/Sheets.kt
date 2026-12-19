package dev.hextane.app.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hextane.app.data.IconRepo.toBitmap
import dev.hextane.app.hextane
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.groupedItemColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pick an already-installed app to tie this entry to (installed from the Play Store, say). */
@Composable
fun LinkAppSheet(current: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<Pair<String, String>>?>(null) { value = context.hextane.store.launchableApps() }
    val query = rememberTextFieldState()
    val q = query.text.toString().trim()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Which app is it?", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "Pick the installed app this entry belongs to. Hextane then shows its version and offers updates.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                state = query, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search installed apps") },
                leadingIcon = { Icon(painterResource(Symbols.Search), null) },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.extraLarge,
            )
            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                val shown = list.filter { q.isEmpty() || it.second.contains(q, true) || it.first.contains(q, true) }
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    itemsIndexed(shown, key = { _, a -> a.first }) { i, (pkg, label) ->
                        SegmentedListItem(
                            onClick = { onPick(pkg) },
                            shapes = ListItemDefaults.segmentedShapes(i, shown.size),
                            colors = groupedItemColors(),
                            leadingContent = { InstalledIcon(pkg) },
                            supportingContent = { Text(pkg, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = if (pkg == current) {
                                { Icon(painterResource(Symbols.CheckCircleFill), "Linked", tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                        ) { Text(label, maxLines = 1) }
                    }
                }
            }
            if (current != null) TextButton(onClick = { onPick(null) }) { Text("Unlink") }
        }
    }
}

@Composable
private fun InstalledIcon(pkg: String) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(128).asImageBitmap() }.getOrNull()
        }
    }
    Box(Modifier.size(40.dp)) { icon?.let { Image(it, null, Modifier.size(40.dp)) } }
}

/** Removing only stops tracking; the installed app stays. */
@Composable
fun RemoveSheet(name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Remove $name?", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "Hextane stops tracking it. The app itself stays installed on your phone.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onDismiss, shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight), modifier = Modifier.weight(1f).height(ButtonDefaults.MediumContainerHeight)) {
                    Text("Keep", style = MaterialTheme.typography.titleMediumEmphasized)
                }
                Button(
                    onConfirm, shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight), modifier = Modifier.weight(1f).height(ButtonDefaults.MediumContainerHeight),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                ) { Text("Remove", style = MaterialTheme.typography.titleMediumEmphasized) }
            }
        }
    }
}
