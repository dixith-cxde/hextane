package dev.hextane.app.data

/** One setting shown on the Add app page. Values are stored as strings keyed by [key]. */
sealed interface OptionSpec {
    val key: String
    val title: String
    val defaultValue: String

    data class Toggle(
        override val key: String,
        override val title: String,
        val description: String,
        val default: Boolean,
    ) : OptionSpec {
        override val defaultValue: String get() = default.toString()
    }

    data class Text(
        override val key: String,
        override val title: String,
        val placeholder: String,
        val default: String = "",
        val secret: Boolean = false,
    ) : OptionSpec {
        override val defaultValue: String get() = default
    }

    data class Choice(
        override val key: String,
        override val title: String,
        val choices: List<String>,
    ) : OptionSpec {
        override val defaultValue: String get() = choices.first()
    }
}

data class OptionGroup(val title: String, val options: List<OptionSpec>)

object SourceOptions {

    private val preReleases = OptionSpec.Toggle(
        "includePreReleases", "Include pre-releases",
        "Also track releases marked as pre-release, beta or rc", false,
    )
    private val fallback = OptionSpec.Toggle(
        "fallbackToOlder", "Fallback to older releases",
        "If the newest release has no usable APK, use the newest one that does", true,
    )

    /** Options that only make sense for one kind of source. No tokens: public sources only. */
    fun forSource(source: SourceType): List<OptionSpec> = when (source) {
        SourceType.GitHub, SourceType.Codeberg, SourceType.Forgejo -> listOf(preReleases, fallback)
        SourceType.GitLab -> listOf(
            preReleases.copy(title = "Include upcoming releases", description = "Track releases flagged as upcoming or pre-release"),
            fallback,
        )
        SourceType.Bitbucket -> listOf(
            preReleases.copy(description = "Count files named -beta, -rc and similar as updates"),
        )
        SourceType.FDroid -> listOf(
            preReleases.copy(
                title = "Include unstable builds",
                description = "Also offer builds newer than the repository's suggested version",
            ),
        )
        SourceType.Html -> listOf(
            OptionSpec.Text("apkLinkRegex", "APK link filter (regex)", "\\.apk(\\?|$)"),
            preReleases.copy(description = "Count links named -beta, -rc and similar as updates"),
        )
    }

    /** Options shared by every source. */
    val common: List<OptionGroup> = listOf(
        OptionGroup(
            "Filters",
            listOf(
                OptionSpec.Text("titleRegex", "Filter release titles (regex)", "e.g. ^v\\d"),
                OptionSpec.Text("apkRegex", "Filter APKs (regex)", "e.g. arm64|universal"),
                OptionSpec.Text("excludeRegex", "Exclude APKs (regex)", "e.g. debug|unsigned"),
                OptionSpec.Toggle(
                    "matchDevice", "Match this device",
                    "Pick the APK built for this phone's CPU", true,
                ),
            ),
        ),
        OptionGroup(
            "Install and updates",
            listOf(
                OptionSpec.Toggle("trackOnly", "Track only", "Show new releases without offering to install them", false),
            ),
        ),
    )

    fun defaultsFor(source: SourceType, preReleases: Boolean = false): Map<String, String> =
        (forSource(source) + common.flatMap { it.options }).associate { it.key to it.defaultValue } +
            ("includePreReleases" to preReleases.toString())
}
