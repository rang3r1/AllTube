package de.ranger.alltube.quelle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Vergleichswerte aus der Tabelle in SearchFilterHelper (MediaServiceCore), soweit sie dort stimmen. */
class SuchfilterTest {
    @Test fun ohneFilterKeinWert() = assertNull(Suchfilter().alsParams())

    @Test fun zeitraum() = assertEquals("EgQIAxAB", Suchfilter(zeitraum = Zeitraum.WOCHE, art = Art.VIDEO).alsParams())

    @Test fun zeitraumUndDauer() = assertEquals("EgYIAhABGAE%3D",
        Suchfilter(zeitraum = Zeitraum.HEUTE, art = Art.VIDEO, dauer = Dauer.UNTER_4).alsParams())

    @Test fun dauerNutztYoutubesReihenfolge() {
        assertEquals("EgQQARgD", Suchfilter(art = Art.VIDEO, dauer = Dauer.VON_4_BIS_20).alsParams())
        assertEquals("EgQQARgC", Suchfilter(art = Art.VIDEO, dauer = Dauer.UEBER_20).alsParams())
    }

    @Test fun art() = assertEquals("EgIQAg%3D%3D", Suchfilter(art = Art.KANAL).alsParams())

    @Test fun merkmaleZusammen() = assertEquals("EgdAAXAByAEB",
        Suchfilter(merkmale = setOf(Merkmal.HDR, Merkmal.LIVE, Merkmal.VIERK)).alsParams())

    @Test fun sortierung() {
        assertEquals("CAI%3D", Suchfilter(sortierung = Sortierung.DATUM).alsParams())
        assertEquals("CAMSAhAB", Suchfilter(sortierung = Sortierung.AUFRUFE, art = Art.VIDEO).alsParams())
    }

    /** Fehlt in der Tabelle oder ist dort falsch: Woche + unter 4 Minuten + nach Datum. */
    @Test fun freieKombination() = assertEquals("CAISBggDEAEYAQ%3D%3D",
        Suchfilter(Sortierung.DATUM, Zeitraum.WOCHE, Art.VIDEO, Dauer.UNTER_4).alsParams())
}
