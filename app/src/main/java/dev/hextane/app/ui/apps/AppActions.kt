package dev.hextane.app.ui.apps

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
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
import dev.hextane.app.ui.components.HextaneMark
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.UpdateButton
import dev.hextane.app.ui.components.UpdateIconButton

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

/** What the trailing slot is showing; the slot animates only when this changes. */
private enum class ActionKind { Downloading, Installing, Button, None }

/**
 * The trailing action of an app row: a wavy progress ring (tap to cancel) while downloading, the
 * expressive loading shape while installing, otherwise a compact Update / Install button with an
 * icon whose corners morph on press. Switching between them fades and scales on the motion scheme.
 */
@Composable
fun RowAction(app: TrackedApp, status: AppStatus, state: InstallState?, actions: AppActions) {
    val kind = when {
        state is InstallState.Downloading -> ActionKind.Downloading
        state == InstallState.Installing -> ActionKind.Installing
        app.latestAsset == null || app.flag("trackOnly") -> ActionKind.None
        status == AppStatus.Installed -> ActionKind.None
        else -> ActionKind.Button
    }
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    AnimatedContent(
        targetState = kind,
        contentAlignment = Alignment.CenterEnd,
        transitionSpec = {
            (fadeIn(effects) + scaleIn(spatial, initialScale = 0.8f)) togetherWith (fadeOut(effects) + scaleOut(spatial, targetScale = 0.8f))
        },
        label = "rowAction",
    ) { k ->
        when (k) {
            ActionKind.Downloading -> Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
                val p = (state as? InstallState.Downloading)?.progress
                if (p != null) {
                    val shown by animateFloatAsState(p, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "dl")
                    CircularWavyProgressIndicator(progress = { shown }, modifier = Modifier.size(44.dp))
                } else {
                    CircularWavyProgressIndicator(Modifier.size(44.dp))
                }
                IconButton(onClick = { actions.cancel(app.id) }, modifier = Modifier.size(32.dp), shapes = IconButtonDefaults.shapes()) {
                    Icon(painterResource(Symbols.Close), "Cancel download", Modifier.size(16.dp))
                }
            }
            ActionKind.Installing -> LoadingIndicator(Modifier.size(48.dp))
            ActionKind.Button -> {
                val failed = state is InstallState.Failed
                val update = status == AppStatus.Update
                if (update && !failed) {
                    UpdateIconButton({ actions.install(app) })
                    return@AnimatedContent
                }
                RowButton(
                    label = when {
                        failed -> "Retry"
                        update -> "Update"
                        else -> "Install"
                    },
                    icon = when {
                        failed -> Symbols.Refresh
                        update -> Symbols.Update
                        else -> Symbols.InstallMobile
                    },
                    filled = update && !failed,
                    error = failed,
                ) { actions.install(app) }
            }
            ActionKind.None -> Unit
        }
    }
}

/** Compact expressive button (extra-small size): leading icon + label, press morphs the corners. */
@Composable
private fun RowButton(label: String, icon: Int, filled: Boolean, error: Boolean, onClick: () -> Unit) {
    val h = ButtonDefaults.ExtraSmallContainerHeight
    val content: @Composable RowScope.() -> Unit = {
        Icon(painterResource(icon), null, Modifier.size(ButtonDefaults.iconSizeFor(h)))
        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(h)))
        Text(label, style = ButtonDefaults.textStyleFor(h), maxLines = 1)
    }
    val padding = ButtonDefaults.contentPaddingFor(h, hasStartIcon = true)
    val c = MaterialTheme.colorScheme
    if (filled) {
        Button(
            onClick = onClick,
            shapes = ButtonDefaults.shapesFor(h),
            contentPadding = padding,
            modifier = Modifier.heightIn(min = h),
            content = content,
        )
    } else {
        FilledTonalButton(
            onClick = onClick,
            shapes = ButtonDefaults.shapesFor(h),
            colors = if (error) {
                ButtonDefaults.filledTonalButtonColors(containerColor = c.errorContainer, contentColor = c.onErrorContainer)
            } else {
                ButtonDefaults.filledTonalButtonColors()
            },
            contentPadding = padding,
            modifier = Modifier.heightIn(min = h),
            content = content,
        )
    }
}
