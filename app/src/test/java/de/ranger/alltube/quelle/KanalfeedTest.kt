package de.ranger.alltube.quelle

import org.junit.Assert.assertEquals
import org.junit.Test

class KanalfeedTest {
    private fun feed(name: String, vararg v: Pair<String, String>) = "<feed><author><name>$name</name></author><published>2008-05-29T10:18:59+00:00</published>" +
        v.joinToString("") { "<entry>\n<yt:videoId>${it.first}</yt:videoId>\n<title>T</title><published>${it.second}</published></entry>" } + "</feed>"

    @Test fun `mischt Kanaele nach Zeit und traegt den Namen nach`() {
        val a = kanalfeedAus(feed("A &amp; B", "a1" to "2026-12-24T10:00:00+00:00", "a2" to "2026-12-20T10:00:00+00:00"))
        val b = kanalfeedAus(feed("C", "b1" to "2026-12-22T10:00:00+00:00"))
        val l = nachZeit(listOf(listOf(Video("a1", ""), Video("a2", "")) to a, listOf(Video("b1", "", kanal = "Da"), Video("b0", "")) to b, listOf(Video("x", "")) to null))
        assertEquals(listOf("a1", "b1", "a2", "b0", "x"), l.map { it.id })
        assertEquals(listOf("A & B", "Da", "A & B", "C", null), l.map { it.kanal })
    }

    @Test fun `kaputter Feed stoert nicht`() = assertEquals(0, kanalfeedAus("<html>Fehler").zeiten.size)
}
