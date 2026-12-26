package de.ranger.alltube.daten

import de.ranger.alltube.FakePrefs
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GruppeTest {
    private val a = Kanal("UCa", "Kanal A", "https://a")
    private val b = Kanal("UCb", "Kanal B")
    private val technik = Startthema.Gruppe("Technik", listOf(a, b))

    @Test fun gruppeUeberstehtDenNeustartUndStehtVorYoutubesThemen() {
        val p = FakePrefs()
        Einstellungen(p).apply { themen = themen.mit(technik) }
        assertEquals(listOf(technik, Startthema.Youtube), Einstellungen(p).themen.takeLast(2))
    }

    @Test fun namenSindUeberSuchenUndGruppenHinwegEindeutig() {
        val suche = Startthema.Eigen("technik", "technik")
        assertEquals(listOf(technik), listOf(suche).mit(technik))
        assertEquals(listOf(suche), listOf(technik).mit(suche))
        assertEquals(listOf("eigen:technik"), startknoepfe(listOf(technik, Startthema.Youtube), listOf("Technik"), emptyList(), angemeldet = true, lieblinge = false).map { it.schluessel })
    }

    @Test fun kanalKommtDazuUndWiederWeg() {
        assertEquals(listOf(a, b), technik.copy(kanaele = listOf(a)).umschalten(b).kanaele)
        // Bild und Zahlen dürfen abweichen, die ID zählt
        assertEquals(listOf(b), technik.umschalten(a.copy(bildUrl = null, neu = true)).kanaele)
    }

    @Test fun nurVideosDerKanaele() {
        assertTrue(technik.zeigt(Video("1", "x", kanalId = "UCb")))
        assertFalse(technik.zeigt(Video("2", "x", kanalId = "UCc")))
        assertFalse(technik.zeigt(Video("3", "x")))
        assertFalse(technik.zeigt(a))
    }

    @Test fun derAboFeedGenuegtNurWennAlleAbonniertSind() {
        assertTrue(technik.imAbofeed(true, listOf(a, b)))
        assertFalse(technik.imAbofeed(true, listOf(a)))
        assertFalse(technik.imAbofeed(false, null))
        // Abos noch nicht geladen: mit dem schnellen Weg beginnen
        assertTrue(technik.imAbofeed(true, null))
    }
}
