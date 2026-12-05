package dev.hextane.app.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/**
 * The tracked apps, saved to apps.json in the app's private storage. A fresh install starts
 * empty. Installed versions come straight from Android's package manager.
 */
class AppStore(private val context: Context, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "apps.json")
    private val _apps = MutableStateFlow(load())
    val apps: StateFlow<List<TrackedApp>> = _apps.asStateFlow()

    private val _installed = MutableStateFlow<Map<String, InstalledInfo>>(emptyMap())
    /** packageName -> what's installed, for the tracked apps whose package is known. */
    val installed: StateFlow<Map<String, InstalledInfo>> = _installed.asStateFlow()

    private val _checking = MutableStateFlow<Set<String>>(emptySet())
    val checking: StateFlow<Set<String>> = _checking.asStateFlow()

    private val prefs = context.getSharedPreferences("store", Context.MODE_PRIVATE)
    private val _lastCheck = MutableStateFlow(prefs.getLong("lastCheck", 0))
    val lastCheck: StateFlow<Long> = _lastCheck.asStateFlow()

    init { refreshInstalled() }

    fun get(id: String): TrackedApp? = _apps.value.firstOrNull { it.id == id }
    fun contains(url: String): Boolean = _apps.value.any { it.url.equals(url, ignoreCase = true) }

    /** Adds the app unless one with the same URL is already tracked. Returns it if added. */
    fun add(source: DetectedSource, name: String, options: Map<String, String>, packageName: String? = null): TrackedApp? {
        if (contains(source.url)) return null
        val app = TrackedApp(
            id = source.url.lowercase(),
            name = name.ifBlank { source.suggestedName },
            url = source.url,
            repo = source.id,
            source = source.type,
            options = options,
            addedAt = System.currentTimeMillis(),
            // F-Droid knows the package up front.
            packageName = packageName ?: source.id.takeIf { source.type == SourceType.FDroid },
        )
        _apps.update { it + app }
        save()
        refreshInstalled()
        return app
    }

    /** Puts back apps from a Hextane backup, skipping links already tracked. Returns how many were added. */
    fun restore(list: List<TrackedApp>): Int {
        val fresh = list.filterNot { contains(it.url) }.distinctBy { it.url.lowercase() }
        if (fresh.isEmpty()) return 0
        _apps.update { it + fresh }
        save()
        refreshInstalled()
        return fresh.size
    }

    /** Everything Hextane tracks, as a JSON backup file. */
    fun backupJson(): String = org.json.JSONObject()
        .put("hextane", 1)
        .put("exported", System.currentTimeMillis())
        .put("apps", JSONArray().apply { _apps.value.forEach { put(it.toJson()) } })
        .toString(2)

    fun remove(id: String) {
        _apps.update { list -> list.filterNot { it.id == id } }
        save()
        IconRepo.forget(context, id)
    }

    fun edit(id: String, change: (TrackedApp) -> TrackedApp) {
        _apps.update { list -> list.map { if (it.id == id) change(it) else it } }
        save()
    }

    /** Hextane installed [tag] of this app: remember what it was, so later checks compare exactly. */
    fun markInstalled(id: String, packageName: String, tag: String?, versionName: String?) {
        edit(id) { it.copy(packageName = packageName, installedTag = tag, installedVersionName = versionName) }
        refreshInstalled()
    }

    /** Links an app the user installed some other way, so its version shows and updates work. */
    fun link(id: String, packageName: String?) {
        edit(id) { it.copy(packageName = packageName, installedTag = null, installedVersionName = null) }
        refreshInstalled()
    }

    fun refreshInstalled() {
        scope.launch { reloadInstalled() }
    }

    suspend fun reloadInstalled() = withContext(Dispatchers.IO) {
        run {
            val pm = context.packageManager
            val map = _apps.value.mapNotNull { it.packageName }.distinct().mapNotNull { pkg ->
                runCatching {
                    val info = pm.getPackageInfo(pkg, 0)
                    val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
                    pkg to InstalledInfo(info.versionName ?: code.toString(), code, info.applicationInfo?.loadLabel(pm)?.toString() ?: pkg)
                }.getOrNull()
            }.toMap()
            _installed.value = map
        }
    }

    /** Asks the app's source for its releases and picks the newest usable one. */
    suspend fun check(id: String): Result<TrackedApp> {
        val app = get(id) ?: return Result.failure(IllegalStateException("Not tracked"))
        _checking.update { it + id }
        try {
            val result = runCatching { Sources.releases(app.source, app.url, app.repo, app.options) }
            result.onSuccess { releases ->
                val pick = ReleasePicker.pick(releases, app.options)
                edit(id) {
                    it.copy(
                        latest = pick?.release,
                        latestAsset = pick?.asset,
                        releases = releases.take(20),
                        lastChecked = System.currentTimeMillis(),
                        error = when {
                            releases.isEmpty() -> "No releases published yet"
                            pick == null -> "No APK for this phone in the recent releases"
                            else -> null
                        },
                    )
                }
                IconRepo.fetchRemote(context, get(id) ?: app)
            }.onFailure { e ->
                edit(id) { it.copy(lastChecked = System.currentTimeMillis(), error = e.message ?: "Check failed") }
            }
            return result.map { get(id) ?: app }
        } finally {
            _checking.update { it - id }
        }
    }

    /** Checks every app, a few at a time. Returns how many have an update afterwards. */
    suspend fun checkAll(): Int {
        val ids = _apps.value.map { it.id }
        val gate = Semaphore(4)
        coroutineScope { ids.map { id -> async { gate.withPermit { check(id) } } }.awaitAll() }
        _lastCheck.value = System.currentTimeMillis()
        prefs.edit().putLong("lastCheck", _lastCheck.value).apply()
        reloadInstalled()
        return updatesNow().size
    }

    fun updatesNow(): List<TrackedApp> {
        val inst = _installed.value
        return _apps.value.filter { it.hasUpdate(inst[it.packageName]) && !it.flag("trackOnly") }
    }


    /** User-installed apps with a launcher icon, for linking an app installed elsewhere. */
    suspend fun launchableApps(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcher = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 || it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0 }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { it.packageName to it.loadLabel(pm).toString() }
            .sortedBy { it.second.lowercase() }
    }

    fun isInstalled(pkg: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(pkg, 0); true
    }.getOrDefault(false)

    private fun load(): List<TrackedApp> = runCatching {
        if (!file.exists()) return emptyList()
        JSONArray(file.readText()).objects().mapNotNull(TrackedApp::fromJson)
    }.getOrDefault(emptyList())

    /** One writer at a time, in order, so the newest list always lands last. */
    private val writer = Dispatchers.IO.limitedParallelism(1)
    private fun save() {
        val snapshot = _apps.value
        scope.launch(writer) {
            run {
                val text = JSONArray().apply { snapshot.forEach { put(it.toJson()) } }.toString()
                val tmp = File(file.parentFile, "apps.json.tmp")
                tmp.writeText(text)
                tmp.renameTo(file)
            }
        }
    }

    /** A plain list of the tracked links, one per line (for sharing or a backup). */
    fun exportText(): String = _apps.value.joinToString("\n") { it.url }
}
