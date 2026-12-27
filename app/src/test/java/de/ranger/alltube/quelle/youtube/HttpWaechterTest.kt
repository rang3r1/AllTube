package de.ranger.alltube.quelle.youtube

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HttpWaechterTest {
    private val server = MockWebServer()
    private val waechter = HttpWaechter()
    private val client = OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor(waechter).build()
    @After fun zu() = server.shutdown()

    private fun rufe(antwort: MockResponse, pfad: String = "/youtubei/v1/like/like") {
        server.enqueue(antwort)
        runCatching { client.newCall(Request.Builder().url(server.url(pfad)).build()).execute().close() }
    }

    @Test fun merktSichAblehnungUndVergisstSieNachErfolg() {
        rufe(MockResponse().setResponseCode(403))
        assertEquals("HTTP 403", waechter.fehler?.message)
        rufe(MockResponse())
        assertNull(waechter.fehler)
    }
    @Test fun merktSichVerbindungsabbruch() {
        rufe(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertNotNull(waechter.fehler)
    }
    /** Läuft neben den Listen her und darf deren Ergebnis nicht verfälschen. */
    @Test fun fremdeAnfragenZaehlenNicht() {
        rufe(MockResponse().setResponseCode(500), "/api/skipSegments")
        assertNull(waechter.fehler)
        rufe(MockResponse().setResponseCode(500))
        rufe(MockResponse(), "/api/skipSegments")
        assertNotNull(waechter.fehler)
    }
}
