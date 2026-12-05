package dev.hextane.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads files people bring in:
 * - a Hextane backup ({"hextane": 1, "apps": [...]}),
 * - an Obtainium export (Settings → Export in Obtainium: {"apps": [...], "settings": {...}},
 *   or a bare array from older versions),
 * - or plain text with one link per line.
 */
object Backup {

    sealed interface Parsed {
        data class Hextane(val apps: List<TrackedApp>) : Parsed
        /** New apps to add: where from, name, options and (when Obtainium knew it) the package. */
        data class Entries(val kind: String, val entries: List<Entry>, val unreadable: Int) : Parsed
    }

    data class Entry(val source: DetectedSource, val name: String, val options: Map<String, String>, val packageName: String?)

    private val packagePattern = Regex("""^[a-zA-Z][\w]*(\.[a-zA-Z_][\w]*)+$""")

    fun parse(text: String, defaultPreReleases: Boolean): Parsed {
        val t = text.trim()
        val root: Any? = runCatching { if (t.startsWith("[")) JSONArray(t) else if (t.startsWith("{")) JSONObject(t) else null }.getOrNull()
        if (root is JSONObject && root.has("hextane")) {
            return Parsed.Hextane(root.optJSONArray("apps").objects().mapNotNull(TrackedApp::fromJson))
        }
        val obtainium = when (root) {
            is JSONObject -> root.optJSONArray("apps")
            is JSONArray -> root
            else -> null
        }
        if (obtainium != null) {
            var bad = 0
            val entries = obtainium.objects().mapNotNull { o ->
                fromObtainium(o, defaultPreReleases).also { if (it == null) bad++ }
            }
            return Parsed.Entries("Obtainium", entries, bad)
        }
        // Plain list of links.
        val lines = t.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val entries = lines.mapNotNull { SourceDetector.detect(it) }.distinctBy { it.url }.map {
            Entry(it, it.suggestedName, SourceOptions.defaultsFor(it.type, defaultPreReleases), null)
        }
        return Parsed.Entries("list", entries, lines.size - entries.size)
    }

    /** One Obtainium app: its link, name, package and the settings that map onto Hextane's. */
    private fun fromObtainium(o: JSONObject, defaultPre: Boolean): Entry? {
        val url = o.optString("url").ifBlank { return null }
        val source = SourceDetector.detect(url) ?: return null
        // Obtainium keeps per-app settings as a JSON string.
        val extra = runCatching {
            when (val a = o.opt("additionalSettings")) {
                is JSONObject -> a
                is String -> JSONObject(a)
                else -> JSONObject()
            }
        }.getOrDefault(JSONObject())
        val options = SourceOptions.defaultsFor(source.type, defaultPre).toMutableMap()
        if (extra.has("includePrereleases")) options["includePreReleases"] = extra.optBoolean("includePrereleases").toString()
        if (extra.has("fallbackToOlderReleases")) options["fallbackToOlder"] = extra.optBoolean("fallbackToOlderReleases").toString()
        if (extra.optBoolean("trackOnly")) options["trackOnly"] = "true"
        extra.optString("filterReleaseTitlesByRegEx").takeIf { it.isNotBlank() }?.let { options["titleRegex"] = it }
        extra.optString("apkFilterRegEx").takeIf { it.isNotBlank() }?.let {
            if (extra.optBoolean("invertAPKFilter")) options["excludeRegex"] = it else options["apkRegex"] = it
        }
        val pkg = o.optString("id").takeIf { packagePattern.matches(it) }
        val name = o.optString("name").ifBlank { source.suggestedName }
        return Entry(source, name, options, pkg)
    }
}
