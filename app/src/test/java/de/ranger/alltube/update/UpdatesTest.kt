package de.ranger.alltube.update

import android.content.ContextWrapper
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    private fun release(tag: String) = """{"tag_name":"$tag","body":"Neu\r\n","assets":[{"name":"x.txt","browser_download_url":"t","size":1},{"name":"AllTube.apk","browser_download_url":"u","size":7}]}"""
    @Test fun `nur Neueres`() {
        assertEquals(Update("2.1.0", 20100, "Neu", "u", 7), updateAus(release("v2.1.0"), 20000))
        assertNull(updateAus(release("v2.0.0"), 20000))
    }
    @Test fun `Tags des frueheren Forks zaehlen nicht`() = assertNull(updateAus(release("v3.11.0+st32.93"), 20000))
    @Test fun `eine Stoerung gilt nicht als neueste Version`() = runBlocking {
        val server = MockWebServer().apply { enqueue(MockResponse().setResponseCode(503)); enqueue(MockResponse().setBody(release("v2.0.0"))); enqueue(MockResponse().setBody(release("v2.1.0"))); start() }
        val u = Updates(ContextWrapper(null), 20000, this, "${server.url("/")}")
        assertFalse(u.pruefen())
        assertTrue(u.pruefen()); assertNull(u.stand.value)
        assertTrue(u.pruefen()); assertEquals("2.1.0", u.stand.value!!.update.version)
        server.shutdown()
    }
    @Test fun `Kaputtes zaehlt nicht`() { assertNull(updateAus("{}", 1)); assertNull(updateAus("<html>", 1)) }
}
