package de.ranger.alltube.ui

import de.ranger.alltube.FakeQuelle
import de.ranger.alltube.quelle.Liste
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
