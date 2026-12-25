package de.ranger.alltube.daten

import de.ranger.alltube.FakePrefs
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Dauer
import de.ranger.alltube.quelle.Suchfilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartthemenTest {
    private val rad = Startthema.Eigen("Radreisen", "radreise alpen", Suchfilter(dauer = Dauer.UEBER_20))
    private val fuerDich = Startthema.Fest(Bereich.FUER_DICH)
    private fun namen(l: List<Startknopf>) = l.map { it.schluessel }

    @Test fun eigeneThemenUeberstehenDenNeustartUndStehenVorDenenVonYoutube() {
        val p = FakePrefs()
        Einstellungen(p).apply { themen = themen.mit(rad) }
        assertEquals(listOf(fuerDich, Startthema.Lieblinge, rad, Startthema.Youtube), Einstellungen(p).themen)
    }

    @Test fun gleicherNameErsetztAnDerselbenStelle() {
        val neu = rad.copy(name = "RADREISEN", text = "ostsee")
        assertEquals(listOf(rad.copy(name = "a"), neu, Startthema.Youtube), listOf(rad.copy(name = "a"), rad, Startthema.Youtube).mit(neu))
    }

    @Test fun umbenennenBehaeltDenPlatz() {
        val neu = rad.copy(name = "Alpen")
        assertEquals(listOf(neu, fuerDich), listOf(rad, fuerDich).mit(neu, statt = rad))
        // Trifft der neue Name ein anderes Thema, bleibt nur eines
        assertEquals(listOf(neu), listOf(rad, rad.copy(name = "alpen")).mit(neu, statt = rad))
    }

    @Test fun leergeraeumtBleibtLeerUndKaputtesFaelltWeg() {
        assertTrue(themenAus("[]").isEmpty())
        assertEquals(listOf(rad), themenAus("[{\"fest\":\"MUSIK\"},${rad.json()},{\"x\":1},3]"))
        assertEquals(THEMEN_AB_WERK, themenAus(null))
    }

    @Test fun youtubeThemenStehenAnIhremPlatzOhneAusgeblendeteUndDoppelte() = assertEquals(
        listOf("fest:FUER_DICH", "yt:Garten", "eigen:radreisen"),
        namen(startknoepfe(listOf(fuerDich, Startthema.Lieblinge, Startthema.Youtube, rad), listOf("Garten", "Radreisen", "Gaming"), listOf("gaming"), angemeldet = true, lieblinge = false)),
    )

    @Test fun ohneKontoFehlenPersoenlicheUndEsBleibenBereiche() = assertEquals(
        listOf("fest:GAMING", "fest:LIVE", "fest:NACHRICHTEN", "fest:SPORT"),
        namen(startknoepfe(THEMEN_AB_WERK, listOf("Garten"), emptyList(), angemeldet = false, lieblinge = false)),
    )

    @Test fun youtubesNamenOhneAnhang() {
        assertEquals("Backen", themenname("Backen und weitere"))
        assertEquals("Gadgets", themenname("Gadgets and more"))
        assertTrue(alsSucheTauglich("Brettspiele"))
        assertFalse(alsSucheTauglich("Kürzlich hochgeladen"))
    }

    @Test fun vorschlaegeOhneDoppelteUndVorhandene() = assertEquals(
        listOf("Garten" to Grund.YOUTUBE, "linux" to Grund.GESUCHT, "aquarium" to Grund.GESUCHT, "Kanal A" to Grund.GESEHEN),
        vorschlaege(listOf("Garten", "Kürzlich hochgeladen", "Radreisen"), listOf("linux"), listOf("Linux", "aquarium", "garten"), listOf("Kanal A", "Kanal B", null, "Kanal A", "Kanal A"), listOf("radreisen"))
            .map { it.name to it.grund },
    )

    @Test fun suchworteAusDemTitel() {
        assertEquals("Brot backen", suchworteAus("Brot backen | Sauerteig | Rezept"))
        assertEquals("Radreise Alpen", suchworteAus("Radreise Alpen: Tag 1"))
        assertEquals("Dieses Haus steht im Wasser", suchworteAus("Dieses Haus steht im Wasser. Seit 12 Jahren"))
        assertEquals("| x", suchworteAus("| x"))
    }
}
