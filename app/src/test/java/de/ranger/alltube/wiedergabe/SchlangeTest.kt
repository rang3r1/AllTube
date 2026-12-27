package de.ranger.alltube.wiedergabe

import de.ranger.alltube.quelle.Abschnitt
import de.ranger.alltube.quelle.Abschnittsart
import de.ranger.alltube.quelle.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SchlangeTest {
    private fun v(id: String) = Video(id, id)
    private val drei = Schlange(listOf(v("a"), v("b"), v("c")), 1)
    private fun Schlange.ids() = videos.joinToString("") { it.id }

    @Test fun `bekanntes Video springt, neues kommt hinter das laufende`() {
        assertEquals(2, drei.zu(v("c")).index)
        val neu = drei.zu(v("x"))
        assertEquals("abxc", neu.ids())
        assertEquals("x", neu.videos[neu.index].id)
        assertEquals("b", neu.voriges?.id)
    }

    @Test fun `einreihen verschiebt statt zu verdoppeln und laesst das laufende stehen`() {
        assertEquals("abxc", drei.mit(v("x"), true).ids())
        assertEquals("abcx", drei.mit(v("x"), false).ids())
        val a = drei.mit(v("a"), false)
        assertEquals("bca", a.ids())
        assertEquals("b", a.videos[a.index].id)
        assertEquals(drei, drei.mit(v("b"), true))
    }

    @Test fun `Rest einer Playlist kommt hinten dran, gemischt nur unter das Kommende`() {
        assertEquals("abcxy", drei.nachgereicht(listOf(v("b"), v("x"), v("y")), false).ids())
        val g = drei.nachgereicht(listOf(v("x"), v("y")), true)
        assertEquals("ab", g.ids().take(2))
        assertEquals("abcxy", g.ids().toList().sorted().joinToString(""))
        assertEquals(1, g.index)
    }

    @Test fun `entfernen haelt das laufende fest`() {
        val s = drei.ohne(v("a"))
        assertEquals("b", s.videos[s.index].id)
        assertEquals(drei, drei.ohne(v("b")))
        assertNull(drei.ohne(v("c")).naechstes)
    }

    @Test fun `angrenzende Abschnitte in einem Sprung`() {
        val l = listOf(Abschnitt(1000, 5000, Abschnittsart.WERBUNG), Abschnitt(4900, 9000, Abschnittsart.INTRO))
        assertEquals(9000L, l.sprungziel(1500))
        assertNull(l.sprungziel(500))
        assertNull("kurz vor dem Ende nicht mehr", l.sprungziel(8800))
    }

    @Test fun `Bildtafel findet Bogen und Kachel`() {
        val plan = "https://i.ytimg.com/sb/x/storyboard3_L\$L/\$N.jpg?sqp=1|48#27#100#10#10#0#default#sA|80#45#110#5#5#2000#M\$M#sB"
        val t = Bildtafel.aus(plan, 220_000)!!
        assertEquals(Kachel("https://i.ytimg.com/sb/x/storyboard3_L1/M2.jpg?sqp=1&sigh=sB", 2, 0, 5, 5, 80, 45), t.bei(105_000))
        assertEquals("am Ende das letzte Bild", 4, t.bei(999_999).spalte)
        assertNull(Bildtafel.aus("kaputt", 1))
        assertNull(Bildtafel.aus(null, 1))
    }
}
