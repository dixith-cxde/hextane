package dev.hextane.app.data

import android.os.Build

/** Version strings as release tags and Android's versionName write them. */
object Versions {
    private val numbers = Regex("""\d+(?:\.\d+)*""")
    private val preTag = Regex("""(?i)(alpha|beta|rc|pre|preview|dev|nightly|canary|snapshot)[._-]?(\d*)""")

    fun normalize(v: String): String = v.trim().removePrefix("v").removePrefix("V").lowercase()

    /**
     * Compares two versions: "1.2.10" > "1.2.9", "2.0.0" > "2.0.0-beta.4", "beta.5" > "beta.4".
     * Null when either has no number to go by.
     */
    fun compare(a: String, b: String): Int? {
        val x = numbers.find(a)?.value?.split('.')?.map { it.toLongOrNull() ?: 0 } ?: return null
        val y = numbers.find(b)?.value?.split('.')?.map { it.toLongOrNull() ?: 0 } ?: return null
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        val pa = preTag.find(a); val pb = preTag.find(b)
        return when {
            pa == null && pb == null -> 0
            pa == null -> 1 // stable beats its own pre-release
            pb == null -> -1
            else -> (pa.groupValues[2].toLongOrNull() ?: 0).compareTo(pb.groupValues[2].toLongOrNull() ?: 0)
        }
    }

    fun isPreRelease(tag: String) = preTag.containsMatchIn(tag)

    /** First version-looking part of a file name: "app-v1.4.2-arm64.apk" -> "1.4.2". */
    fun fromFileName(name: String): String? =
        Regex("""\d+(?:\.\d+)+(?:[-_.]?(?:alpha|beta|rc)[._-]?\d*)?""", RegexOption.IGNORE_CASE).find(name)?.value
}

/** Picks a release and an APK from it, following an app's options. */
object ReleasePicker {

    data class Pick(val release: Release, val asset: Asset)

    fun pick(releases: List<Release>, options: Map<String, String>): Pick? {
        val pre = options["includePreReleases"]?.toBoolean() ?: false
        val fallback = options["fallbackToOlder"]?.toBoolean() ?: true
        val title = options["titleRegex"]?.takeIf { it.isNotBlank() }?.let { runCatching { Regex(it) }.getOrNull() }
        val candidates = releases
            .filter { pre || !it.prerelease }
            .filter { title == null || title.containsMatchIn(it.title) || title.containsMatchIn(it.tag) }
        for ((i, r) in candidates.withIndex()) {
            pickApk(r.assets, options)?.let { return Pick(r, it) }
            if (!fallback && i == 0) return null
        }
        return null
    }

    /** The APK for this phone from a release's files, or null when none fits. */
    fun pickApk(assets: List<Asset>, options: Map<String, String>): Asset? {
        val include = options["apkRegex"]?.takeIf { it.isNotBlank() }?.let { runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull() }
        val exclude = options["excludeRegex"]?.takeIf { it.isNotBlank() }?.let { runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull() }
        val matchDevice = options["matchDevice"]?.toBoolean() ?: true
        val apks = assets.filter { a ->
            val n = a.name.lowercase()
            (n.endsWith(".apk") || n.substringBefore('?').endsWith(".apk")) &&
                (include == null || include.containsMatchIn(a.name)) &&
                (exclude == null || !exclude.containsMatchIn(a.name))
        }
        if (apks.isEmpty()) return null
        if (!matchDevice) return apks.first()
        val scored = apks.map { it to abiScore(it.name) }.filter { it.second >= 0 }
        return scored.maxByOrNull { it.second }?.first
    }

    private val abiPatterns = mapOf(
        "arm64-v8a" to Regex("""(?i)(arm64|aarch64|armv8|arm-v8)"""),
        "armeabi-v7a" to Regex("""(?i)(armeabi|armv7|arm-v7|arm32|(?<![a-z0-9])arm(?![a-z0-9]))"""),
        "x86_64" to Regex("""(?i)(x86[_-]64|x64|amd64)"""),
        "x86" to Regex("""(?i)((?<![a-z0-9])x86(?![_-]?64)|i686)"""),
    )

    /** 3: built for this CPU, 2: universal, 1: another CPU this phone runs, -1: won't run here. */
    private fun abiScore(name: String): Int {
        val matched = abiPatterns.filterValues { it.containsMatchIn(name) }.keys
        if (matched.isEmpty()) return 2
        val abis = Build.SUPPORTED_ABIS.toList()
        if (abis.firstOrNull() in matched) return 3
        if (matched.any { it in abis }) return 1
        return -1
    }
}
