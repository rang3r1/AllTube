package de.ranger.alltube.quelle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KanalmischungTest {
    private fun v(id: String, zusatz: String, live: Boolean = false) = Video(id, "", zusatz, live = live)
    private val a = Kanal("UCa", "Kanal A")
    private val b = Kanal("UCb", "Kanal B")

    @Test fun `mischt Kanaele nach Alter`() {
        val l = nachAlter(listOf(
            a to listOf(v("a1", "110 Mio. Aufrufe • vor 1 Monat"), v("a2", "121.434 Aufrufe • vor 2 Monaten"), v("a3", "20 Mio. Aufrufe • vor 3 Monaten")),
            b to listOf(v("b1", "935.999 Aufrufe • vor 4 Tagen"), v("b2", "706.109 Aufrufe • vor 2 Wochen"), v("b3", "1 Aufruf • vor 2 Monaten")),
        ))
        assertEquals(listOf("b1", "b2", "a1", "a2", "b3", "a3"), l.map { it.id })
    }

    @Test fun `nennt den Kanal, aber nicht doppelt`() {
        val l = nachAlter(listOf(a to listOf(v("a1", "5 Aufrufe • vor 1 Tag"), v("a2", "Kanal A und Kanal C • 5 Aufrufe • vor 2 Tagen"))))
        assertEquals(listOf("Kanal A • 5 Aufrufe • vor 1 Tag", "Kanal A und Kanal C • 5 Aufrufe • vor 2 Tagen"), l.map { it.zusatz })
        assertEquals(listOf("Kanal A", "Kanal A"), l.map { it.kanal })
        assertEquals(listOf("UCa", "UCa"), l.map { it.kanalId })
    }

    @Test fun `Live steht oben, ohne Angabe bleibt das Video hinter seinem Vorgaenger`() {
        val l = nachAlter(listOf(
            a to listOf(v("a1", "vor 1 Tag"), v("ohne", "5 Aufrufe"), v("a2", "vor 5 Tagen")),
            b to listOf(v("live", "80 Zuschauer", live = true), v("b1", "vor 3 Tagen")),
        ))
        assertEquals(listOf("live", "a1", "ohne", "b1", "a2"), l.map { it.id })
    }

    @Test fun `liest deutsche und englische Angaben`() {
        val de = listOf("vor 30 Sekunden", "vor 5 Minuten", "vor 1 Stunde", "Vor 2 Tagen gestreamt", "vor 3 Wochen", "vor 1 Monat", "vor 2 Jahren")
        val en = listOf("30 seconds ago", "5 minutes ago", "1 hour ago", "Streamed 2 days ago", "3 weeks ago", "1 month ago", "2 years ago")
        assertEquals(de.map(::alterInSekunden), en.map(::alterInSekunden))
        val alter = de.map { alterInSekunden(it)!! }
        assertEquals(alter.sorted().distinct(), alter)
        assertEquals(2 * 86400L, alter[3])
        assertTrue(alterInSekunden("vor\u00A04\u00A0Tagen") == 4 * 86400L)
        assertNull(alterInSekunden("935.999 Aufrufe"))
    }
}
