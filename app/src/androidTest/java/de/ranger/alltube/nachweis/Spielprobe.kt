package de.ranger.alltube.nachweis

import android.util.Log
import androidx.media3.common.Player
import androidx.test.platform.app.InstrumentationRegistry
import de.ranger.alltube.AllTubeApp
import de.ranger.alltube.daten.Sehzeit
import de.ranger.alltube.daten.Verlauf
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.youtube.YtZugang
import de.ranger.alltube.sprache.Untertitellader
import de.ranger.alltube.wiedergabe.Spieler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Pause beim Laden und Neustart nach dem Ende, mit echtem Player: scripts/live.sh Spielprobe PROBE. Meldet nichts ans Konto. */
class Spielprobe {
    private suspend fun warte(was: String, bis: () -> Boolean) = withTimeout(90_000) { while (!bis()) delay(50); Log.i("AllTube", "PROBE|$was") }

    @Test fun pauseUndNeustart(): Unit = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as AllTubeApp
        val quelle = object : Videoquelle by YtZugang { override suspend fun position(id: String, sekunden: Float) {} }
        fun datei(name: String) = File(app.cacheDir, name).apply { delete() }
        withContext(Dispatchers.Main) {
            val s = Spieler(app, quelle, app.wegwahl, app.offline, app.einstellungen, Verlauf(datei("probe.json")), Sehzeit(datei("probe.jsonl")), Untertitellader(web = { null }) { throw java.io.IOException() })
            val p = s.player
            try {
                s.spielen(Video("jNQXAC9IVRw", "Me at the zoo"))
                p.pause()
                s.schlafen(0) // sonst folgt am Ende das nächste Video
                warte("geladen") { s.stand.value?.laedt == false }
                assertTrue("lädt ohne Fehler", s.stand.value?.fehler == null)
                delay(1_500)
                assertFalse("Pause beim Laden bleibt", p.playWhenReady)
                s.abspielen()
                warte("spielt") { p.isPlaying }
                p.seekTo(p.duration - 300)
                warte("zu Ende") { p.playbackState == Player.STATE_ENDED }
                s.abspielen()
                warte("spielt von vorn") { p.isPlaying && p.currentPosition < 5_000 }
            } finally { s.schliessen(); p.release() }
        }
    }
}
