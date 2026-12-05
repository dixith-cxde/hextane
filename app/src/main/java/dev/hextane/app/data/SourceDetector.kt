package dev.hextane.app.data

import java.net.URI

data class DetectedSource(
    val type: SourceType,
    /** Normalized URL the app will be tracked by. */
    val url: String,
    /** Human-readable id: owner/repo, package name or page path. */
    val id: String,
    /** Best guess at the app name, from the repo or package name. */
    val suggestedName: String,
)

object SourceDetector {

    fun detect(input: String): DetectedSource? {
        // Shared text often wraps the link in a sentence: take the first URL-looking word.
        val raw = input.trim().split(Regex("\\s+")).firstOrNull { it.contains("://") || it.contains('.') }
            ?.trimEnd('.', ',', ')', ']') ?: return null
        if (raw.isEmpty()) return null
        val withScheme = if (raw.contains("://")) raw else "https://$raw"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
        if (!host.contains('.')) return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }

        return when {
            host == "github.com" -> repo(SourceType.GitHub, host, segments.take(2))
            host == "codeberg.org" -> repo(SourceType.Codeberg, host, segments.take(2))
            host == "bitbucket.org" -> repo(SourceType.Bitbucket, host, segments.take(2))
            // SourceHut has no release API, but its refs page links every artifact.
            host == "git.sr.ht" && segments.size >= 2 -> DetectedSource(
                SourceType.Html,
                "https://git.sr.ht/${segments[0]}/${segments[1]}/refs",
                "${segments[0]}/${segments[1]}",
                prettify(segments[1]),
            )
            host == "gitlab.com" || host.startsWith("gitlab.") ->
                // GitLab allows nested groups; everything before "/-/" is the project path.
                repo(SourceType.GitLab, host, segments.takeWhile { it != "-" })
            host == "f-droid.org" || host == "apt.izzysoft.de" -> fdroid(host, segments)
            host.startsWith("git.") || host.contains("gitea") || host.contains("forgejo") ->
                repo(SourceType.Forgejo, host, segments.take(2))
            else -> DetectedSource(
                type = SourceType.Html,
                url = withScheme,
                id = host + uri.path.orEmpty().trimEnd('/'),
                suggestedName = host.substringBefore('.').replaceFirstChar { it.uppercase() },
            )
        }
    }

    private fun repo(type: SourceType, host: String, path: List<String>): DetectedSource? {
        if (path.size < 2) return null
        val id = path.joinToString("/") { it.removeSuffix(".git") }
        return DetectedSource(type, "https://$host/$id", id, prettify(path.last().removeSuffix(".git")))
    }

    private fun fdroid(host: String, segments: List<String>): DetectedSource? {
        val packageName = segments.lastOrNull { it.count { c -> c == '.' } >= 1 } ?: return null
        return DetectedSource(
            SourceType.FDroid,
            "https://$host/packages/$packageName",
            packageName,
            prettify(packageName.substringAfterLast('.')),
        )
    }

    private fun prettify(slug: String): String = slug
        .replace('-', ' ')
        .replace('_', ' ')
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
}
