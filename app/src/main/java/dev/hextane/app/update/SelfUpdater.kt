package dev.hextane.app.update

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import dev.hextane.app.HextaneApp
import dev.hextane.app.data.Http
import dev.hextane.app.data.Versions
import dev.hextane.app.data.objects
import dev.hextane.app.install.InstallReceiver
import dev.hextane.app.install.Installer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection

/** A Hextane release that carries an APK. */
data class SelfRelease(val version: String, val notes: String, val apkUrl: String, val apkSize: Long, val prerelease: Boolean, val sha256: String? = null)

sealed interface SelfUpdateState {
    data object Idle : SelfUpdateState
    data object Checking : SelfUpdateState
    data object UpToDate : SelfUpdateState
    data class Available(val release: SelfRelease) : SelfUpdateState
    data class Downloading(val release: SelfRelease, val progress: Float?) : SelfUpdateState
    data class Installing(val release: SelfRelease) : SelfUpdateState
    data class Failed(val release: SelfRelease?, val message: String) : SelfUpdateState
}

val SelfUpdateState.release: SelfRelease?
    get() = when (this) {
        is SelfUpdateState.Available -> release
        is SelfUpdateState.Downloading -> release
        is SelfUpdateState.Installing -> release
        is SelfUpdateState.Failed -> release
        else -> null
    }

/**
 * Hextane updates itself from its own GitHub releases, the same way Kairo does: a cheap check
 * when the app opens (ETag-cached, so unchanged answers don't count against GitHub's limit),
 * then the APK streams straight into a PackageInstaller session and Android shows its
 * "Update Hextane?" screen. The new APK must be signed with the same key as the installed one.
 */
class SelfUpdater(private val app: HextaneApp) {
    private val _state = MutableStateFlow<SelfUpdateState>(SelfUpdateState.Idle)
    val state: StateFlow<SelfUpdateState> = _state.asStateFlow()

    private val prefs = app.getSharedPreferences("self_update", android.content.Context.MODE_PRIVATE)

    /**
     * Version the user said "Later" to; the sheet stays shut for it (across restarts) until they
     * ask in Settings or on the Updates tab. A newer version shows the sheet again.
     */
    val dismissed = MutableStateFlow(prefs.getString("dismissed", null))

    init {
        app.appScope.launch { dismissed.collect { prefs.edit().putString("dismissed", it).apply() } }
    }

    val currentVersion: String = runCatching {
        app.packageManager.getPackageInfo(app.packageName, 0).versionName
    }.getOrNull() ?: "0"

    private var lastCheck = 0L
    private var job: Job? = null

    fun checkOnOpen(scope: CoroutineScope) {
        if (!app.settings.value.selfCheckOnOpen) return
        if (lastCheck != 0L && SystemClock.elapsedRealtime() - lastCheck < 60_000) return
        check(scope)
    }

    fun check(scope: CoroutineScope) {
        val s = _state.value
        if (s is SelfUpdateState.Downloading || s is SelfUpdateState.Installing || job?.isActive == true) return
        lastCheck = SystemClock.elapsedRealtime()
        job = scope.launch(Dispatchers.IO) {
            val prev = _state.value
            if (prev !is SelfUpdateState.Available) _state.value = SelfUpdateState.Checking
            _state.value = runCatching { fetchNewest(app.settings.value.selfPreReleases) }.fold(
                onSuccess = { r ->
                    if (r != null && (Versions.compare(r.version, currentVersion) ?: 0) > 0) SelfUpdateState.Available(r)
                    else SelfUpdateState.UpToDate
                },
                // Offline or rate-limited: stay quiet.
                onFailure = { if (prev is SelfUpdateState.Available) prev else SelfUpdateState.Idle },
            )
        }
    }

