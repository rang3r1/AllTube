package de.ranger.alltube.ui

import de.ranger.alltube.FakeQuelle
import de.ranger.alltube.quelle.Liste
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ListenstandTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val a = Video("a", "A")
    private val b = Video("b", "B")

    @Test fun zeigtVorabGeladenesBisAllesDaIst() {
        val antwort = CompletableDeferred<Liste>()
        val l = Listenstand(FakeQuelle(), scope, { listOf(a) }) { antwort.await() }
        l.neu()
        assertEquals(listOf(a), l.eintraege); assertTrue(l.laedt)
        antwort.complete(Liste(listOf(a, b)))
        assertEquals(listOf(a, b), l.eintraege)
    }

    @Test fun nichtsVorabBleibtBeimLadezeichen() {
        val l = Listenstand(FakeQuelle(), scope) { CompletableDeferred<Liste>().await() }
        l.neu()
        assertNull(l.eintraege)
    }

    private fun seiten(scheitertBei: Int = -1, bis: Int = 3) = object : FakeQuelle() {
        override suspend fun weiter(l: Liste): Liste {
            val n = l.weiter as Int
            if (n == scheitertBei) throw IOException()
            return Liste(listOf(Video("v$n", "")), (n + 1).takeIf { it <= bis })
        }
    }

    @Test fun ladtBisZumEnde() = runTest {
        val l = Listenstand(seiten(), scope) { Liste(listOf(a), 1) }.apply { neu() }
        assertEquals(listOf("a", "v1", "v2", "v3"), l.alles().map { it.id })
    }

    @Test fun unvollstaendigIstEinFehler() = runTest {
        val l = Listenstand(seiten(scheitertBei = 2), scope) { Liste(listOf(a), 1) }.apply { neu() }
        assertTrue(runCatching { l.alles() }.exceptionOrNull() is IOException)
        assertEquals("Geladenes bleibt", listOf("a", "v1"), l.eintraege!!.map { it.id })
    }

    @Test fun endloserMixHoertAuf() = runTest {
        val l = Listenstand(seiten(bis = Int.MAX_VALUE), scope) { Liste(listOf(a), 1) }.apply { neu() }
        assertEquals(5_000, l.alles().size)
    }
}
