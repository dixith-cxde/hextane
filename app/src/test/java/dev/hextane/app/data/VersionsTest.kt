package dev.hextane.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {
    private fun gt(a: String, b: String) = (Versions.compare(a, b) ?: 0) > 0

    @Test fun numericParts() {
        assertTrue(gt("1.2.10", "1.2.9"))
        assertTrue(gt("v2.0", "1.99.99"))
        assertEquals(0, Versions.compare("v1.2.0", "1.2"))
    }

    @Test fun preReleasesSortBeforeStable() {
        assertTrue(gt("2.0.0", "2.0.0-beta.4"))
        assertTrue(gt("2.0.0-beta.5", "2.0.0-beta.4"))
        assertFalse(gt("2.0.0-rc1", "2.0.0"))
        assertTrue(Versions.isPreRelease("v2.0.0-alpha.5"))
        assertFalse(Versions.isPreRelease("v2.0.0"))
    }

    @Test fun noNumbersMeansUnknown() {
        assertNull(Versions.compare("nightly", "1.0"))
    }

    @Test fun versionFromFileName() {
        assertEquals("1.4.2", Versions.fromFileName("app-v1.4.2-arm64.apk"))
        assertEquals("3.0-beta2", Versions.fromFileName("thing_3.0-beta2.apk"))
    }

    private fun app(latest: String, installedTag: String? = null, installedVer: String? = null, vc: Long? = null) = TrackedApp(
        id = "x", name = "X", url = "https://github.com/a/b", repo = "a/b", source = SourceType.GitHub,
        options = emptyMap(), addedAt = 0, packageName = "a.b",
        installedTag = installedTag, installedVersionName = installedVer,
        latest = Release(latest, latest, "", 0, false, "", emptyList(), vc),
        latestAsset = Asset("b.apk", "https://example/b.apk", 1),
    )

    @Test fun updateDetection() {
        // Plain version names.
        assertTrue(app("v1.3.0").hasUpdate(InstalledInfo("1.2.0", 12, "X")))
        assertFalse(app("v1.2.0").hasUpdate(InstalledInfo("1.2.0", 12, "X")))
        // Installed by Hextane: tags compare exactly, whatever the versionName looks like.
        assertFalse(app("release-7", "release-7", "build 7").hasUpdate(InstalledInfo("build 7", 7, "X")))
        assertTrue(app("release-8", "release-7", "build 7").hasUpdate(InstalledInfo("build 7", 7, "X")))
        // F-Droid: version codes win.
        assertTrue(app("1.7.0", vc = 13).hasUpdate(InstalledInfo("1.5.0", 11, "X")))
        assertFalse(app("1.7.0", vc = 13).hasUpdate(InstalledInfo("1.7.0", 13, "X")))
        // Not installed: never an "update".
        assertFalse(app("v9").hasUpdate(null))
    }
}

class ReleasePickerTest {
    private fun rel(tag: String, pre: Boolean, vararg files: String) =
        Release(tag, tag, "", 0, pre, "", files.map { Asset(it, "https://x/$it", 1) })

    private val releases = listOf(
        rel("v2.0.0-beta", true, "app-2.0.0-beta.apk"),
        rel("v1.9.0", false, "notes.txt"),
        rel("v1.8.0", false, "app-1.8.0-debug.apk", "app-1.8.0.apk"),
    )

    @Test fun skipsPreReleasesAndFallsBack() {
        val pick = ReleasePicker.pick(releases, mapOf("excludeRegex" to "debug", "matchDevice" to "false"))!!
        assertEquals("v1.8.0", pick.release.tag)
        assertEquals("app-1.8.0.apk", pick.asset.name)
    }

    @Test fun includesPreReleasesWhenAsked() {
        val pick = ReleasePicker.pick(releases, mapOf("includePreReleases" to "true", "matchDevice" to "false"))!!
        assertEquals("v2.0.0-beta", pick.release.tag)
    }

    @Test fun noFallbackMeansNewestOnly() {
        assertNull(ReleasePicker.pick(releases, mapOf("fallbackToOlder" to "false", "matchDevice" to "false")))
    }
}
