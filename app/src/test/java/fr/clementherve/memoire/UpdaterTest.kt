package fr.clementherve.memoire

import fr.clementherve.memoire.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun comparesVersionsNumerically() {
        assertTrue(Updater.isNewer("0.0.10", "0.0.9"))
        assertTrue(Updater.isNewer("v0.1.0", "0.0.4"))
        assertTrue(Updater.isNewer("1.0", "0.9.9"))
        assertFalse(Updater.isNewer("0.0.4", "0.0.4"))
        assertFalse(Updater.isNewer("0.0.3", "0.0.4"))
    }

    @Test
    fun parsesLatestRelease() {
        val json = """
            {"tag_name": "v0.0.5", "body": "\n### Ajouté\n- **Rappel actif** : `x`\n",
             "assets": [
               {"name": "notes.txt", "browser_download_url": "https://example.org/notes.txt"},
               {"name": "memoire-0.0.5.apk", "browser_download_url": "https://example.org/memoire-0.0.5.apk"}
             ]}
        """
        val release = Updater.parseRelease(json)
        assertEquals("0.0.5", release.version)
        assertEquals("https://example.org/memoire-0.0.5.apk", release.apkUrl)
        assertEquals("Ajouté\n- Rappel actif : x", release.notes)
    }
}
