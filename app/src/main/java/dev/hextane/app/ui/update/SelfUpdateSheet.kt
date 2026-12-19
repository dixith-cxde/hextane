package dev.hextane.app.ui.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hextane.app.hextane
import dev.hextane.app.install.canInstallApks
import dev.hextane.app.install.installPermissionIntent
import dev.hextane.app.ui.components.Tag
import dev.hextane.app.ui.components.MarkdownText
import dev.hextane.app.ui.components.mb
import dev.hextane.app.update.SelfUpdateState
import dev.hextane.app.update.release

/**
 * App-wide, like Kairo: when a newer Hextane release is found, a drawer offers it. "Later" hides it
 * for that version; Settings → App updates (or the Updates tab) brings it back.
 */
@Composable
fun SelfUpdatePrompt() {
    val context = LocalContext.current
    val app = context.hextane
    val updater = app.selfUpdater
    val state by updater.state.collectAsStateWithLifecycle()
    val dismissed by updater.dismissed.collectAsStateWithLifecycle()
    val release = state.release ?: return
    if (release.version == dismissed) return

    val haptic = LocalHapticFeedback.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.canInstallApks()) updater.downloadAndInstall(app.appScope, release)
    }
    fun later() { updater.dismissed.value = release.version }
    fun update() {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (context.canInstallApks()) updater.downloadAndInstall(app.appScope, release) else allow.launch(context.installPermissionIntent())
    }

    ModalBottomSheet(onDismissRequest = ::later, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Hextane ${release.version} is ready", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.weight(1f, fill = false))
                    if (release.prerelease) Tag("Pre-release")
                }
                Text(
                    "You have ${updater.currentVersion}" + if (release.apkSize > 0) " · ${mb(release.apkSize)}" else "",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (release.notes.isNotBlank()) MarkdownText(
                release.notes,
                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
            )
            AnimatedContent(state, Modifier.fillMaxWidth(), contentKey = { it::class }, label = "selfUpdate") { s ->
                when (s) {
                    is SelfUpdateState.Downloading -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val p = s.progress
                        if (p != null) LinearWavyProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                        else LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                        Text(
                            if (p != null) "Downloading · ${(p * 100).toInt()}%" else "Downloading…",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is SelfUpdateState.Installing -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LoadingIndicator(Modifier.size(40.dp))
                        Text("Confirm on Android's screen · Hextane restarts when done", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                    else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (s is SelfUpdateState.Failed) Text(s.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(::later, shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight), modifier = Modifier.weight(1f).height(ButtonDefaults.MediumContainerHeight)) {
                                Text("Later", style = MaterialTheme.typography.titleMediumEmphasized)
                            }
                            Button(::update, shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight), modifier = Modifier.weight(1f).height(ButtonDefaults.MediumContainerHeight)) {
                                Text(if (s is SelfUpdateState.Failed) "Try again" else "Update", style = MaterialTheme.typography.titleMediumEmphasized)
                            }
                        }
                    }
                }
            }
        }
    }
}
