package de.ranger.alltube.daten

import de.ranger.alltube.FakePrefs
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Playlist
import de.ranger.alltube.quelle.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediathekTest {
    private fun p(id: String, titel: String) = Playlist(id, titel)
    private val eigene = listOf(p("WL", "Später ansehen"), p("PL1", "rezepte"), p("PL2", "Äpfel"), p("PL3", "Bahn"))
    private val kanal = Ziel.Kanalziel(Kanal("UC1", "Radkanal"))

    @Test fun `ordnet nach Standard, zuletzt geoeffnet und Name`() {
        assertEquals(eigene, eigene.geordnet(Ordnung.STANDARD, emptyList()) { it.titel })
        assertEquals(listOf("PL3", "PL1", "WL", "PL2"), eigene.geordnet(Ordnung.ZULETZT, listOf("PL3", "PL1")) { it.titel }.map { it.id })
        assertEquals(listOf("Äpfel", "Bahn", "rezepte", "Später ansehen"), eigene.geordnet(Ordnung.NAME, emptyList()) { it.titel }.map { it.titel })
    }

    @Test fun `feste Plaetze ueberstehen den Neustart, auch leer`() {
        val prefs = FakePrefs()
        assertEquals(PLAETZE_AB_WERK, Einstellungen(prefs).plaetze)
        Einstellungen(prefs).plaetze = listOf(kanal, Ziel.Fest(Seite.OFFLINE))
        assertEquals(listOf(kanal, Ziel.Fest(Seite.OFFLINE)), Einstellungen(prefs).plaetze)
        Einstellungen(prefs).plaetze = emptyList()
        assertTrue(Einstellungen(prefs).plaetze.isEmpty())
    }

    @Test fun `ein Platz wird ersetzt, getauscht oder angehaengt, hoechstens vier`() {
        val (a, b, c, d) = PLAETZE_AB_WERK
        assertEquals(listOf(a, kanal, c, d), PLAETZE_AB_WERK.platziert(1, kanal))
        assertEquals(listOf(c, b, a, d), PLAETZE_AB_WERK.platziert(0, c))
        assertEquals(listOf(a, kanal), listOf(a).platziert(1, kanal))
        assertEquals(listOf(a), listOf(a).platziert(1, a))
        assertEquals(4, PLAETZE_AB_WERK.platziert(4, kanal).size)
    }

    @Test fun `ohne Konto fehlen Plaetze, die eines brauchen`() =
        assertEquals(listOf(Ziel.Fest(Seite.OFFLINE), Ziel.Fest(Seite.VERLAUF)), PLAETZE_AB_WERK.nutzbar(angemeldet = false))

    @Test fun `gleiche Playlist mit anderem Titel ist derselbe Platz`() =
        assertTrue(Ziel.Playlistziel(p("WL", "")).gleich(Ziel.Playlistziel(p("WL", "Später ansehen"))))

    @Test fun `eine Suche findet in allen Bereichen und laesst leere weg`() {
        val v = Video("v1", "Kette pflegen", kanal = "Radkanal")
        val w = Video("v2", "Brot backen", "Ofen • 3 Aufrufe")
        val t = eigenes("rad", eigene + p("PL9", "Radtouren"), listOf(w), listOf(kanal.kanal), listOf(v, w, v))
        assertEquals(listOf(Fundort.PLAYLISTS to listOf("PL9"), Fundort.KANAELE to listOf("UC1"), Fundort.VERLAUF to listOf("v1")), t.map { (ort, l) -> ort to l.map { it.id } })
        assertTrue(eigenes("  ", eigene, listOf(w), emptyList(), emptyList()).isEmpty())
    }

    @Test fun `Geoeffnetes steht vorn und einmal`() {
        val e = Einstellungen(FakePrefs())
        listOf("a", "b", "a").forEach(e::geoeffnet)
        assertEquals(listOf("a", "b"), e.zuletztGeoeffnet)
    }
}
