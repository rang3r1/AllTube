package de.ranger.alltube.meldung

import de.ranger.alltube.FakePrefs
import de.ranger.alltube.daten.Einstellungen
import de.ranger.alltube.daten.Meldewahl
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeueVideosTest {
    private val e = Einstellungen(FakePrefs()).apply { lieblinge = listOf(Kanal("L", "Liebling")) }
    private val feed = listOf(Video("1", "a", kanalId = "L"), Video("2", "b", kanalId = "X"), Video("3", "c", kanalId = "L", short = true), Video("4", "d", kanalId = "L", geplant = true))
    private fun ids(bekannt: Set<String>?) = neueVideos(feed, bekannt, e).map { it.id }

    @Test fun `der erste Lauf meldet nichts`() = assertTrue(ids(null).isEmpty())
    @Test fun `standard sind nur Lieblinge ohne Shorts und Geplantes`() = assertEquals(listOf("1"), ids(emptySet()))
    @Test fun `alle Abos und Shorts auf Wunsch`() {
        e.meldungen = Meldewahl.ALLE
        e.meldeShorts = true
        assertEquals(listOf("1", "2", "3"), ids(emptySet()))
        e.ausgeblendet = listOf(Kanal("X", "Stumm"))
        assertEquals(listOf("3"), ids(setOf("1")))
        e.meldungen = Meldewahl.AUS
        assertTrue(ids(emptySet()).isEmpty())
    }
    @Test fun `ein frisch gesetzter Liebling meldet nicht seine alten Videos`() {
        assertTrue(neueVideos(feed, emptySet(), e, setOf("X")).isEmpty())
        assertEquals(listOf("1"), neueVideos(feed, emptySet(), e, setOf("L")).map { it.id })
    }
    @Test fun `ein neuer Liebling, dessen erster Abruf scheitert, meldet spaeter nicht seine alten Videos`() {
        e.lieblinge = listOf(Kanal("L", "Liebling"), Kanal("N", "Neu"))
        val alle = setOf("L", "N")
        val altesVonN = Video("n1", "alt", kanalId = "N")
        // N fehlt im ersten Lauf, L ist längst erfasst
        val nachEins = erfassteKanaele(feed, alle, setOf("L", "weg"))
        assertEquals(setOf("L"), nachEins)
        assertTrue(neueVideos(feed + altesVonN, gemerkt(feed, null).toSet(), e, nachEins).none { it.kanalId == "N" })
        // Danach zählt N, auch wenn ein Lauf mal ohne ihn bleibt
        val nachZwei = erfassteKanaele(feed + altesVonN, alle, nachEins)
        assertEquals(alle, erfassteKanaele(feed, alle, nachZwei))
        assertEquals(listOf("n2"), neueVideos(listOf(altesVonN, Video("n2", "neu", kanalId = "N")), setOf("n1"), e, nachZwei).map { it.id })
    }
    @Test fun `Geplantes meldet sich, sobald es da ist`() {
        val merk = gemerkt(feed, setOf("alt"))
        assertEquals(listOf("1", "2", "3", "alt"), merk)
        assertEquals(listOf("4"), neueVideos(feed.map { it.copy(geplant = false) }, merk.toSet(), e).map { it.id })
    }
}
