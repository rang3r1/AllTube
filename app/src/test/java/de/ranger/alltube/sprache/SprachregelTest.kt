package de.ranger.alltube.sprache

import de.ranger.alltube.antwort
import de.ranger.alltube.format
import de.ranger.alltube.quelle.youtube.Untertitel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SprachregelTest {
    private fun ton(vararg ids: String?) = antwort(ids.mapIndexed { i, id -> format(i, "audio/mp4", "u").copy(tonspurId = id) })
    private fun sub(s: String, auto: Boolean = false, tl: Boolean = false) = Untertitel("https://x?l=$s", s, s, auto, tl)
    private val w = Sprachwahl()

    @Test fun deutschUndEnglischBleibenOriginal() {
        for (s in listOf("de-DE.4", "en-US.4", "en.4")) assertEquals(Fassung(null, emptyList()), fassung(ton(s, "es-US.10", "en-US.10"), w))
    }

    @Test fun japanischNimmtEnglischenTonUndEchteSynchronisationVorAutomatischer() {
        assertEquals("en-US.10", fassung(ton("ja.4", "de-DE.10", "en-US.10"), w).ton?.id)
        assertEquals("en-US.3", fassung(ton("ja.4", "en-US.10", "en-US.3"), w).ton?.id)
    }

    @Test fun ohneSynchronspurKommenUntertitel() {
        val a = ton(null).copy(untertitel = listOf(sub("ja", auto = true), sub("en", tl = true), sub("de", tl = true)))
        assertEquals("ja", a.originalsprache())
        val f = fassung(a, w)
        assertNull(f.ton)
        assertEquals(listOf(sub("en", tl = true)), f.untertitel)
        val mitEcht = a.copy(untertitel = a.untertitel + sub("en-GB"))
        assertEquals(listOf(sub("en-GB"), sub("en", tl = true)), fassung(mitEcht, w).untertitel)
    }

    @Test fun ohneAngebotOderBeiUnbekannterSpracheBleibtDasOriginal() {
        assertEquals(Fassung(null, emptyList()), fassung(ton(null).copy(untertitel = listOf(sub("ko", auto = true))), w))
        assertEquals(Fassung(null, emptyList()), fassung(ton(null).copy(untertitel = listOf(sub("ko"), sub("en"))), w))
    }

    @Test fun abgeschaltetOderOhneSynchron() {
        assertNull(fassung(ton("ja.4", "en.10"), w.copy(an = false)).ton)
        assertNull(fassung(ton("ja.4", "en.10"), w.copy(synchron = false)).ton)
        assertEquals("de-DE.10", fassung(ton("en-US.4", "de-DE.10"), Sprachwahl(nie = setOf("de"), ziel = "de")).ton?.id)
    }

    private val mitschrift = """{"events":[{"tStartMs":0,"dDurationMs":9000},
        {"tStartMs":1000,"dDurationMs":4000,"segs":[{"utf8":"eins"},{"utf8":" zwei"}]},{"tStartMs":2500,"aAppend":1,"segs":[{"utf8":"\n"}]},
        {"tStartMs":3000,"dDurationMs":2000,"segs":[{"utf8":"drei"}]}]}"""

    @Test fun liestMitschriftOhneUeberlappung() {
        val z = untertitelAus(mitschrift)
        assertEquals(listOf(Textzeile(1000, 3000, "eins zwei"), Textzeile(3000, 5000, "drei")), z)
        assertEquals(listOf(null, "eins zwei", "drei", null), listOf(500L, 2999L, 3000L, 5000L).map(z::bei))
        assertEquals(z, textzeilenAus(z.json()))
    }

    @Test fun abgelehnteUntertitelVersuchtErNochEinmal() = runTest {
        var n = 0
        val l = Untertitellader(listOf(0, 1)) { if (n++ == 0) throw java.io.IOException("HTTP 429") else mitschrift }
        assertEquals(2, l.laden(listOf(sub("en", tl = true))).size)
    }

    @Test fun nurUebersetzteGehenMitTokenUeberDenBrowser() = runTest {
        val wege = mutableListOf<String>()
        val web = antwort().copy(clientName = "WEB", poToken = "tok", untertitel = listOf(Untertitel("https://web?v=abc&tlang=en", "en", "", true, true)))
        val l = Untertitellader(listOf(0), { id -> web.takeIf { id == "abc" } }, { wege += "direkt $it"; mitschrift }) { wege += "browser $it"; mitschrift }
        l.laden(listOf(Untertitel("https://tv?v=abc&tlang=en", "en", "", true, true)))
        l.laden(listOf(Untertitel("https://tv?v=abc&lang=en", "en", "", false, false)))
        assertEquals(listOf("browser https://web?v=abc&tlang=en&fmt=json3&pot=tok&c=WEB", "direkt https://tv?v=abc&lang=en&fmt=json3"), wege)
    }

    @Test(expected = java.io.IOException::class) fun gibtNachDemLetztenVersuchAuf() = runTest { Untertitellader(listOf(0, 1)) { throw java.io.IOException("HTTP 429") }.laden(listOf(sub("en", tl = true))); }

    @Test fun json3ErsetztEinAnderesFormat() {
        assertEquals("https://x?a=1&fmt=json3", "https://x?a=1&fmt=vtt".alsJson3())
        assertEquals("https://x?a=1&tlang=en&fmt=json3", "https://x?a=1&fmt=vtt&tlang=en".alsJson3())
    }
}
