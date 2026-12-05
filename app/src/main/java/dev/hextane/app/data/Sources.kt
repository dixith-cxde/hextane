package dev.hextane.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime

/**
 * Reads releases from each kind of source through its public API. Nothing here needs an account
 * or a key: only public repositories and F-Droid style repositories are supported.
 */
object Sources {

    suspend fun releases(source: SourceType, url: String, repo: String, options: Map<String, String>): List<Release> {
        val host = URI(url).host
        return when (source) {
            SourceType.GitHub -> github(repo)
            SourceType.GitLab -> gitlab(host, repo)
            SourceType.Codeberg, SourceType.Forgejo -> gitea(host, repo)
            SourceType.FDroid -> fdroid(fdroidBase(host), repo, options)
            SourceType.Bitbucket -> bitbucket(repo)
            SourceType.Html -> html(url, options)
        }
    }

    fun fdroidBase(host: String) =
        if (host == "apt.izzysoft.de") "https://apt.izzysoft.de/fdroid" else "https://f-droid.org"

    // GitHub: /releases lists pre-releases too (drafts are hidden from anonymous callers).
    private suspend fun github(repo: String): List<Release> {
        val json = JSONArray(Http.get("https://api.github.com/repos/$repo/releases?per_page=30", "application/vnd.github+json"))
        return json.objects().filterNot { it.optBoolean("draft") }.map { r ->
            Release(
                tag = r.optString("tag_name"),
                title = r.optString("name").ifBlank { r.optString("tag_name") },
                notes = r.optString("body").trim().takeUnless { it == "null" }.orEmpty(),
                date = time(r.optString("published_at")) ?: time(r.optString("created_at")) ?: 0,
                prerelease = r.optBoolean("prerelease"),
                pageUrl = r.optString("html_url"),
                assets = r.optJSONArray("assets").objects().map {
                    Asset(it.optString("name"), it.optString("browser_download_url"), it.optLong("size", -1), sha256Of(it))
                },
            )
        }
    }

    /** GitHub's "digest": "sha256:<hex>" (null for files uploaded before mid-2025). */
    fun sha256Of(asset: JSONObject): String? =
        asset.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase()

    private suspend fun gitlab(host: String, repo: String): List<Release> {
        val id = URLEncoder.encode(repo, "UTF-8")
        val json = JSONArray(Http.get("https://$host/api/v4/projects/$id/releases?per_page=30"))
        return json.objects().map { r ->
            val tag = r.optString("tag_name")
            Release(
                tag = tag,
                title = r.optString("name").ifBlank { tag },
                notes = r.optString("description").trim().takeUnless { it == "null" }.orEmpty(),
                date = time(r.optString("released_at")) ?: time(r.optString("created_at")) ?: 0,
                prerelease = r.optBoolean("upcoming_release") || Versions.isPreRelease(tag),
                pageUrl = r.optJSONObject("_links")?.optString("self") ?: "https://$host/$repo/-/releases/$tag",
                assets = r.optJSONObject("assets")?.optJSONArray("links").objects().map {
                    val link = it.optString("direct_asset_url").ifBlank { it.optString("url") }
                    Asset(it.optString("name").ifBlank { link.substringAfterLast('/') }, link, -1)
                },
            )
        }
    }

    /** Codeberg, Forgejo and Gitea share the same API. */
    private suspend fun gitea(host: String, repo: String): List<Release> {
        val json = JSONArray(Http.get("https://$host/api/v1/repos/$repo/releases?limit=30"))
        return json.objects().filterNot { it.optBoolean("draft") }.map { r ->
            Release(
                tag = r.optString("tag_name"),
                title = r.optString("name").ifBlank { r.optString("tag_name") },
                notes = r.optString("body").trim(),
                date = time(r.optString("published_at")) ?: time(r.optString("created_at")) ?: 0,
                prerelease = r.optBoolean("prerelease"),
                pageUrl = r.optString("html_url"),
                assets = r.optJSONArray("assets").objects().map {
                    Asset(it.optString("name"), it.optString("browser_download_url"), it.optLong("size", -1))
                },
            )
        }
    }

    /**
     * F-Droid and IzzyOnDroid: the package API lists the builds; each APK sits at
     * repo/<package>_<versionCode>.apk. Builds newer than the "suggested" one count as pre-releases.
     */
    private suspend fun fdroid(base: String, pkg: String, options: Map<String, String>): List<Release> {
        val json = try {
            JSONObject(Http.get("$base/api/v1/packages/$pkg"))
        } catch (e: SourceException) {
            if (e.message?.startsWith("Not found") == true) throw SourceException("$pkg isn't in this repository")
            throw e
        }
        val suggested = json.optLong("suggestedVersionCode", Long.MAX_VALUE)
        return json.optJSONArray("packages").objects().map { p ->
            val vc = p.optLong("versionCode")
            val name = p.optString("versionName")
            Release(
                tag = name,
                title = name,
                notes = "",
                date = 0,
                prerelease = vc > suggested,
                pageUrl = if (base.contains("izzysoft")) "$base/index/apk/$pkg" else "$base/packages/$pkg",
                assets = listOf(Asset("${pkg}_$vc.apk", "$base/repo/${pkg}_$vc.apk", -1)),
                versionCode = vc,
            )
        }.sortedByDescending { it.versionCode }
    }

