package de.ranger.alltube.nachweis

import android.graphics.SurfaceTexture
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Spielt eine Quelle wie ein Zuschauer: 90 s echte Zeit mit doppeltem Tempo (also 3 Minuten Video und länger als die rund 60 s,
 * nach denen YouTube ungeprüfte Sitzungen abbricht), 10 s vor das Ende, dann zurück auf 30 s. -e tempo 1 für ausgelassene Bilder im Alltag.
 */
@OptIn(UnstableApi::class)
class Messlauf(private val spielMs: Long = 90_000) {
    private class Abbruch(val wo: String, val grund: String) : Exception()

    private val instr = InstrumentationRegistry.getInstrumentation()
    private lateinit var player: ExoPlayer
    private val tempo = InstrumentationRegistry.getArguments().getString("tempo", "2").toFloat()

    private fun <T> main(block: () -> T): T { var r: Result<T>? = null; instr.runOnMainSync { r = runCatching(block) }; return r!!.getOrThrow() }

    private fun warten(wo: String, limitMs: Long, bis: () -> Boolean) {
        val ende = SystemClock.elapsedRealtime() + limitMs
        while (!main { player.playerError?.let { throw Abbruch(wo, grund(it)) }; bis() }) {
            if (SystemClock.elapsedRealtime() > ende) throw Abbruch(wo, main { "Zeit abgelaufen bei ${player.currentPosition / 1000} s, Zustand ${player.playbackState}, Puffer ${player.totalBufferedDuration} ms, laedt ${player.isLoading}" })
            SystemClock.sleep(200)
        }
    }

    /** Ursache ohne URL: HTTP-Code oder Klassen und kurzer Text der innersten Ausnahme. */
    private fun grund(t: Throwable): String {
        val kette = generateSequence(t) { it.cause }.toList()
        kette.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.let { return "HTTP ${it.responseCode}" }
        return kette.last().let { "${it.javaClass.simpleName} ${it.message.orEmpty().substringBefore("http").take(60)}" }
    }

    /** Eine Zeile MESSUNG|video|weg|ergebnis|startMs|hoehe|bilder|ausgelassen|grund ins Log; true, wenn bestanden. */
    fun messen(video: String, weg: String, hoeheVorhanden: Int, quelle: MediaSource): Boolean {
        val textur = SurfaceTexture(false).apply { setDefaultBufferSize(1280, 720) }
        val flaeche = Surface(textur)
        var startMs = -1L
        val fehler = try {
            val start = SystemClock.elapsedRealtime()
            main {
                player = ExoPlayer.Builder(instr.targetContext).build().apply {
                    volume = 0f; setVideoSurface(flaeche); setPlaybackSpeed(tempo); addAnalyticsListener(androidx.media3.exoplayer.util.EventLogger("AllTubeEreignis")); setMediaSource(quelle); prepare(); play()
                }
            }
            warten("Start", 30_000) { player.isPlaying && player.currentPosition > 0 }
            startMs = SystemClock.elapsedRealtime() - start
            val dauer = main { player.duration }
            val ziel = minOf((spielMs * tempo).toLong(), dauer - 1_000)
            warten("Spielen", spielMs + 60_000) { player.currentPosition >= ziel || player.playbackState == Player.STATE_ENDED }
            if (dauer > 60_000) {
                main { player.seekTo(dauer - 10_000) }
                warten("Ende", 40_000) { player.playbackState == Player.STATE_ENDED }
                main { player.seekTo(30_000); player.play() }
                warten("Zurück", 30_000) { player.isPlaying && player.currentPosition in 38_000..60_000 }
            }
            val hoehe = main { player.videoSize.height }
            when {
                main { player.videoDecoderCounters?.renderedOutputBufferCount ?: 0 } < 20 -> "Bild: keine Bilder"
                hoehe < minOf(720, hoeheVorhanden) -> "Bild: nur ${hoehe}p"
                else -> null
            }
        } catch (e: Abbruch) { "${e.wo}: ${e.grund}" }
        val hoehe = main { player.videoSize.height }
        val bilder = main { player.videoDecoderCounters?.renderedOutputBufferCount ?: 0 }
        val ausgelassen = main { player.videoDecoderCounters?.droppedBufferCount ?: 0 }
        main { player.release() }
        flaeche.release(); textur.release()
        Log.i("AllTube", "MESSUNG|$video|$weg|${if (fehler == null) "ok" else "FEHLER"}|$startMs|$hoehe|$bilder|$ausgelassen|${fehler.orEmpty()}")
        return fehler == null
    }
}
