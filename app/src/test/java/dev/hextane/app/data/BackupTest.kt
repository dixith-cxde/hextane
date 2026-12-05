package dev.hextane.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    // Shaped like Obtainium's export: settings per app as a JSON string.
    private val obtainium = """
        {"apps":[
          {"id":"com.junkfood.seal","url":"https://github.com/JunkFood02/Seal","author":"JunkFood02","name":"Seal",
           "additionalSettings":"{\"includePrereleases\":true,\"apkFilterRegEx\":\"preview\",\"invertAPKFilter\":true,\"trackOnly\":false}"},
          {"id":"org.fossify.notes","url":"https://f-droid.org/packages/org.fossify.notes","name":"Notes","additionalSettings":"{}"},
          {"id":"github.com/foo/bar","url":"https://github.com/foo/bar","name":"Bar"},
          {"id":"x","url":"","name":"Broken"}
        ],"settings":{}}
    """.trimIndent()

    @Test fun readsObtainiumExport() {
        val p = Backup.parse(obtainium, defaultPreReleases = false) as Backup.Parsed.Entries
        assertEquals("Obtainium", p.kind)
        assertEquals(3, p.entries.size)
        assertEquals(1, p.unreadable)

        val seal = p.entries[0]
        assertEquals(SourceType.GitHub, seal.source.type)
        assertEquals("Seal", seal.name)
        assertEquals("com.junkfood.seal", seal.packageName)
        assertEquals("true", seal.options["includePreReleases"])
        assertEquals("preview", seal.options["excludeRegex"]) // inverted filter = exclude

        assertEquals(SourceType.FDroid, p.entries[1].source.type)
        assertNull(p.entries[2].packageName) // Obtainium's placeholder id isn't a package
    }

    @Test fun readsBareArrayAndPlainLinks() {
        val arr = Backup.parse("""[{"id":"a.b","url":"https://github.com/a/b","name":"B"}]""", false) as Backup.Parsed.Entries
        assertEquals(1, arr.entries.size)
        val list = Backup.parse("https://github.com/a/b\nnot a link\nhttps://codeberg.org/c/d", true) as Backup.Parsed.Entries
        assertEquals(2, list.entries.size)
        assertEquals("true", list.entries[0].options["includePreReleases"])
    }

    @Test fun readsHextaneBackup() {
        val app = TrackedApp("x", "X", "https://github.com/a/b", "a/b", SourceType.GitHub, mapOf("k" to "v"), 1, packageName = "a.b")
        val json = """{"hextane":1,"apps":[${app.toJson()}]}"""
        val p = Backup.parse(json, false)
        assertTrue(p is Backup.Parsed.Hextane)
        assertEquals("a.b", (p as Backup.Parsed.Hextane).apps.single().packageName)
    }
}
