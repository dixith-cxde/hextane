package dev.hextane.app.ui.apps

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.hextane.app.data.AppStatus
import dev.hextane.app.data.Asset
import dev.hextane.app.data.Release
import dev.hextane.app.data.TrackedApp
import dev.hextane.app.hextane
import dev.hextane.app.install.InstallState
import dev.hextane.app.install.canInstallApks
import dev.hextane.app.install.installPermissionIntent
import dev.hextane.app.ui.components.Symbols

/** Install, open, uninstall and link actions, with the "Install unknown apps" permission handled. */
class AppActions(private val context: Context, private val askPermission: (then: () -> Unit) -> Unit) {
    private val app = context.hextane

    fun install(target: TrackedApp, release: Release? = target.latest, asset: Asset? = target.latestAsset) {
        if (release == null || asset == null) return
        val go = { app.installer.install(app.appScope, target.id, release, asset); Unit }
        if (context.canInstallApks()) go() else askPermission(go)
    }

    fun installAll(targets: List<TrackedApp>) {
        val go = { targets.forEach { t -> if (t.latest != null && t.latestAsset != null) app.installer.install(app.appScope, t.id, t.latest, t.latestAsset) } }
        if (context.canInstallApks()) go() else askPermission(go)
    }

    fun cancel(id: String) = app.installer.cancel(id)

    fun open(pkg: String) {
        context.packageManager.getLaunchIntentForPackage(pkg)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun canOpen(pkg: String?) = pkg != null && context.packageManager.getLaunchIntentForPackage(pkg) != null

    /** Android's App info page, where Uninstall, storage and permissions live (no delete permission needed). */
    fun appInfo(pkg: String) {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun rememberAppActions(): AppActions {
    val context = LocalContext.current
    var then by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Once "Install unknown apps" is allowed in Android's settings, carry straight on.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.canInstallApks()) then?.invoke()
        then = null
    }
    return remember(context) {
        AppActions(context) { next -> then = next; launcher.launch(context.installPermissionIntent()) }
    }
}

/** The trailing action of an app row: progress while busy, otherwise Install / Update. */
@Composable
fun RowAction(app: TrackedApp, status: AppStatus, state: InstallState?, actions: AppActions) {
    when (state) {
        is InstallState.Downloading -> Box(contentAlignment = Alignment.Center) {
            val p = state.progress
            if (p != null) CircularWavyProgressIndicator(progress = { p }, modifier = Modifier.size(44.dp))
            else CircularWavyProgressIndicator(Modifier.size(44.dp))
            IconButton(onClick = { actions.cancel(app.id) }, modifier = Modifier.size(36.dp)) {
                Icon(painterResource(Symbols.Close), "Cancel download", Modifier.size(18.dp))
            }
        }
        InstallState.Installing -> LoadingIndicator(Modifier.size(44.dp))
        else -> {
            if (app.latestAsset == null || app.flag("trackOnly")) return
            when (status) {
                AppStatus.Update -> Button(
                    onClick = { actions.install(app) }, shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.size(width = 88.dp, height = 36.dp),
                ) { Text(if (state is InstallState.Failed) "Retry" else "Update") }
                AppStatus.NotInstalled -> FilledTonalButton(
                    onClick = { actions.install(app) }, shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.size(width = 88.dp, height = 36.dp),
                ) { Text(if (state is InstallState.Failed) "Retry" else "Install") }
                AppStatus.Installed -> Unit
            }
        }
    }
}
