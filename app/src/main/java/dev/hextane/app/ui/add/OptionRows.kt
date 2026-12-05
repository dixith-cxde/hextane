package dev.hextane.app.ui.add

import dev.hextane.app.ui.components.Symbols
import androidx.compose.ui.res.painterResource
import dev.hextane.app.ui.components.groupedItemColors
import dev.hextane.app.ui.components.groupedItemColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.hextane.app.data.OptionSpec
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.TextFieldLineLimits

/** Renders one option as a segmented list row: switch, value picker or editable text. */
@Composable
fun OptionRow(
    spec: OptionSpec,
    value: String,
    onValueChange: (String) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val shapes = ListItemDefaults.segmentedShapes(index = index, count = count)
    when (spec) {
        is OptionSpec.Toggle -> {
            val checked = value.toBoolean()
            SegmentedListItem(
                onClick = { onValueChange((!checked).toString()) },
                shapes = shapes,
                colors = groupedItemColors(),
                modifier = modifier,
                supportingContent = { Text(spec.description) },
                trailingContent = {
                    Switch(
                        checked = checked,
                        onCheckedChange = { onValueChange(it.toString()) },
                        thumbContent = if (checked) {
                            {
                                Icon(
                                    painterResource(Symbols.Check),
                                    contentDescription = null,
                                    modifier = Modifier.size(SwitchDefaults.IconSize),
                                )
                            }
                        } else {
                            null
                        },
                    )
                },
            ) { Text(spec.title) }
        }

        is OptionSpec.Choice -> {
            var expanded by rememberSaveable { mutableStateOf(false) }
            SegmentedListItem(
                onClick = { expanded = true },
                shapes = shapes,
                colors = groupedItemColors(),
                modifier = modifier,
                supportingContent = { Text(value, color = MaterialTheme.colorScheme.primary) },
                trailingContent = {
                    Box {
                        Icon(painterResource(Symbols.KeyboardArrowDown), contentDescription = null)
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            spec.choices.forEach { choice ->
                                DropdownMenuItem(
                                    text = { Text(choice) },
                                    onClick = {
                                        onValueChange(choice)
                                        expanded = false
                                    },
                                    trailingIcon = if (choice == value) {
                                        { Icon(painterResource(Symbols.Check), contentDescription = "Selected") }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                },
            ) { Text(spec.title) }
        }

        is OptionSpec.Text -> {
            var editing by rememberSaveable { mutableStateOf(false) }
            SegmentedListItem(
                onClick = { editing = true },
                shapes = shapes,
                colors = groupedItemColors(),
                modifier = modifier,
                supportingContent = {
                    when {
                        value.isEmpty() -> Text(spec.placeholder)
                        spec.secret -> Text("•".repeat(12), color = MaterialTheme.colorScheme.primary)
                        else -> Text(value, color = MaterialTheme.colorScheme.primary)
                    }
                },
            ) { Text(spec.title) }

            if (editing) {
                TextOptionDialog(
                    spec = spec,
                    initial = value,
                    onDismiss = { editing = false },
                    onSave = {
                        onValueChange(it.trim())
                        editing = false
                    },
                )
            }
        }
    }
}

@Composable
private fun TextOptionDialog(
    spec: OptionSpec.Text,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val textState = rememberTextFieldState(initial)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(spec.title) },
        text = {
            if (spec.secret) {
                OutlinedSecureTextField(
                    state = textState,
                    placeholder = { Text(spec.placeholder) },
                )
            } else {
                OutlinedTextField(
                    state = textState,
                    placeholder = { Text(spec.placeholder) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(textState.text.toString()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
