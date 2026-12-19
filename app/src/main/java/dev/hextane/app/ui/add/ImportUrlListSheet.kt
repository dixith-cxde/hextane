package dev.hextane.app.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hextane.app.hextane
import androidx.compose.ui.platform.LocalContext
import dev.hextane.app.data.SourceDetector
import dev.hextane.app.data.SourceOptions
import kotlinx.coroutines.launch
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.TextFieldLineLimits

/** Paste many links at once (one per line); each is detected and added with default options. */
@Composable
fun ImportUrlListSheet(
    onDismiss: () -> Unit,
    onImported: (count: Int) -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val hextane = LocalContext.current.hextane
    val textState = rememberTextFieldState()
    val text = textState.text.toString()

    val lines = remember(text) { text.lines().map { it.trim() }.filter { it.isNotEmpty() } }
    val detected = remember(lines) { lines.mapNotNull { SourceDetector.detect(it) }.distinctBy { it.url } }
    val fresh = detected.filterNot { hextane.store.contains(it.url) }
    val skipped = lines.size - fresh.size

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Import from URL list", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "Paste one link per line. Each app is added with the default options for its source.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                state = textState,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Links") },
                placeholder = { Text("https://github.com/owner/repo\nhttps://codeberg.org/owner/repo") },
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 10),
                supportingText = {
                    if (lines.isNotEmpty()) {
                        Text(
                            buildString {
                                append("${fresh.size} ready to add")
                                if (skipped > 0) append(" · $skipped skipped (not recognised or already added)")
                            },
                        )
                    }
                },
            )
            Button(
                onClick = {
                    val pre = hextane.settings.value.defaultPreReleases
                    fresh.forEach { hextane.store.add(it, it.suggestedName, SourceOptions.defaultsFor(it.type, pre)) }
                    hextane.appScope.launch { hextane.store.checkAll() }
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onImported(fresh.size) }
                },
                enabled = fresh.isNotEmpty(),
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                modifier = Modifier.padding(top = 4.dp).fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            ) {
                Text(
                    if (fresh.size == 1) "Import 1 app" else "Import ${fresh.size} apps",
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                )
            }
        }
    }
}
