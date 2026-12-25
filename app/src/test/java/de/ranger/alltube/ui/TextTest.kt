package de.ranger.alltube.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TextTest {
    @Test fun dauerMitUndOhneStunden() {
        assertEquals("0:07", dauer(7_900))
        assertEquals("1:02:03", dauer(3_723_000))
    }

    @Test fun zeitmarkenUndLinks() {
        val t = "0:00 Anfang\n1:02:03 Ende (https://a.de/12:30)."
        val m = marken(t)
        assertEquals(listOf(0L, 3_723_000L, null), m.map { it.abMs })
        assertEquals("https://a.de/12:30", t.substring(m[2].von, m[2].bis))
    }

    @Test fun datumUndVerhaeltnisSindKeineZeitmarken() = assertEquals(emptyList<Marke>(), marken("Seit 12.10.2024, Format 100:1 und 5:99"))
}
