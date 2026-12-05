package dev.hextane.app.ui.add

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.hextane.app.ui.components.Symbols
import androidx.compose.ui.platform.LocalContext
import dev.hextane.app.data.Backup
import dev.hextane.app.hextane
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows a short message at the bottom of the screen (the app-wide snackbar). */
val LocalMessage = compositionLocalOf<(String) -> Unit> { {} }

/**
 * Opens Android's file picker for an Obtainium export, a Hextane backup or a text file of links,
 * adds what's new, then checks the added apps. [onDone] gets a one-line summary.
 */
@Composable
fun rememberImportFile(onDone: (String) -> Unit = LocalMessage.current): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) context.hextane.appScope.launch { onDone(importFrom(context, uri)) }
    }
    // First explain where the file comes from, then pick it.
    var explaining by remember { mutableStateOf(false) }
    if (explaining) ObtainiumHowTo(
        onDismiss = { explaining = false },
        onSelect = {
            explaining = false
            launcher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
        },
    )
    return remember(launcher) { { explaining = true } }
}

/** How to get the file out of Obtainium, with the button that opens the file picker. */
@Composable
private fun ObtainiumHowTo(onDismiss: () -> Unit, onSelect: () -> Unit) {
    val c = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(Symbols.FileOpen), null) },
        title = { Text("Import from Obtainium") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("First export your apps from Obtainium, then pick that file here.", style = MaterialTheme.typography.bodyMedium)
                Step(1, "Open Obtainium and go to the Import/Export tab")
                Step(2, "Tap Export and save the file (obtainium-export-….json)")
                Step(3, "Come back here and tap Select file")
                Text(
                    "Your apps come over with their package names and settings like pre-releases and APK filters. " +
                        "Hextane backups and text files of links work here too.",
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = onSelect, shapes = ButtonDefaults.shapes()) {
                Icon(painterResource(Symbols.FileOpen), null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Select file")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Step(n: Int, text: String) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).background(c.primaryContainer, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
            Text("$n", style = MaterialTheme.typography.labelLarge, color = c.onPrimaryContainer)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

private suspend fun importFrom(context: Context, uri: Uri): String {
    val app = context.hextane
    val text = runCatching {
        withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }
    }.getOrElse { return "Couldn't read that file" }
    val result = when (val parsed = Backup.parse(text, app.settings.value.defaultPreReleases)) {
        is Backup.Parsed.Hextane -> {
            val n = app.store.restore(parsed.apps)
            val skipped = parsed.apps.size - n
            "Restored $n app${if (n == 1) "" else "s"}" + if (skipped > 0) " · $skipped already tracked" else ""
        }
        is Backup.Parsed.Entries -> {
            var added = 0
            parsed.entries.forEach { e -> if (app.store.add(e.source, e.name, e.options, e.packageName) != null) added++ }
            val already = parsed.entries.size - added
            if (parsed.entries.isEmpty() && parsed.unreadable == 0) return "No apps found in that file"
            buildString {
                append(if (parsed.kind == "Obtainium") "Imported $added from Obtainium" else "Imported $added app${if (added == 1) "" else "s"}")
                if (already > 0) append(" · $already already tracked")
                if (parsed.unreadable > 0) append(" · ${parsed.unreadable} not supported")
            }
        }
    }
    app.appScope.launch { app.store.checkAll() }
    return result
}

/** Saves a Hextane backup file wherever the user picks. */
@Composable
fun rememberExportBackup(onDone: (String) -> Unit = LocalMessage.current): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        context.hextane.appScope.launch {
            val msg = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(context.hextane.store.backupJson()) }
                }
                "Backup saved"
            }.getOrElse { "Couldn't save the backup" }
            onDone(msg)
        }
    }
    return remember(launcher) { { launcher.launch("hextane-backup-${java.time.LocalDate.now()}.json") } }
}