    /** Bitbucket has no releases; APKs live in the repository's Downloads area. */
    private suspend fun bitbucket(repo: String): List<Release> {
        val json = JSONObject(Http.get("https://api.bitbucket.org/2.0/repositories/$repo/downloads?pagelen=50"))
        return json.optJSONArray("values").objects()
            .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
            .map { d ->
                val name = d.optString("name")
                val tag = Versions.fromFileName(name) ?: name.removeSuffix(".apk")
                Release(
                    tag = tag, title = name, notes = "",
                    date = time(d.optString("created_on")) ?: 0,
                    prerelease = Versions.isPreRelease(name),
                    pageUrl = "https://bitbucket.org/$repo/downloads/",
                    assets = listOf(Asset(name, d.optJSONObject("links")?.optJSONObject("self")?.optString("href").orEmpty(), d.optLong("size", -1))),
                )
            }
            .sortedByDescending { it.date }
    }

    /** Any page that links to APKs: each link is a "release", newest version first. */
    private suspend fun html(url: String, options: Map<String, String>): List<Release> {
        val page = Http.get(url, accept = "text/html,*/*", cache = false)
        val filter = runCatching { Regex(options["apkLinkRegex"]?.ifBlank { null } ?: """\.apk(\?|$)""", RegexOption.IGNORE_CASE) }
            .getOrElse { Regex("""\.apk""") }
        val base = URL(url)
        val links = Regex("""href\s*=\s*["']([^"'#]+)["']""", RegexOption.IGNORE_CASE).findAll(page)
            .map { it.groupValues[1].replace("&amp;", "&") }
            .mapNotNull { runCatching { URL(base, it).toString() }.getOrNull() }
            .filter { filter.containsMatchIn(it) }
            .distinct()
            .toList()
        val releases = links.map { link ->
            val file = link.substringBefore('?').substringAfterLast('/')
            val tag = Versions.fromFileName(file) ?: file.removeSuffix(".apk")
            Release(tag, file, "", 0, Versions.isPreRelease(file), url, listOf(Asset(file.ifBlank { "app.apk" }, link, -1)))
        }
        // Newest version first where the names carry one; otherwise keep page order.
        return releases.sortedWith { a, b -> Versions.compare(b.tag, a.tag) ?: 0 }
    }

    private fun time(s: String?): Long? {
        if (s.isNullOrBlank() || s == "null") return null
        return runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
    }

    /** Places an app's icon usually lives in its repository, tried in order. */
    private val iconPaths = listOf(
        "fastlane/metadata/android/en-US/images/icon.png",
        "metadata/en-US/images/icon.png",
        "app/src/main/ic_launcher-playstore.png",
        "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
        "app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp",
        "app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png",
        "app/src/main/res/mipmap-xxhdpi/ic_launcher.png",
        "app/src/main/res/mipmap-xxhdpi/ic_launcher.webp",
        "android/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
        "app/src/main/res/mipmap-xhdpi/ic_launcher.png",
    )

    /** Where to look for the app's icon on its source, best guess first. */
    suspend fun iconCandidates(app: TrackedApp): List<String> {
        val host = runCatching { URI(app.url).host }.getOrNull() ?: return emptyList()
        return when (app.source) {
            SourceType.GitHub -> iconPaths.map { "https://raw.githubusercontent.com/${app.repo}/HEAD/$it" }
            SourceType.GitLab -> iconPaths.map { "https://$host/${app.repo}/-/raw/HEAD/$it" }
            SourceType.Codeberg, SourceType.Forgejo -> {
                val info = runCatching { JSONObject(Http.get("https://$host/api/v1/repos/${app.repo}")) }.getOrNull()
                val branch = info?.optString("default_branch")?.ifBlank { null } ?: "main"
                listOfNotNull(info?.optString("avatar_url")?.takeIf { it.startsWith("http") }) +
                    iconPaths.map { "https://$host/${app.repo}/raw/branch/$branch/$it" }
            }
            SourceType.FDroid -> {
                val base = fdroidBase(host)
                val vc = app.latest?.versionCode
                listOfNotNull(
                    "$base/repo/${app.repo}/en-US/icon.png",
                    vc?.let { "$base/repo/icons-640/${app.repo}.$it.png" },
                    vc?.let { "$base/repo/icons-480/${app.repo}.$it.png" },
                )
            }
            SourceType.Bitbucket -> emptyList()
            SourceType.Html -> listOf("https://$host/apple-touch-icon.png", "https://$host/favicon.png")
        }
    }
}
