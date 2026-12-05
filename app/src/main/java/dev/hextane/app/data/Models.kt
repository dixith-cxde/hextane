package dev.hextane.app.data

import org.json.JSONArray
import org.json.JSONObject

enum class SourceType(val label: String) {
    GitHub("GitHub"),
    GitLab("GitLab"),
    Codeberg("Codeberg"),
    Forgejo("Forgejo / Gitea"),
    Bitbucket("Bitbucket"),
    FDroid("F-Droid"),
    Html("Web page"),
}

/**
 * One downloadable file of a release. [size] is -1 when the source doesn't say; [sha256] is the
 * checksum the source published (GitHub does for newer uploads), checked after downloading.
 */
data class Asset(val name: String, val url: String, val size: Long, val sha256: String? = null) {
    fun toJson(): JSONObject = JSONObject().put("name", name).put("url", url).put("size", size).putOpt("sha256", sha256)

    companion object {
        fun fromJson(o: JSONObject) = Asset(o.optString("name"), o.optString("url"), o.optLong("size", -1), o.optString("sha256").ifBlank { null })
    }
}

/** A release as the source reports it, newest first in lists. */
data class Release(
    val tag: String,
    val title: String,
    val notes: String,
    /** Epoch millis, 0 when unknown. */
    val date: Long,
    val prerelease: Boolean,
    val pageUrl: String,
    val assets: List<Asset>,
    /** F-Droid only: the build's version code, which beats comparing names. */
    val versionCode: Long? = null,
) {
    /** "v1.2.3" -> "1.2.3", for display. */
    val version: String get() = tag.removePrefix("v").removePrefix("V")

    fun toJson(): JSONObject = JSONObject()
        .put("tag", tag).put("title", title).put("notes", notes.take(6_000)).put("date", date)
        .put("pre", prerelease).put("page", pageUrl).put("vc", versionCode ?: -1L)
        .put("assets", JSONArray().apply {
            assets.forEach { put(it.toJson()) }
        })

    companion object {
        fun fromJson(o: JSONObject) = Release(
            tag = o.optString("tag"),
            title = o.optString("title"),
            notes = o.optString("notes"),
            date = o.optLong("date"),
            prerelease = o.optBoolean("pre"),
            pageUrl = o.optString("page"),
            assets = o.optJSONArray("assets").objects().map(Asset::fromJson),
            versionCode = o.optLong("vc", -1).takeIf { it >= 0 },
        )
    }
}

/** What Android reports for an installed package. */
data class InstalledInfo(val versionName: String, val versionCode: Long, val label: String)

/** An app the user tracks. Persisted as JSON by [AppStore]; nothing is preloaded. */
data class TrackedApp(
    val id: String,
    val name: String,
    val url: String,
    /** owner/repo, package name or page path. */
    val repo: String,
    val source: SourceType,
    val options: Map<String, String>,
    val addedAt: Long,
    /** Known once the app is installed through Hextane, linked by hand, or up front for F-Droid. */
    val packageName: String? = null,
    /** The release tag Hextane last installed, and the versionName Android reported right after. */
    val installedTag: String? = null,
    val installedVersionName: String? = null,
    /** Newest release (by the app's options) that has a usable APK. */
    val latest: Release? = null,
    val latestAsset: Asset? = null,
    /** Recent releases, pre-releases included, so any of them can be installed by hand. */
    val releases: List<Release> = emptyList(),
    val lastChecked: Long = 0,
    val error: String? = null,
) {
    fun option(key: String): String? = options[key]
    fun flag(key: String, default: Boolean = false): Boolean = options[key]?.toBooleanStrictOrNull() ?: default
    val includePreReleases: Boolean get() = flag("includePreReleases")

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("url", url).put("repo", repo).put("source", source.name)
        .put("options", JSONObject(options as Map<*, *>))
        .put("addedAt", addedAt)
        .putOpt("pkg", packageName).putOpt("itag", installedTag).putOpt("iver", installedVersionName)
        .putOpt("latest", latest?.toJson())
        .putOpt("asset", latestAsset?.toJson())
        .put("releases", JSONArray().apply { releases.forEach { put(it.toJson()) } })
        .put("checked", lastChecked).putOpt("error", error)

    companion object {
        fun fromJson(o: JSONObject): TrackedApp? = runCatching {
            val opts = o.optJSONObject("options")
            TrackedApp(
                id = o.getString("id"),
                name = o.getString("name"),
                url = o.getString("url"),
                repo = o.getString("repo"),
                source = SourceType.valueOf(o.getString("source")),
                options = opts?.keys()?.asSequence()?.associateWith { opts.optString(it) }.orEmpty(),
                addedAt = o.optLong("addedAt"),
                packageName = o.optString("pkg").ifBlank { null },
                installedTag = o.optString("itag").ifBlank { null },
                installedVersionName = o.optString("iver").ifBlank { null },
                latest = o.optJSONObject("latest")?.let(Release::fromJson),
                latestAsset = o.optJSONObject("asset")?.let(Asset::fromJson),
                releases = o.optJSONArray("releases").objects().map(Release::fromJson),
                lastChecked = o.optLong("checked"),
                error = o.optString("error").ifBlank { null },
            )
        }.getOrNull()
    }
}

/** Where an app stands, from its latest release and what is installed. */
enum class AppStatus { Update, Installed, NotInstalled }

fun TrackedApp.status(installed: InstalledInfo?): AppStatus = when {
    installed == null -> AppStatus.NotInstalled
    hasUpdate(installed) -> AppStatus.Update
    else -> AppStatus.Installed
}

fun TrackedApp.hasUpdate(installed: InstalledInfo?): Boolean {
    val l = latest ?: return false
    installed ?: return false
    if (latestAsset == null) return false
    l.versionCode?.let { return it > installed.versionCode }
    // Installed by Hextane and untouched since: compare release tags, which is exact.
    if (installedTag != null && installedVersionName == installed.versionName) {
        if (l.tag == installedTag) return false
        return Versions.compare(l.tag, installedTag)?.let { it > 0 } ?: true
    }
    return Versions.compare(l.tag, installed.versionName)?.let { it > 0 }
        ?: (Versions.normalize(l.tag) != Versions.normalize(installed.versionName))
}

internal fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
