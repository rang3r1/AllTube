package de.ranger.alltube.ui

import de.ranger.alltube.daten.KNOEPFE_AB_WERK
import de.ranger.alltube.daten.Knopf
import de.ranger.alltube.quelle.Kapitel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class VideoseiteTest {
    @Test fun zahlenWerdenKurz() {
        val de = listOf("576.061" to "576 Tsd.", "5,2K" to "5,2 Tsd.", "620" to "620", "9.960" to "9,9 Tsd.", "1.234.567" to "1,2 Mio.", "1,000" to "1 Tsd.", "999.999" to "999 Tsd.", "12K" to "12 Tsd.")
        de.forEach { (lang, kurz) -> assertEquals(kurz, kurzzahl(lang, Locale.GERMAN)) }
        assertEquals("576K", kurzzahl("576,061", Locale.ENGLISH))
        assertEquals("1.2M", kurzzahl("1,234,567", Locale.ENGLISH))
    }

    @Test fun unbekannteSchreibweiseBleibt() = listOf("8,85 Mio.", "Mag ich", "").forEach { assertEquals(it, kurzzahl(it, Locale.GERMAN)) }

    @Test fun abWerkPasstAllesInDieZeile() {
        val (zeile, mehr) = knopfreihe(KNOEPFE_AB_WERK, live = false)
        assertEquals(listOf(Knopf.MAG, Knopf.OFFLINE, Knopf.MERKEN, Knopf.TEILEN), zeile)
        // Fernseher und Sprache stehen schon im Bild
        assertEquals(listOf(Knopf.TEMPO, Knopf.TIMER), mehr)
    }

    @Test fun ueberzaehligeKnoepfeLandenUnterMehr() {
        val (zeile, mehr) = knopfreihe(Knopf.entries, live = false)
        assertEquals(listOf(Knopf.MAG, Knopf.OFFLINE, Knopf.MERKEN, Knopf.TEILEN), zeile)
        assertEquals(listOf(Knopf.FERNSEHER, Knopf.SPRACHE, Knopf.TEMPO, Knopf.TIMER), mehr)
    }

    @Test fun livestreamsLassenSichNichtSpeichern() {
        val (zeile, mehr) = knopfreihe(KNOEPFE_AB_WERK, live = true)
        assertFalse(Knopf.OFFLINE in zeile + mehr)
    }

    private val kapitel = listOf(Kapitel("a", 0), Kapitel("b", 60_000), Kapitel("c", 90_000))

    @Test fun laufendesKapitel() {
        assertEquals(0, kapitel.bei(59_999))
        assertEquals(1, kapitel.bei(60_000))
        assertEquals(2, kapitel.bei(500_000))
        assertEquals(-1, listOf(Kapitel("spät", 5_000)).bei(0))
        assertEquals(-1, emptyList<Kapitel>().bei(0))
    }

    @Test fun kapitellaengen() {
        assertEquals(listOf(60_000L, 30_000L, 10_000L), kapitel.indices.map { kapitel.laenge(it, 100_000) })
        // Solange die Dauer unbekannt ist, gibt es keine Länge
        assertEquals(0L, kapitel.laenge(2, 0))
    }

    @Test fun zurueckZurAusgangsstelleBrichtAb() {
        val g = Spulgriff(.5f, .03f)
        assertFalse(g.zieht(.51f))
        assertFalse(g.zieht(.7f))
        assertTrue(g.zieht(.52f))
        assertFalse(g.zieht(.6f))
    }

    @Test fun antippenBrichtNieAb() {
        assertFalse(Spulgriff(.5f, .03f).zieht(.5f))
        assertFalse(Spulgriff(.5f, .03f).zieht(.9f))
    }
}
