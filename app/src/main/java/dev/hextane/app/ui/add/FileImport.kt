package dev.hextane.app.ui.add

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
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
    return remember(launcher) { { launcher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) } }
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
