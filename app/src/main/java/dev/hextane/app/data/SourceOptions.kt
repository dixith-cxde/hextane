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

    private fun token(title: String = "Access token", hint: String = "Optional") =
        OptionSpec.Text("token", title, hint, secret = true)

    private fun instance(default: String) =
        OptionSpec.Text("instance", "Instance", default, default = default)

    /** Options that only make sense for one kind of source. */
    fun forSource(source: SourceType): List<OptionSpec> = when (source) {
        SourceType.GitHub -> listOf(
            preReleases,
            fallback,
            OptionSpec.Toggle(
                "verifyLatestTag", "Verify the \"latest\" tag",
                "Only trust the release GitHub marks as Latest, not just the newest by date", true,
            ),
            OptionSpec.Toggle(
                "useAssetDate", "Use asset upload time as release date",
                "Catches APKs re-uploaded to an existing release", false,
            ),
            OptionSpec.Choice("sortBy", "Sort releases by", listOf("Release date", "Tag name", "Smart (date, then tag)")),
            token("Personal access token", "Optional · lifts the 60 requests/hour limit"),
        )
        SourceType.GitLab -> listOf(
            instance("gitlab.com"),
            preReleases.copy(title = "Include upcoming releases", description = "Track releases flagged as upcoming or pre-release"),
            fallback,
            OptionSpec.Toggle(
                "useJobArtifacts", "Use CI job artifacts",
                "Look in pipeline artifacts when a release has no APK", false,
            ),
            token(hint = "Optional · needed for private projects"),
        )
        SourceType.Codeberg -> listOf(instance("codeberg.org"), preReleases, fallback, token())
        SourceType.Forgejo -> listOf(
            OptionSpec.Text("instance", "Instance", "git.example.org"),
            preReleases,
            fallback,
            token(hint = "Optional · for private repos"),
        )
        SourceType.Bitbucket -> listOf(
            OptionSpec.Text("versionRegex", "Version from file name (regex)", "e.g. v?(\\d+\\.\\d+\\.\\d+)"),
            OptionSpec.Toggle(
                "newestUpload", "Pick the newest upload",
                "Bitbucket has no releases, so APKs come from the Downloads area", true,
            ),
            token("App password", "Optional · for private repos"),
        )
        SourceType.SourceHut -> listOf(
            OptionSpec.Toggle(
                "includePreReleases", "Include pre-release tags",
                "Tags like -beta or -rc count as updates", false,
            ),
            token(),
        )
        SourceType.FDroid -> listOf(
            OptionSpec.Choice("repository", "Repository", listOf("F-Droid", "IzzyOnDroid", "Custom repository")),
            OptionSpec.Toggle(
                "suggestedOnly", "Suggested version only",
                "Skip builds the repository has not marked as suggested", true,
            ),
        )
        SourceType.Html -> listOf(
            OptionSpec.Text("apkLinkRegex", "APK link filter (regex)", "\\.apk$", default = "\\.apk$"),
            OptionSpec.Text("intermediateRegex", "Intermediate link (regex)", "Optional · follow a link first"),
            OptionSpec.Choice("versionFrom", "Read version from", listOf("Link text", "File name", "Page content")),
            OptionSpec.Toggle("followRedirects", "Follow redirects", "Needed for mirror and CDN links", true),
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
                OptionSpec.Choice("versionDetection", "Version detection", listOf("Standard (from tag)", "Release date", "None")),
                OptionSpec.Toggle("trackOnly", "Track only", "Notify about new releases without installing", false),
                OptionSpec.Toggle("backgroundUpdates", "Update in background", "Install on unmetered networks", true),
            ),
        ),
    )

    fun defaultsFor(source: SourceType): Map<String, String> =
        (forSource(source) + common.flatMap { it.options }).associate { it.key to it.defaultValue }
}
