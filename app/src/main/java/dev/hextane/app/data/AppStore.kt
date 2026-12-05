package dev.hextane.app.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/**
 * In-memory list of tracked apps. Swapped for a database once release checking lands;
 * screens only see [apps], so they won't need to change.
 */
object AppStore {
    private val _apps: SnapshotStateList<TrackedApp> = mutableStateListOf<TrackedApp>().apply {
        addAll(SampleApps.all)
    }
    val apps: List<TrackedApp> get() = _apps

    fun contains(url: String): Boolean = _apps.any { it.url.equals(url, ignoreCase = true) }

    /** Adds the app unless one with the same URL is already tracked. Returns true if added. */
    fun add(source: DetectedSource, name: String, options: Map<String, String>): Boolean {
        if (contains(source.url)) return false
        _apps.add(
            TrackedApp(
                id = source.url.lowercase(),
                name = name.ifBlank { source.suggestedName },
                url = source.url,
                repo = source.id,
                source = source.type,
                installedVersion = null,
                latestVersion = null,
                options = options,
            ),
        )
        return true
    }
}
