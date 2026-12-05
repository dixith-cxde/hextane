package dev.hextane.app.install

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dev.hextane.app.HextaneApp
import dev.hextane.app.data.Asset
import dev.hextane.app.data.Http
import dev.hextane.app.data.IconRepo
import dev.hextane.app.data.IconRepo.toBitmap
import dev.hextane.app.data.Release
import dev.hextane.app.data.SourceException
import dev.hextane.app.work.UpdateWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection

sealed interface InstallState {
    /** [progress] 0..1, or null while the size is unknown. */
    data class Downloading(val progress: Float?) : InstallState
    /** Handed to Android's installer, which may show its own confirm screen. */
    data object Installing : InstallState
    data class Failed(val message: String) : InstallState
}

/** Android has to let Hextane install apps ("Install unknown apps" for Hextane). */
fun Context.canInstallApks() = packageManager.canRequestPackageInstalls()

fun Context.installPermissionIntent() =
    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))

/**
 * Downloads an APK, reads its package name, version and icon, then installs it through a
 * PackageInstaller session; Android shows its own confirm screen. Apps Hextane installed
 * before can update without that screen on Android 12+.
 */
class Installer(private val app: HextaneApp) {
    private val _states = MutableStateFlow<Map<String, InstallState>>(emptyMap())
    /** appId -> what's happening to it right now. Absent means idle. */
    val states: StateFlow<Map<String, InstallState>> = _states.asStateFlow()
    private val jobs = mutableMapOf<String, Job>()


    private fun set(id: String, s: InstallState?) =
        _states.update { if (s == null) it - id else it + (id to s) }

    fun busy(id: String) = _states.value[id].let { it is InstallState.Downloading || it is InstallState.Installing }

