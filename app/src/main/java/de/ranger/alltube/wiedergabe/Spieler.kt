package de.ranger.alltube.wiedergabe

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import de.ranger.alltube.offline.Offline
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** [vomHandy]: spielt die gespeicherte Fassung. */
data class Wiedergabe(val video: Video, val laedt: Boolean = true, val fehler: NichtSpielbar? = null, val vomHandy: Boolean = false)

/** Ab so viel Fortschritt zählt ein Fehler als neuer Vorfall, und alle Wege kommen wieder infrage (etwa bei abgelaufener URL). */
private const val NEUER_VORFALL_MS = 60_000L
/** Livestreams: Die Position bleibt stehen, deshalb zählt die gespielte Zeit. YouTube bricht hier öfter ab. */
private const val NEUER_VORFALL_LIVE_MS = 20_000L

/**
 * Spielt ein Video: gespeicherte Fassung zuerst, sonst der erste brauchbare Weg. Bricht einer ab, geht es an derselben Stelle über
 * den nächsten weiter. Nur auf dem Hauptthread.
 */
@OptIn(UnstableApi::class)
class Spieler(private val context: Context, private val wegwahl: Wegwahl, private val offline: Offline) {
    private val scope = MainScope()
    private val bandbreite = DefaultBandwidthMeter.getSingletonInstance(context)
    private val _stand = MutableStateFlow<Wiedergabe?>(null)
    val stand: StateFlow<Wiedergabe?> = _stand
    private var auftrag: Job? = null
    private var weg: Weg? = null
    private var ab = 0L
    private var dateiKaputt = false
    /** Seit wann der aktuelle Weg spielt; 0, solange er noch lädt. */
    private var spieltSeit = 0L
    private val gescheitert = mutableSetOf<Weg>()

    // shortcut: höchstens 1080p, bis die Qualität wählbar ist (M4)
    private val maxHoehe = context.resources.displayMetrics.let { minOf(it.widthPixels, it.heightPixels) }.coerceIn(720, 1080)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true).setBandwidthMeter(bandbreite).build().apply {
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) = abgebrochen(error)
                override fun onPlaybackStateChanged(state: Int) {
                    if (state != Player.STATE_READY) return
                    if (spieltSeit == 0L) spieltSeit = SystemClock.elapsedRealtime()
                    _stand.value = _stand.value?.copy(laedt = false)
                }
            })
        }

    fun spielen(video: Video) {
        if (_stand.value?.let { it.video.id == video.id && it.fehler == null } == true) return
        gescheitert.clear()
        dateiKaputt = false
        starten(video, 0)
    }

    /** Nach einer Fehlermeldung an derselben Stelle noch einmal, wieder über alle Wege. */
    fun erneut() {
        gescheitert.clear()
        _stand.value?.let { starten(it.video, ab) }
    }

    fun schliessen() {
        auftrag?.cancel()
        player.stop()
        player.clearMediaItems()
        _stand.value = null
    }

    private fun starten(video: Video, position: Long) {
        auftrag?.cancel()
        player.stop()
        ab = position
        _stand.value = Wiedergabe(video)
        auftrag = scope.launch {
            try {
                val datei = if (dateiKaputt) null else offline.dateien(video.id)
                if (datei != null) {
                    weg = null
                    _stand.value = Wiedergabe(video, vomHandy = true)
                    einsetzen(lokal(context, datei.first, datei.second), position)
                    return@launch
                }
                while (true) {
                    val fund = wegwahl.finden(video.id, gescheitert, live = video.live)
                    val quelle = fund.quelle(maxHoehe, bandbreite)
                    if (quelle == null) { gescheitert += fund.weg; continue }
                    weg = fund.weg
                    wegwahl.notieren(video.id, fund.weg.name, "spielt")
                    einsetzen(quelle, if (fund.antwort.live) C.TIME_UNSET else position)
                    return@launch
                }
            } catch (e: NichtSpielbar) {
                _stand.value = Wiedergabe(video, laedt = false, fehler = e)
            }
        }
    }

    private fun einsetzen(quelle: MediaSource, position: Long) {
        spieltSeit = 0
        player.setMediaSource(quelle, position)
        player.prepare()
        player.play()
    }

    private fun abgebrochen(e: PlaybackException) {
        val video = _stand.value?.video ?: return
        val stelle = player.currentPosition
        wegwahl.notieren(video.id, weg?.name ?: "Handy", "abgebrochen: ${e.errorCodeName}")
        val lief = spieltSeit != 0L && SystemClock.elapsedRealtime() - spieltSeit > NEUER_VORFALL_LIVE_MS
        if (if (weg?.live == true) lief else stelle - ab > NEUER_VORFALL_MS) gescheitert.clear()
        val netz = e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        if (weg != null && netz) {
            // Ein anderer Weg hülfe ohne Netz nicht
            ab = stelle
            _stand.value = Wiedergabe(video, laedt = false, fehler = NichtSpielbar(Grund.NETZ, null))
            return
        }
        weg?.let { gescheitert += it; wegwahl.sperren(it, SPERRE_FEHLER_MS) } ?: run { dateiKaputt = true }
        starten(video, stelle)
    }
}
