package de.ranger.alltube.daten

import de.ranger.alltube.quelle.Video
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VerlaufTest {
    @get:Rule val ordner = TemporaryFolder()
    private fun v(id: String, live: Boolean = false) = Video(id, "T$id", dauerMs = 100_000, live = live, kanalId = "UC1")

    @Test fun setztFortAberNichtAmAnfangUndEnde() {
        val h = Verlauf(ordner.root.resolve("v"))
        h.merken(v("mitte"), 50_000); h.merken(v("anfang"), 5_000); h.merken(v("ende"), 97_000)
        assertEquals(listOf(50_000L, 0L, 0L, 0L), listOf("mitte", "anfang", "ende", "fremd").map(h::stelle))
    }

    @Test fun neuestesZuerstUndNachNeustartDa() {
        val d = ordner.root.resolve("v")
        Verlauf(d).apply { merken(v("a"), 1); merken(v("b"), 1); merken(v("a"), 30_000); merken(v("l", live = true), 1) }
        val h = Verlauf(d)
        assertEquals(listOf("a", "b"), h.alle.value.keys.toList())
        assertEquals(30, h.alle.value["a"]!!.prozent)
        assertEquals("UC1", h.alle.value["a"]!!.video.kanalId)
        h.leeren()
        assertEquals(0, Verlauf(d).alle.value.size)
    }

    @Test fun kaputteDateiIstLeer() {
        val d = ordner.root.resolve("v").apply { writeText("[{\"video\":") }
        assertEquals(0, Verlauf(d).alle.value.size)
    }
}