    fun clear(id: String) = set(id, null)

    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        set(id, null)
    }

    /** Starts downloading and installing; the returned job ends once Android has the APK. */
    fun install(scope: CoroutineScope, appId: String, release: Release, asset: Asset): Job? {
        if (busy(appId)) return null
        val job = scope.launch(Dispatchers.IO) {
            set(appId, InstallState.Downloading(if (asset.size > 0) 0f else null))
            val dir = File(app.cacheDir, "apk").apply { mkdirs() }
            val file = File(dir, "${appId.hashCode().toUInt()}.apk")
            try {
                download(asset, file) { p -> set(appId, InstallState.Downloading(p)) }
                ensureActive()
                val pm = app.packageManager
                val info = pm.getPackageArchiveInfo(file.path, 0) ?: throw SourceException("The file isn't a valid APK")
                val pkg = info.packageName
                val tracked = app.store.get(appId)
                val known = tracked?.packageName
                if (known != null && known != pkg) throw SourceException("This APK is a different app ($pkg), not $known. Exclude it with the app's APK filter.")
                // Read the icon out of the APK, so the list shows it right away.
                info.applicationInfo?.let { ai ->
                    ai.sourceDir = file.path; ai.publicSourceDir = file.path
                    runCatching { IconRepo.save(app, appId, ai.loadIcon(pm).toBitmap(192)) }
                }
                set(appId, InstallState.Installing)
                commit(appId, pkg, file, release.tag, info.versionName, tracked?.name ?: pkg)
            } catch (e: Throwable) {
                file.delete()
                if (e is kotlinx.coroutines.CancellationException) { set(appId, null); throw e }
                set(appId, InstallState.Failed(e.message ?: "Install failed"))
            } finally {
                jobs.remove(appId)
            }
        }
        jobs[appId] = job
        return job
    }

    private suspend fun download(asset: Asset, into: File, progress: (Float?) -> Unit) = withContext(Dispatchers.IO) {
        val conn = Http.open(asset.url).apply {
            readTimeout = 30_000
            setRequestProperty("Accept", "application/octet-stream")
        }
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw SourceException("Download failed ($code)")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: asset.size
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            conn.inputStream.use { input ->
                into.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = -1
                    while (true) {
                        ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        done += n
                        if (total > 0) {
                            // Whole-percent steps only: ~100 UI updates, not thousands.
                            val pct = (done * 100 / total).toInt()
                            if (pct != shown) { shown = pct; progress(done.toFloat() / total) }
                        }
                    }
                }
            }
            // The source published a checksum: the file must match it, byte for byte.
            asset.sha256?.let { expected ->
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(expected, ignoreCase = true)) {
                    throw SourceException("The download doesn't match the checksum the source published. Try again.")
                }
            }
        } finally { conn.disconnect() }
    }

    private suspend fun commit(appId: String, pkg: String, file: File, tag: String, versionName: String?, label: String) {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(pkg)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            if (Build.VERSION.SDK_INT >= 33) setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
        }
        val id = installer.createSession(params)
        val session = installer.openSession(id)
        try {
            file.inputStream().use { input ->
                session.openWrite("base.apk", 0, file.length()).use { out ->
                    input.copyTo(out, 64 * 1024)
                    session.fsync(out)
                }
            }
            // Everything needed afterwards rides along, so the result lands even if the process restarts.
            val intent = Intent(app, InstallReceiver::class.java)
                .putExtra(EXTRA_APP_ID, appId).putExtra(EXTRA_PKG, pkg).putExtra(EXTRA_TAG, tag)
                .putExtra(EXTRA_VERSION, versionName).putExtra(EXTRA_LABEL, label)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(app, id, intent, flags)
            withContext(Dispatchers.Main) { session.commit(pi.intentSender) }
        } catch (e: Throwable) {
            runCatching { session.abandon() }
            throw e
        } finally {
            session.close()
            file.delete()
        }
    }

    internal fun onResult(appId: String, status: Int, message: String?, extras: Intent) {
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> {
                set(appId, null)
                val pkg = extras.getStringExtra(EXTRA_PKG)
                if (pkg != null) app.store.markInstalled(appId, pkg, extras.getStringExtra(EXTRA_TAG), extras.getStringExtra(EXTRA_VERSION))
                IconRepo.invalidatePackages()
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> set(appId, null) // the user said no
            PackageInstaller.STATUS_FAILURE_CONFLICT ->
                set(appId, InstallState.Failed("The installed copy is signed with a different key. Uninstall it first, then install from here."))
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> set(appId, InstallState.Failed("This APK doesn't run on this phone"))
            PackageInstaller.STATUS_FAILURE_STORAGE -> set(appId, InstallState.Failed("Not enough storage"))
            PackageInstaller.STATUS_FAILURE_INVALID -> set(appId, InstallState.Failed("Android rejected the APK as invalid"))
            PackageInstaller.STATUS_FAILURE_BLOCKED -> set(appId, InstallState.Failed("Android blocked this install"))
            else -> set(appId, InstallState.Failed(message ?: "Install failed"))
        }
    }

    companion object {
        const val EXTRA_APP_ID = "hextane.appId"
        const val SELF_ID = "hextane.self"
        const val EXTRA_PKG = "hextane.pkg"
        const val EXTRA_TAG = "hextane.tag"
        const val EXTRA_VERSION = "hextane.version"
        const val EXTRA_LABEL = "hextane.label"
    }
}

/** Android's installer reports back here: show its confirm screen, or pass the result on. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val app = context.applicationContext as HextaneApp
        val id = intent.getStringExtra(Installer.EXTRA_APP_ID) ?: return
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            if (app.inForeground) {
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                // Android won't open its confirm screen over other apps: ask through a notification.
                val label = intent.getStringExtra(Installer.EXTRA_LABEL) ?: "an app"
                UpdateWorker.notifyConfirm(context, id, label, confirm)
                if (id != Installer.SELF_ID) app.installer.clear(id)
            }
            return
        }
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        if (id == Installer.SELF_ID) app.selfUpdater.onInstallResult(status, message)
        else app.installer.onResult(id, status, message, intent)
    }
}
