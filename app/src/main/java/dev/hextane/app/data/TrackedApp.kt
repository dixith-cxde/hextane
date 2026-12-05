package dev.hextane.app.data

enum class SourceType(val label: String) {
    GitHub("GitHub"),
    GitLab("GitLab"),
    Codeberg("Codeberg"),
    Forgejo("Forgejo"),
    Bitbucket("Bitbucket"),
    SourceHut("SourceHut"),
    FDroid("F-Droid"),
    Html("Web page"),
}

data class TrackedApp(
    val id: String,
    val name: String,
    val url: String,
    val repo: String,
    val source: SourceType,
    val installedVersion: String?,
    /** Null until the first update check has run for this app. */
    val latestVersion: String?,
    val isPreRelease: Boolean = false,
    val options: Map<String, String> = emptyMap(),
) {
    val isInstalled: Boolean get() = installedVersion != null
    val hasUpdate: Boolean
        get() = installedVersion != null && latestVersion != null && installedVersion != latestVersion
}

/** Placeholder data until the source integrations land. */
object SampleApps {
    val all: List<TrackedApp> = listOf(
        sample("newpipe", "NewPipe", "TeamNewPipe/NewPipe", SourceType.GitHub, "0.27.1", "0.27.2"),
        sample("aurora", "Aurora Store", "AuroraOSS/AuroraStore", SourceType.GitLab, "4.6.1", "4.6.2"),
        sample("seal", "Seal", "JunkFood02/Seal", SourceType.GitHub, "1.13.1", "2.0.0-beta.4", pre = true),
        sample("fedilab", "Fedilab", "tom79/Fedilab", SourceType.Codeberg, "3.30.0", "3.30.0"),
        sample("aegis", "Aegis Authenticator", "beemdevelopment/Aegis", SourceType.GitHub, "3.2", "3.2"),
        sample("materialfiles", "Material Files", "zhanghai/MaterialFiles", SourceType.GitHub, "1.7.4", "1.7.4"),
        sample("breezy", "Breezy Weather", "breezy-weather/breezy-weather", SourceType.GitHub, null, "5.3.0"),
    )

    private fun sample(
        id: String,
        name: String,
        repo: String,
        source: SourceType,
        installed: String?,
        latest: String,
        pre: Boolean = false,
    ): TrackedApp {
        val host = when (source) {
            SourceType.GitLab -> "gitlab.com"
            SourceType.Codeberg -> "codeberg.org"
            else -> "github.com"
        }
        return TrackedApp(id, name, "https://$host/$repo", repo, source, installed, latest, pre)
    }
}
