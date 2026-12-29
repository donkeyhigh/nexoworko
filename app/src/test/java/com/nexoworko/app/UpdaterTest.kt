package com.nexoworko.app

import com.nexoworko.app.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    private val base = "https://github.com/donkeyhigh/nexoworko/releases/download/v1.2.0/nexoworko-1.2.0.apk"
    private fun release(url: String = base, extra: String = "") =
        """{"tag_name":"v1.2.0","body":" Notes ","id":1,$extra"assets":[{"name":"notes.txt","browser_download_url":"x"},{"name":"nexoworko-1.2.0.apk","size":5,"digest":"sha256:ABC","browser_download_url":"$url"}]}"""

    @Test fun `reads a release`() {
        val r = Updater.parse(release())!!
        assertEquals(listOf("1.2.0", "Notes", base, 5L, "abc"), listOf(r.version, r.notes, r.url, r.size, r.sha256))
    }

    @Test fun `ignores drafts, previews and files from elsewhere`() {
        assertNull(Updater.parse(release(extra = """"draft":true,""")))
        assertNull(Updater.parse(release(extra = """"prerelease":true,""")))
        assertNull(Updater.parse(release(url = "https://example.com/nexoworko.apk")))
        assertNull(Updater.parse("""{"tag_name":"v2"}"""))
    }

    @Test fun `compares versions as numbers`() {
        assertTrue(Updater.isNewer("1.10.0", "1.9.0"))
        assertTrue(Updater.isNewer("2.0", "1.9.9"))
        assertTrue(Updater.isNewer("1.1.1", "1.1"))
        assertFalse(Updater.isNewer("1.1.0", "1.1.0"))
        assertFalse(Updater.isNewer("1.1", "1.1.0-debug"))
        assertFalse(Updater.isNewer("1.0.9", "1.1.0"))
    }
}
