package de.ranger.alltube.daten

import de.ranger.alltube.FakePrefs
import de.ranger.alltube.quelle.Dauer
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Merkmal
import de.ranger.alltube.quelle.Playlist
import de.ranger.alltube.quelle.Sortierung
import de.ranger.alltube.quelle.Suchfilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeisteTest {
    private val kanal = Ziel.Kanalziel(Kanal("UC1", "Ein \"Kanal\"", "https://b"))
    private fun fest(vararg s: Seite) = s.map { Ziel.Fest(it) }

    @Test fun ohneWahlGiltDerStandard() = assertEquals(fest(Seite.START, Seite.ABOS, Seite.VERLAUF, Seite.OFFLINE, Seite.MEDIATHEK), leisteAus(null))

    @Test fun unterMehrStehtNurWasSonstNirgendsErreichbarIst() {
        assertEquals(listOf(Seite.STATISTIK, Seite.KONTO, Seite.EINSTELLUNGEN, Seite.HILFE), mehrSeiten(STANDARD))
        assertEquals(listOf(Seite.VERLAUF, Seite.STATISTIK, Seite.KONTO, Seite.EINSTELLUNGEN, Seite.HILFE), mehrSeiten(STANDARD.mit(2, Ziel.Fest(Seite.LIVE))))
    }

    @Test fun eigeneBelegungUeberstehtDenNeustart() {
        val p = FakePrefs()
        val suche = Ziel.Suchziel("linux", Suchfilter(Sortierung.AUFRUFE, dauer = Dauer.UEBER_20, merkmale = setOf(Merkmal.VIERK)))
        val l = listOf(kanal, suche, Ziel.Playlistziel(Playlist("PL1", "Liste"))) + fest(Seite.LIVE, Seite.START)
        Einstellungen(p).leiste = l
        assertEquals(l, Einstellungen(p).leiste)
    }

    @Test fun unbekanntesDoppeltesUndFestesFaelltWeg() = assertEquals(
        fest(Seite.GAMING, Seite.START, Seite.ABOS, Seite.VERLAUF, Seite.OFFLINE),
        leisteAus("""[{"seite":"GAMING"},{"seite":"MUSIK"},{"seite":"GAMING"},{"seite":"HILFE"},{"kanal":{}},5]"""),
    )

    @Test fun neuerPunktErsetztUndVorhandenerTauscht() {
        assertEquals(STANDARD.take(4) + kanal, STANDARD.mit(4, kanal))
        assertEquals(fest(Seite.MEDIATHEK, Seite.ABOS, Seite.VERLAUF, Seite.OFFLINE, Seite.START), STANDARD.mit(0, Ziel.Fest(Seite.MEDIATHEK)))
    }

    @Test fun geloestesVerschwindetAuchAusDerLeiste() {
        val e = Einstellungen(FakePrefs())
        e.anheften(kanal)
        e.leiste = e.leiste.mit(0, kanal)
        e.loesen(kanal)
        assertTrue(e.angeheftet.isEmpty())
        assertEquals(PLAETZE, e.leiste.size)
        assertFalse(kanal in e.leiste)
    }

    @Test fun sicherungStelltAllesWiederHer() {
        val a = Einstellungen(FakePrefs())
        a.lieblingUmschalten(kanal.kanal); a.shortsAus = true; a.zielsprache = "de"; a.gesucht("x")
        val b = Einstellungen(FakePrefs())
        b.autoplay = false // steht nicht in der Sicherung und fällt auf den Standard zurück
        assertTrue(b.wiederherstellen(a.sichern()))
        assertEquals(listOf("UC1"), b.lieblinge.map { it.id })
        assertTrue(b.shortsAus && b.autoplay)
        assertEquals("de", b.zielsprache)
        assertFalse(b.wiederherstellen("{\"etwas\":1}"))
        assertFalse(b.wiederherstellen("kein json"))
        assertTrue(b.shortsAus)
    }

    @Test fun letzteSuchenOhneDoppelte() {
        val e = Einstellungen(FakePrefs())
        listOf("a", "b", "A").forEach(e::gesucht)
        assertEquals(listOf("A", "b"), e.letzteSuchen)
    }
}
