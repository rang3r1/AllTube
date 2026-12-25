package de.ranger.alltube.wiedergabe

import de.ranger.alltube.FakeQuelle
import de.ranger.alltube.antwort
import de.ranger.alltube.format
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WegwahlTest {
    private var zeit = 1_000_000L
    private val direkt = antwort(formate = listOf(format(1, "audio/webm", "u")))
    private fun wahl(q: FakeQuelle) = Wegwahl(q) { zeit }
    private suspend fun grund(q: FakeQuelle, nurDirekt: Boolean = false) =
        (runCatching { wahl(q).finden("v", nurDirekt = nurDirekt) }.exceptionOrNull() as NichtSpielbar).grund

    @Test fun direktZuerst() = runTest { assertEquals(Weg.DIREKT, wahl(FakeQuelle { direkt }).finden("v").weg) }

    @Test fun ohneDirekteUrlsUebernimmtSabr() = runTest {
        val q = FakeQuelle { antwort(formate = listOf(format(1, "audio/webm", null)), sabr = "s") }
        assertEquals(Weg.SABR_TV, wahl(q).finden("v").weg)
        q.konto = false
        assertEquals(Weg.SABR_WEB, wahl(q).finden("v").weg)
    }

    @Test fun botPruefungSperrtDenWegFuerZehnMinuten() = runTest {
        val q = FakeQuelle { if (it == "TV_DOWNGRADED") antwort(status = "Sign in to confirm you’re not a bot") else antwort(sabr = "s") }
        val w = wahl(q)
        w.finden("v"); q.gefragt.clear(); w.finden("w")
        assertEquals(listOf("TV"), q.gefragt)
        zeit += SPERRE_BOT_MS + 1; q.gefragt.clear(); w.finden("x")
        assertEquals("TV_DOWNGRADED", q.gefragt.first())
    }

    @Test fun alleGesperrtFragtTrotzdem() = runTest {
        val w = wahl(FakeQuelle { direkt })
        Weg.entries.forEach { w.sperren(it, 60_000) }
        assertEquals(Weg.DIREKT, w.finden("v").weg)
    }

    @Test fun gescheiterteWegeWerdenAusgelassen() = runTest {
        assertEquals(Weg.SABR_TV, wahl(FakeQuelle { antwort(formate = direkt.formate, sabr = "s") }).finden("v", setOf(Weg.DIREKT)).weg)
    }

    @Test fun offlineNimmtNurLadbareDateien() = runTest { assertEquals(Grund.VIDEO, grund(FakeQuelle { antwort(sabr = "s") }, nurDirekt = true)) }

    @Test fun gruendeWerdenUnterschieden() = runTest {
        assertEquals(Grund.NETZ, grund(FakeQuelle { null }))
        assertEquals(Grund.ALTER, grund(FakeQuelle { antwort(status = "Sign in to confirm your age") }))
        assertEquals(Grund.VIDEO, grund(FakeQuelle { antwort(status = "Video unavailable") }))
        val gemischt = FakeQuelle { antwort(status = if (it == "WEB") "Video unavailable" else "Melde dich an, um zu bestätigen, dass du kein Bot bist") }
        assertEquals(Grund.BOT, grund(gemischt))
    }

    @Test fun livestreamNimmtDieLivewege() = runTest {
        val q = FakeQuelle { antwort(live = true, hls = "h", sabr = "s") }
        assertEquals(Weg.LIVE_VISION, wahl(q).finden("v", live = true).weg)
        assertEquals(listOf("VISIONOS"), q.gefragt)
        assertEquals(Weg.LIVE_VR, wahl(q).finden("v", setOf(Weg.LIVE_VISION), live = true).weg)
    }

    @Test fun unerkannterLivestreamWechseltDieWege() = runTest {
        assertEquals(Weg.LIVE_VISION, wahl(FakeQuelle { antwort(live = true, hls = "h") }).finden("v").weg)
    }

    @Test fun livestreamLaesstSichNichtSpeichern() = runTest {
        assertEquals(Grund.VIDEO, grund(FakeQuelle { antwort(live = true, hls = "h") }, nurDirekt = true))
    }
}
