package de.ranger.alltube.fernseher

import android.content.ContextWrapper
import de.ranger.alltube.FakePrefs
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.HttpUrl
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Gegen einen nachgebauten Lounge-Server; [getan] hält „Bildschirm Befehl Video“ in der Reihenfolge fest, in der sie ankamen. */
class FernseherTest {
    private val server = MockWebServer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val getan = CopyOnWriteArrayList<String>()
    @Volatile private var stoerung: (String) -> MockResponse? = { null }

    /** Solange zu, steckt die App im Verbinden. */
    @Volatile private var tor = CountDownLatch(0)
    private val gesucht = CountDownLatch(1)

    private val tv = Tv("Wohnzimmer", "S1")
    private val a = Video("a", "A")
    private val b = Video("b", "B")
    private lateinit var f: Fernseher

    @Before fun an() {
        server.setDispatcher(object : Dispatcher() {
            override fun dispatch(r: RecordedRequest): MockResponse {
                val form = HttpUrl.parse("http://x/?" + r.body.readUtf8())!!
                val url = r.requestUrl
                if ("get_lounge_token" in r.path) return MockResponse().setBody("""{"screens":[{"loungeToken":"${form.queryParameter("screen_ids")}"}]}""")
                val rid = url.queryParameter("RID")
                if (rid == "1") return ("[[0,[\"c\",\"SID\"]],[1,[\"S\",\"GS\"]]]").let { MockResponse().setBody("${it.length}\n$it\n") }
                if (rid == "rpc") return MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
                val befehl = form.queryParameter("req0__sc")!!
                getan += listOfNotNull(url.queryParameter("loungeIdToken"), befehl, form.queryParameter("req0_videoId")).joinToString(" ")
                return stoerung(befehl) ?: MockResponse()
            }
        })
        server.start()
        f = Fernseher(ContextWrapper(null), FakePrefs(), scope, "${server.url("/")}") { gesucht.countDown(); tor.await(10, TimeUnit.SECONDS); emptyList() }
    }
    @After fun aus() { tor.countDown(); scope.cancel(); server.shutdown() }

    private fun bis(was: String, bedingung: () -> Boolean) {
        val ende = System.nanoTime() + 5_000_000_000
        while (!bedingung()) { assertTrue("$was: $getan", System.nanoTime() < ende); Thread.sleep(10) }
    }
    /** Nichts kommt mehr nach. */
    private fun ruhe() { var n: Int; do { n = getan.size; Thread.sleep(400) } while (n != getan.size) }
    private fun verbunden() { f.spielen(tv, a, 0); bis("verbunden") { "S1 setPlaylist a" in getan }; ruhe() }

    @Test fun spieltUndWechselt() {
        verbunden()
        f.naechstes(b)
        ruhe()
        assertEquals(listOf("S1 setPlaylist a", "S1 setPlaylist b"), getan)
        f.trennen()
        ruhe()
        assertEquals("S1 stopVideo", getan.last())
        assertNull(f.stand.value)
    }

    @Test fun trennenBeimVerbindenStartetNichts() {
        tor = CountDownLatch(1)
        f.spielen(tv, a, 0)
        gesucht.await()
        f.trennen()
        tor.countDown()
        ruhe()
        assertTrue("$getan", getan.none { "setPlaylist" in it })
        assertNull(f.stand.value)
    }

    @Test fun wechselBeimVerbindenGewinnt() {
        tor = CountDownLatch(1)
        f.spielen(tv, a, 0)
        gesucht.await()
        f.naechstes(b)
        Thread.sleep(100)
        tor.countDown()
        bis("gestartet") { getan.isNotEmpty() }
        ruhe()
        assertEquals("S1 setPlaylist b", getan.last())
        assertEquals("b", f.stand.value?.videoId)
    }

    @Test fun gleichNachDemTrennenNeuVerbinden() {
        verbunden()
        stoerung = { if (it == "stopVideo") MockResponse().setHeadersDelay(300, TimeUnit.MILLISECONDS) else null }
        f.trennen()
        Thread.sleep(100)
        f.spielen(tv, b, 0)
        ruhe()
        assertEquals("S1 setPlaylist b", getan.last())
        assertEquals("b", f.stand.value?.videoId)
    }

    @Test fun wechselAufEinenAnderenFernseher() {
        verbunden()
        f.spielen(Tv("Küche", "S2"), b, 0)
        ruhe()
        assertEquals("S2 setPlaylist b", getan.last())
        assertTrue("der alte hört auf: $getan", "S1 stopVideo" in getan)
        assertEquals("Küche", f.stand.value?.name)
    }

    @Test fun gescheiterterBefehlWirdGemeldet() {
        verbunden()
        stoerung = { MockResponse().setResponseCode(404) }
        f.pause()
        bis("getrennt") { f.stand.value == null }
        bis("gemeldet") { f.fehler.value }
    }
}
