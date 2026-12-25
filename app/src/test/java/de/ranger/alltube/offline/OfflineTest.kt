package de.ranger.alltube.offline

import de.ranger.alltube.antwort
import de.ranger.alltube.format
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.youtube.Antwort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class OfflineTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer()
    private val bild = ByteArray(300_000) { (it % 251).toByte() }
    private val ton = ByteArray(50_000) { (it % 13).toByte() }
    private val anfragen = CopyOnWriteArrayList<String>()

    /** Antwortet statt der Datei, solange sie etwas liefert. */
    @Volatile private var stoerung: () -> MockResponse? = { null }
    private val video = Video("abc", "Titel", "Kanal", 60_000)

    @Before fun an() {
        server.setDispatcher(object : Dispatcher() {
            override fun dispatch(r: RecordedRequest): MockResponse {
                val daten = if ("bild" in r.path) bild else ton
                anfragen += "${r.path} ${r.getHeader("Range")}"
                stoerung()?.let { return it }
                val von = r.getHeader("Range")!!.substringAfter('=').substringBefore('-').toInt()
                if (von >= daten.size) return MockResponse().setResponseCode(416)
                return teil(von, daten)
            }
        })
        server.start()
    }
    @After fun aus() = server.shutdown()

    private fun teil(von: Int, daten: ByteArray) = MockResponse().setResponseCode(206)
        .setHeader("Content-Range", "bytes $von-${daten.size - 1}/${daten.size}").setBody(Buffer().write(daten, von, daten.size - von))

    private fun yt(lmt: Long = 1): Antwort = antwort(formate = listOf(
        format(1, "video/webm; codecs=\"vp9\"", "${server.url("/bild")}", 720, bild.size.toLong(), lmt),
        format(2, "audio/webm; codecs=\"opus\"", "${server.url("/ton")}", 0, ton.size.toLong(), lmt),
    ))
    private fun offline(frei: Long = Long.MAX_VALUE, a: suspend (String) -> Antwort = { yt() }) = Offline(tmp.root, a, {}, { 5 }, 1, { frei })
    private fun lauf(block: suspend () -> Unit): Unit = runBlocking { withTimeout(20_000) { block() } }
    private fun Offline.stand() = videos.value["abc"]!!

    @Test fun laedtBildUndTonUndUeberstehtNeustart() = lauf {
        offline().apply { speichern(video, Stufe.P720); abarbeiten() }
        val neu = offline()
        assertEquals(Ladestand.FERTIG, neu.stand().stand)
        assertEquals(350_000L, neu.stand().gesamt)
        val (b, t) = neu.dateien("abc")!!
        assertArrayEquals(bild, b!!.readBytes())
        assertArrayEquals(ton, t.readBytes())
    }

    @Test fun nurTonLaedtKeinBild() = lauf {
        val o = offline().apply { speichern(video, Stufe.TON); abarbeiten() }
        assertNull(o.dateien("abc")!!.first)
        assertFalse(anfragen.any { "bild" in it })
    }

    @Test fun setztNachVerbindungsabbruchFort() = lauf {
        var einmal = true
        stoerung = { if (einmal) teil(0, bild).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY).also { einmal = false } else null }
        val o = offline().apply { speichern(video, Stufe.P720); abarbeiten() }
        assertArrayEquals(bild, o.dateien("abc")!!.first!!.readBytes())
        assertFalse("zweite Anfrage beginnt nicht vorn: $anfragen", "bytes=0-" in anfragen[1])
    }

    @Test fun andereFassungBeginntVonVorn() = lauf {
        File(tmp.root, "abc").mkdirs()
        File(tmp.root, "abc/bild-1-1.teil").writeBytes(ByteArray(1000) { 9 })
        val o = offline { yt(lmt = 2) }.apply { speichern(video, Stufe.P720); abarbeiten() }
        assertArrayEquals(bild, o.dateien("abc")!!.first!!.readBytes())
        assertEquals(listOf("bild", "info.json", "ton"), File(tmp.root, "abc").list()!!.sorted())
    }

    @Test fun abgelaufeneUrlWirdNeuGeholt() = lauf {
        var abrufe = 0
        stoerung = { if (abrufe < 2) MockResponse().setResponseCode(403) else null }
        val o = offline { abrufe++; yt() }.apply { speichern(video, Stufe.TON); abarbeiten() }
        assertEquals(2, abrufe)
        assertEquals(Ladestand.FERTIG, o.stand().stand)
    }

    @Test fun dauerhafterFehlerLaesstSichWiederholen() = lauf {
        stoerung = { MockResponse().setResponseCode(500) }
        val o = offline().apply { speichern(video, Stufe.TON); abarbeiten() }
        assertEquals(Ladefehler.NETZ, o.stand().fehler)
        stoerung = { null }
        o.speichern(video, Stufe.TON); o.abarbeiten()
        assertEquals(Ladestand.FERTIG, o.stand().stand)
    }

    @Test fun zuWenigPlatzWirdVorherGemeldet() = lauf {
        val o = offline(frei = 1000).apply { speichern(video, Stufe.P720); abarbeiten() }
        assertEquals(Ladefehler.PLATZ, o.stand().fehler)
        assertEquals(0, anfragen.size)
    }

    @Test fun loeschenWaehrendDesLadensLaesstNichtsZurueck() = lauf {
        stoerung = { teil(0, bild).throttleBody(1000, 50, TimeUnit.MILLISECONDS) }
        val o = offline().apply { speichern(video, Stufe.P720) }
        val lader = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { o.abarbeiten() }
        while (o.stand().geladen == 0L) delay(10)
        o.loeschen("abc")
        lader.join()
        assertEquals(emptyMap<String, OfflineVideo>(), o.videos.value)
        assertFalse(File(tmp.root, "abc").exists())
    }

    @Test fun andereQualitaetErsetzt() = lauf {
        val o = offline().apply { speichern(video, Stufe.P720); abarbeiten(); speichern(video, Stufe.TON); abarbeiten() }
        assertEquals(Stufe.TON, o.stand().stufe)
        assertFalse(File(tmp.root, "abc/bild").exists())
    }

    @Test fun kaputteAngabenFallenWeg() {
        assertNull(offlineAus("{"))
        assertNull(offlineAus("{\"id\":\"x\"}"))
    }
}
