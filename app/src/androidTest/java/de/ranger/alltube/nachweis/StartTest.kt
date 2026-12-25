package de.ranger.alltube.nachweis

import de.ranger.alltube.quelle.youtube.YtZugang
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vertrag mit dem echten YouTube: Die Submodule antworten in dieser App. */
class StartTest {
    @Test fun bereicheLiefernEintraege() = runBlocking {
        val n = YtZugang.bereiche()
        android.util.Log.i("AllTube", "BEREICHE $n")
        assertTrue("Musik, Gaming, Nachrichten, Live: $n", n.drop(1).all { it > 0 })
        if (YtZugang.istAngemeldet()) assertTrue("Start leer trotz Konto", n[0] > 0)
    }

    @Test fun visionosLiefertFormate() = runBlocking {
        val a = YtZugang.laden("VISIONOS", "aqz-KE-bpKQ")!!
        assertTrue("Status ${a.status}", a.formate.isNotEmpty())
        assertTrue(a.dauerMs > 600_000)
    }
}
