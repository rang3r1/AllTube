package de.ranger.alltube.fernseher

import org.junit.Assert.assertEquals
import org.junit.Test

class LoungeTest {
    @Test fun `Stuecke mit Laengenangabe, auch ueber mehrere Zeilen`() {
        val da = mutableListOf<String>()
        ereignisse("51\n[[0,[\"c\",\"SID1\",\"\",8]]\n,[1,[\"S\",\"GS1\"]]]\n30\n[[2,[\"nowPlaying\",{\"videoId\":\"x\"}]]]\n".reader().buffered()) { nr, name, _ -> da += "$nr$name" }
        assertEquals(listOf("0c", "1S", "2nowPlaying"), da)
    }

    @Test fun `die Stelle laeuft weiter, aber nicht ueber das Ende`() {
        val s = TvStand("TV", spielt = true, positionMs = 1000, dauerMs = 5000, gemeldetUm = 100)
        assertEquals(3000L, s.stelle(2100))
        assertEquals(5000L, s.stelle(99_999))
        assertEquals(1000L, s.copy(spielt = false).stelle(2100))
    }
}