    private suspend fun fetchNewest(pre: Boolean): SelfRelease? {
        val list = if (pre) {
            JSONArray(Http.get("https://api.github.com/repos/$REPO/releases?per_page=10", "application/vnd.github+json")).objects()
        } else {
            listOf(JSONObject(Http.get("https://api.github.com/repos/$REPO/releases/latest", "application/vnd.github+json")))
        }
        return list.filterNot { it.optBoolean("draft") }.firstNotNullOfOrNull(::parse)
    }

    private fun parse(json: JSONObject): SelfRelease? {
        val apk = json.optJSONArray("assets").objects()
            .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) } ?: return null
        return SelfRelease(
            version = json.optString("tag_name").removePrefix("v").removePrefix("V"),
            notes = json.optString("body").trim().takeUnless { it == "null" }.orEmpty(),
            apkUrl = apk.getString("browser_download_url"),
            apkSize = apk.optLong("size", -1),
            prerelease = json.optBoolean("prerelease"),
            sha256 = dev.hextane.app.data.Sources.sha256Of(apk),
        )
    }

    fun downloadAndInstall(scope: CoroutineScope, release: SelfRelease) {
        if (_state.value is SelfUpdateState.Downloading || _state.value is SelfUpdateState.Installing) return
        job = scope.launch(Dispatchers.IO) {
            _state.value = SelfUpdateState.Downloading(release, if (release.apkSize > 0) 0f else null)
            val installer = app.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(app.packageName)
                if (release.apkSize > 0) setSize(release.apkSize)
                if (Build.VERSION.SDK_INT >= 33) setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
            }
            val id = runCatching { installer.createSession(params) }.getOrElse {
                _state.value = SelfUpdateState.Failed(release, "Couldn't start the install"); return@launch
            }
            val session = installer.openSession(id)
            try {
                val conn = Http.open(release.apkUrl).apply { readTimeout = 30_000 }
                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) error("Download failed (${conn.responseCode})")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                    conn.inputStream.use { input ->
                        session.openWrite("base.apk", 0, total).use { out ->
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
                                    val pct = (done * 100 / total).toInt()
                                    if (pct != shown) {
                                        shown = pct
                                        session.setStagingProgress(done.toFloat() / total)
                                        _state.value = SelfUpdateState.Downloading(release, done.toFloat() / total)
                                    }
                                }
                            }
                            session.fsync(out)
                        }
                    }
                    release.sha256?.let { expected ->
                        val actual = digest.digest().joinToString("") { "%02x".format(it) }
                        if (!actual.equals(expected, ignoreCase = true)) error("The download doesn't match the published checksum")
                    }
                } finally { conn.disconnect() }
                val intent = Intent(app, InstallReceiver::class.java).putExtra(Installer.EXTRA_APP_ID, Installer.SELF_ID)
                    .putExtra(Installer.EXTRA_LABEL, "Hextane")
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(app, id, intent, flags)
                _state.value = SelfUpdateState.Installing(release)
                withContext(Dispatchers.Main) { session.commit(pending.intentSender) }
                session.close()
            } catch (e: Throwable) {
                runCatching { session.abandon() }
                _state.value = SelfUpdateState.Failed(release, e.message ?: "Download failed")
            }
        }
    }

    internal fun onInstallResult(status: Int, message: String?) {
        val release = (_state.value as? SelfUpdateState.Installing)?.release
        _state.value = when (status) {
            PackageInstaller.STATUS_SUCCESS -> SelfUpdateState.UpToDate
            PackageInstaller.STATUS_FAILURE_ABORTED -> release?.let { SelfUpdateState.Available(it) } ?: SelfUpdateState.Idle
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                SelfUpdateState.Failed(release, "This copy of Hextane is signed with a different key (e.g. a debug build). " +
                    "Uninstall it and install the release once; after that, updates work from here.")
            PackageInstaller.STATUS_FAILURE_STORAGE -> SelfUpdateState.Failed(release, "Not enough storage")
            else -> SelfUpdateState.Failed(release, message ?: "Install failed")
        }
    }

    companion object {
        const val REPO = "dixith-cxde/hextane"
        const val REPO_URL = "https://github.com/$REPO"
    }
}
