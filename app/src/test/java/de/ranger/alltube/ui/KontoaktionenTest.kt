package de.ranger.alltube.ui

import de.ranger.alltube.FakePrefs
import de.ranger.alltube.FakeQuelle
import de.ranger.alltube.daten.Einstellungen
import de.ranger.alltube.quelle.Bewertung
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Kanal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class KontoaktionenTest {
    private val k = Kanal("K", "Kanal")
    private val anderer = Kanal("X", "Anderer")
    private fun details(id: String) = Details("Titel $id", "Kanal", "K", null, null, null, null, null, null, emptyList(), emptyList(), kommentare = "k$id", videoId = id)
    private var details = details("a")
    /** Scheitert, sobald der Test es sagt. */
    private val ablehnung = CompletableDeferred<Unit>()
    private var klappt = false
    private val quelle = object : FakeQuelle() {
        override suspend fun bewerten(id: String, b: Bewertung) { if (!klappt) ablehnung.await() }
        override suspend fun abonnieren(kanalId: String, an: Boolean) { if (!klappt) ablehnung.await() }
    }
    private val e = Einstellungen(FakePrefs()).apply { lieblinge = listOf(k) }
    private val aktionen = Kontoaktionen(quelle, e) { wie -> details = wie(details) }

    private fun abgelehnt(dazwischen: () -> Unit = {}, block: suspend () -> Unit) = runTest {
        var fehler: Exception? = null
        launch { try { block() } catch (e: IOException) { fehler = e } }
        runCurrent()
        dazwischen()
        ablehnung.completeExceptionally(IOException())
        runCurrent()
        assertTrue("der Aufrufer erfährt den Fehler", fehler != null)
    }

    @Test fun abgelehnteBewertungVerschwindet() = abgelehnt({ assertEquals(Bewertung.MAG, details.bewertung) }) { aktionen.bewerten("a", Bewertung.KEINE, Bewertung.MAG) }
        .also { assertEquals(details("a"), details) }

    @Test fun ablehnungNachVideowechselLaesstDasNeueVideoInRuhe() {
        val neu = details("b").copy(bewertung = Bewertung.MAG)
        abgelehnt({ details = neu }) { aktionen.bewerten("a", Bewertung.KEINE, Bewertung.MAG) }
        assertEquals(neu, details)
    }

    @Test fun ablehnungLaesstEinInzwischenGesetztesAboStehen() {
        abgelehnt({ details = details.copy(abonniert = true) }) { aktionen.bewerten("a", Bewertung.KEINE, Bewertung.MAG) }
        assertTrue(details.abonniert)
        assertEquals(Bewertung.KEINE, details.bewertung)
    }

    @Test fun abgelehntesAboVerschwindet() {
        aktionen.aboKanaele = listOf(anderer)
        abgelehnt({ assertEquals(listOf(anderer, k), aktionen.aboKanaele) }) { aktionen.abonnieren(k, true) }
        assertFalse(details.abonniert)
        assertEquals(listOf(anderer), aktionen.aboKanaele)
    }

    @Test fun abgelehntesAbbestellenBehaeltAboUndLiebling() {
        details = details.copy(abonniert = true)
        aktionen.aboKanaele = listOf(anderer, k)
        abgelehnt { aktionen.abonnieren(k, false) }
        assertTrue(details.abonniert)
        assertEquals(listOf(anderer, k), aktionen.aboKanaele)
        assertTrue(e.istLiebling("K"))
    }

    @Test fun abbestellenNimmtDenLieblingMit() = runTest {
        klappt = true
        aktionen.aboKanaele = listOf(anderer, k)
        aktionen.abonnieren(k, false)
        assertEquals(listOf(anderer), aktionen.aboKanaele)
        assertFalse(e.istLiebling("K"))
    }

    /** Die Abo-Leiste nutzt die Kanal-ID als Schlüssel, ein doppelter Kanal ließe sie abstürzen. */
    @Test fun schonAbonnierterKanalStehtNichtDoppelt() = runTest {
        klappt = true
        aktionen.aboKanaele = listOf(k)
        aktionen.abonnieren(k, true)
        assertEquals(listOf(k), aktionen.aboKanaele)
    }

    /** Solange die Abos nicht geladen sind, wurde ein neuer Liebling sonst nie abonniert. */
    @Test fun ohneGeladeneAbosGiltEinKanalAlsNichtAbonniert() {
        assertFalse(aktionen.abonniert("K"))
        aktionen.aboKanaele = listOf(k)
        assertTrue(aktionen.abonniert("K"))
        assertFalse(aktionen.abonniert("X"))
    }

    @Test fun abgelehntesAboLaesstEinBestehendesStehen() {
        details = details.copy(abonniert = true)
        abgelehnt { aktionen.abonnieren(k, true) }
        assertTrue(details.abonniert)
    }
}
