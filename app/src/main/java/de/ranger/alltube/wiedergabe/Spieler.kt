package de.ranger.alltube.wiedergabe

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import de.ranger.alltube.daten.Einstellungen
import de.ranger.alltube.daten.Qualitaet
import de.ranger.alltube.daten.Sehzeit
import de.ranger.alltube.daten.Verlauf
import de.ranger.alltube.offline.Offline
import de.ranger.alltube.quelle.Abschnitt
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.ergaenzt
import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.youtube.Antwort
import de.ranger.alltube.quelle.youtube.Untertitel
import de.ranger.alltube.sprache.Textzeile
import de.ranger.alltube.sprache.Tonspur
import de.ranger.alltube.sprache.Untertitellader
import de.ranger.alltube.sprache.fassung
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** [vomHandy]: spielt die gespeicherte Fassung. [ton] null heißt Originalton. */
data class Wiedergabe(
    val video: Video, val laedt: Boolean = true, val fehler: NichtSpielbar? = null, val vomHandy: Boolean = false,
    val antwort: Antwort? = null, val weg: Weg? = null, val ton: Tonspur? = null, val qualitaet: Qualitaet = Qualitaet.AUTO,
)

/** [spur] null heißt aus oder vom Handy. */
data class Untertitelstand(val spur: Untertitel? = null, val zeilen: List<Textzeile> = emptyList(), val laedt: Boolean = false, val fehler: Boolean = false)

/** Ein übersprungener Abschnitt, solange „Rückgängig“ angeboten wird. */
data class Uebersprungen(val abschnitt: Abschnitt, val zurueckMs: Long)

/** Ab so viel Fortschritt zählt ein Fehler als neuer Vorfall, und alle Wege kommen wieder infrage (etwa bei abgelaufener URL). */
private const val NEUER_VORFALL_MS = 60_000L
/** Livestreams: Die Position bleibt stehen, deshalb zählt die gespielte Zeit. YouTube bricht hier öfter ab. */
private const val NEUER_VORFALL_LIVE_MS = 20_000L
private const val TAKT_MS = 250L
private const val MERKEN_MS = 10_000L
private const val MELDEN_MS = 180_000L
/** So viel Sehzeit geht höchstens verloren, wenn das System die App beendet. */
private const val SICHERN_MS = 300_000L
const val SCHLAF_AM_ENDE = -1L

/**
 * Spielt ein Video: gespeicherte Fassung zuerst, sonst der erste brauchbare Weg. Bricht einer ab, geht es an derselben Stelle über
 * den nächsten weiter. Nur auf dem Hauptthread.
 */
@OptIn(UnstableApi::class)
class Spieler(
    private val context: Context, private val quelle: Videoquelle, private val wegwahl: Wegwahl, private val offline: Offline,
    private val einstellungen: Einstellungen, private val verlauf: Verlauf, private val sehzeit: Sehzeit, private val untertitellader: Untertitellader,
) {
    private val scope = MainScope()
    private val bandbreite = DefaultBandwidthMeter.getSingletonInstance(context)
    private val netz = context.getSystemService(ConnectivityManager::class.java)

    private val _stand = MutableStateFlow<Wiedergabe?>(null)
    val stand: StateFlow<Wiedergabe?> = _stand
    private val _details = MutableStateFlow<Details?>(null)
    val details: StateFlow<Details?> = _details
    private val _untertitel = MutableStateFlow(Untertitelstand())
    val untertitel: StateFlow<Untertitelstand> = _untertitel
    private val _abschnitte = MutableStateFlow<List<Abschnitt>>(emptyList())
    val abschnitte: StateFlow<List<Abschnitt>> = _abschnitte
    private val _schlange = MutableStateFlow(Schlange())
    val schlange: StateFlow<Schlange> = _schlange
    private val _uebersprungen = MutableStateFlow<Uebersprungen?>(null)
    val uebersprungen: StateFlow<Uebersprungen?> = _uebersprungen
    /** Zeitpunkt nach elapsedRealtime oder [SCHLAF_AM_ENDE]. */
    private val _schlaf = MutableStateFlow<Long?>(null)
    val schlaf: StateFlow<Long?> = _schlaf

    private var auftrag: Job? = null
    private var nebenbei: Job? = null
    private var untertitelAuftrag: Job? = null
    private var takt: Job? = null
    private var weg: Weg? = null
    private var ab = 0L
    private var dateiKaputt = false
    /** Seit wann der aktuelle Weg spielt; 0, solange er noch lädt. */
    private var spieltSeit = 0L
    private val gescheitert = mutableSetOf<Weg>()

    // Von Hand für dieses Video gewählt
    private var handTon: Tonspur? = null
    private var tonVonHand = false
    private var untertitelVonHand = false
    private var handQualitaet: Qualitaet? = null
    private val nichtUeberspringen = mutableSetOf<Abschnitt>()
    /** Zuletzt an YouTube gemeldete Stelle; -1 noch nie. */
    private var gemeldetMs = -1L
    private var gemerktUm = 0L
    /** Bis wann die Sehzeit gezählt ist; 0, solange nichts läuft. */
    private var gezaehltBis = 0L
    private var ungesichertMs = 0L

    private val bildschirm = context.resources.displayMetrics.let { minOf(it.widthPixels, it.heightPixels) }.coerceIn(720, 1440)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true).setBandwidthMeter(bandbreite).setWakeMode(C.WAKE_MODE_NETWORK).build().apply {
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) = abgebrochen(error)
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) return beendet()
                    if (state != Player.STATE_READY) return
                    if (spieltSeit == 0L) spieltSeit = SystemClock.elapsedRealtime()
                    _stand.value = _stand.value?.copy(laedt = false)
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    takt?.cancel()
                    if (isPlaying) {
                        gezaehltBis = SystemClock.elapsedRealtime()
                        takt = scope.launch { while (true) { takt(); delay(TAKT_MS) } }
                    } else {
                        sehzeitSichern()
                        gezaehltBis = 0
                        merken()
                    }
                }
            })
        }

    /** Für Mediensitzung und Benachrichtigung: Vor und Zurück folgen der Warteschlange statt der Playlist des Players. */
    val sitzung: Player = object : ForwardingPlayer(player) {
        private val zusatz = intArrayOf(COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        override fun getAvailableCommands() = super.getAvailableCommands().buildUpon().addAll(*zusatz).build()
        override fun isCommandAvailable(command: Int) = command in zusatz || super.isCommandAvailable(command)
        override fun hasNextMediaItem() = naechstes() != null
        override fun hasPreviousMediaItem() = true
        override fun seekToNext() = weiter()
        override fun seekToNextMediaItem() = weiter()
        override fun seekToPrevious() = zurueck()
        override fun seekToPreviousMediaItem() = zurueck()
    }

    init {
        runCatching {
            netz.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                // Kurz warten: Direkt nach dem Verbinden scheitern Anfragen oft noch
                override fun onAvailable(network: Network) { scope.launch { delay(1_500); if (_stand.value?.fehler?.grund == Grund.NETZ) nochmal() } }
            })
        }
    }

    /** Zählt die gestarteten Playlists; so landet Nachgereichtes nicht in einer anderen. */
    var listenNr = 0
        private set
    fun nachreichen(nr: Int, rest: List<Video>, mischen: Boolean) { if (nr == listenNr) _schlange.value = _schlange.value.nachgereicht(rest, mischen) }

    /** [liste] wird zur Warteschlange, etwa eine Playlist. Ohne [abMs] geht es an der gemerkten Stelle weiter. */
    fun spielen(video: Video, liste: List<Video> = emptyList(), abMs: Long? = null) {
        if (liste.isNotEmpty()) listenNr++
        val laeuftSchon = _stand.value?.let { it.video.id == video.id && it.fehler == null } == true
        _schlange.value = if (liste.isEmpty()) _schlange.value.zu(video) else Schlange(liste, liste.indexOfFirst { it.id == video.id }.coerceAtLeast(0))
        if (laeuftSchon) { abMs?.let { player.seekTo(it) }; abspielen(); return }
        neu(video, abMs)
    }

    private fun neu(video: Video, abMs: Long?) {
        sehzeitSichern()
        merken()
        gescheitert.clear()
        nichtUeberspringen.clear()
        dateiKaputt = false
        tonVonHand = false
        handTon = null
        untertitelVonHand = false
        handQualitaet = null
        gemeldetMs = -1
        _abschnitte.value = emptyList()
        _uebersprungen.value = null
        detailsLaden(video)
        starten(video, abMs ?: verlauf.stelle(video.id))
        // Nur hier: Wer beim Laden pausiert, will nach dem Laden, einem Wegwechsel oder der Netzrückkehr keinen Ton
        player.playWhenReady = true
    }

    private var detailsVon: String? = null
    /** Am Fernseher kann zuletzt ein anderes Video gelaufen sein als hier. */
    fun detailsPassend() { _stand.value?.video?.let { if (it.id != detailsVon) detailsLaden(it) } }
    fun detailsLaden(video: Video) {
        detailsVon = video.id
        _details.value = null
        nebenbei?.cancel()
        nebenbei = scope.launch {
            launch { versuch { _abschnitte.value = quelle.abschnitte(video.id, einstellungen.ueberspringen.toSet()) } }
            versuch { _details.value = quelle.details(video.id) }
            val d = _details.value
            _stand.value?.let { s -> if (s.video.id == video.id) _stand.value = s.copy(video = s.video.ergaenzt(d)) }
        }
    }

    private suspend fun versuch(block: suspend () -> Unit) = try { block() } catch (e: CancellationException) { throw e } catch (_: Exception) {}

    /** Nach einem Like oder Abo, ohne alles neu zu laden. */
    fun detailsAendern(wie: (Details) -> Details) = _details.update { it?.let(wie) }

    fun einreihen(v: Video, gleich: Boolean) { if (_stand.value == null) spielen(v) else _schlange.value = _schlange.value.mit(v, gleich) }
    fun ausreihen(v: Video) { _schlange.value = _schlange.value.ohne(v) }

    /** Erst die Warteschlange, sonst YouTubes erster Vorschlag, der noch nicht lief. */
    private fun naechstes(): Video? = _schlange.value.let { s ->
        s.naechstes ?: _details.value?.vorschlaege?.firstOrNull { v -> !v.live && !v.short && s.videos.none { it.id == v.id } }
    }

    fun weiter() { naechstes()?.let { spielen(it) } }
    fun zurueck() { val v = _schlange.value.voriges; if (v == null || player.currentPosition > 5_000) player.seekTo(0) else spielen(v) }

    /** Nach einer Fehlermeldung an derselben Stelle noch einmal, wieder über alle Wege. */
    fun erneut() { nochmal(); player.playWhenReady = true }
    private fun nochmal() {
        gescheitert.clear()
        _stand.value?.let { if (_details.value == null) detailsLaden(it.video); starten(it.video, ab) }
    }

    /** Nach dem Ende von vorn. */
    fun abspielen() { if (player.playbackState == Player.STATE_ENDED) player.seekTo(0); player.play() }

    fun schliessen() {
        sehzeitSichern()
        merken()
        auftrag?.cancel()
        nebenbei?.cancel()
        untertitelAuftrag?.cancel()
        player.stop()
        player.clearMediaItems()
        _stand.value = null
        _schlange.value = Schlange()
        listenNr++
        _schlaf.value = null
    }

    // Auswahl während des Spielens

    fun qualitaet(q: Qualitaet) { handQualitaet = q; neuLaden() }
    fun ton(t: Tonspur?) { tonVonHand = true; handTon = t; neuLaden() }
    fun tempo(prozent: Int) { einstellungen.tempo = prozent; player.setPlaybackSpeed(prozent / 100f) }
    fun untertitel(u: Untertitel?) { untertitelVonHand = true; untertitelLaden(listOfNotNull(u)) }
    /** Null schaltet ab, 0 heißt am Ende des Videos. */
    fun schlafen(minuten: Int?) { _schlaf.value = when (minuten) { null -> null; 0 -> SCHLAF_AM_ENDE; else -> SystemClock.elapsedRealtime() + minuten * 60_000L } }
    fun rueckgaengig() {
        _uebersprungen.value?.let { nichtUeberspringen += it.abschnitt; player.seekTo(it.zurueckMs); gespart(it.zurueckMs - it.abschnitt.bisMs, -1) }
        _uebersprungen.value = null
    }

    private fun neuLaden() {
        val s = _stand.value?.takeIf { !it.vomHandy } ?: return
        val a = s.antwort
        val w = weg
        starten(s.video, player.currentPosition, if (a != null && w != null) Fund(w, a) else null)
    }

    private fun auswahl(a: Antwort): Auswahl {
        val q = handQualitaet ?: if (netz.isActiveNetworkMetered) einstellungen.qualitaetMobil else einstellungen.qualitaetWlan
        val ton = if (tonVonHand) handTon else fassung(a, einstellungen.sprachwahl).ton
        return if (q == Qualitaet.AUTO) Auswahl(bildschirm, true, ton) else Auswahl(q.hoehe, false, ton)
    }

    private fun starten(video: Video, position: Long, schonDa: Fund? = null) {
        auftrag?.cancel()
        player.stop()
        ab = position
        spieltSeit = 0
        val alt = _stand.value?.takeIf { it.video.id == video.id }
        _stand.value = alt?.copy(laedt = true, fehler = null) ?: Wiedergabe(video)
        if (alt == null) { untertitelAuftrag?.cancel(); _untertitel.value = Untertitelstand() }
        auftrag = scope.launch {
            try {
                val datei = if (dateiKaputt) null else offline.dateien(video.id)
                if (datei != null) {
                    weg = null
                    _stand.value = Wiedergabe(video, vomHandy = true)
                    _untertitel.value = Untertitelstand(zeilen = offline.untertitel(video.id))
                    einsetzen(lokal(context, datei.first, datei.second, video.mediaItem()), position)
                    return@launch
                }
                var vorhanden = schonDa
                while (true) {
                    val f = vorhanden ?: wegwahl.finden(video.id, gescheitert, live = video.live)
                    vorhanden = null
                    val a = auswahl(f.antwort)
                    // Aus einem Link geöffnet: Die Sitzungsmeldung braucht den Titel jetzt, sonst bleibt sie leer
                    if (video.titel.isEmpty() && f.antwort.originaltitel.isNullOrEmpty()) withTimeoutOrNull(2_000) { _details.first { it != null } }
                    val benannt = video.ergaenzt(_details.value, f.antwort.originaltitel)
                    val q = f.quelle(a, bandbreite, benannt.mediaItem())
                    if (q == null) { gescheitert += f.weg; continue }
                    weg = f.weg
                    wegwahl.notieren(video.id, f.weg.name, "spielt")
                    val gewaehlt = if (a.auto) Qualitaet.AUTO else Qualitaet.entries.first { it.hoehe == a.maxHoehe }
                    _stand.value = Wiedergabe(benannt.copy(live = f.antwort.live), antwort = f.antwort, weg = f.weg, ton = a.ton, qualitaet = gewaehlt)
                    if (!untertitelVonHand && _untertitel.value.zeilen.isEmpty())
                        untertitelLaden(if (a.ton == null) fassung(f.antwort, einstellungen.sprachwahl).untertitel else emptyList())
                    einsetzen(q, if (f.antwort.live) C.TIME_UNSET else position)
                    return@launch
                }
            } catch (e: NichtSpielbar) {
                _stand.value = Wiedergabe(video, laedt = false, fehler = e)
            }
        }
    }

    private fun untertitelLaden(wahl: List<Untertitel>) {
        untertitelAuftrag?.cancel()
        val spur = wahl.firstOrNull()
        _untertitel.value = Untertitelstand(spur, laedt = spur != null)
        if (spur == null) return
        untertitelAuftrag = scope.launch {
            _untertitel.value = try { Untertitelstand(spur, untertitellader.laden(wahl)) } catch (e: CancellationException) { throw e } catch (e: Exception) { Untertitelstand(spur, fehler = true) }
        }
    }

    private fun einsetzen(quelle: MediaSource, position: Long) {
        player.setMediaSource(quelle, position)
        player.setPlaybackSpeed(if (_stand.value?.video?.live == true) 1f else einstellungen.tempo / 100f)
        player.prepare()
    }

    private fun takt() {
        val stelle = player.currentPosition
        val jetzt = SystemClock.elapsedRealtime()
        zaehlen(jetzt)
        if (ungesichertMs > SICHERN_MS) sehzeitSichern()
        _schlaf.value?.let { if (it > 0 && jetzt >= it) { _schlaf.value = null; player.pause(); return } }
        if (jetzt - gemerktUm > MERKEN_MS) { gemerktUm = jetzt; merken(auchMelden = false) }
        if (if (gemeldetMs < 0) stelle - ab > 10_000 else stelle - gemeldetMs > MELDEN_MS) melden(stelle)
        val offen = _abschnitte.value - nichtUeberspringen
        val ziel = offen.sprungziel(stelle) ?: return
        val meldung = Uebersprungen(offen.first { stelle >= it.vonMs && stelle < it.bisMs }, stelle)
        player.seekTo(ziel)
        gespart(ziel - stelle, 1)
        _uebersprungen.value = meldung
        scope.launch { delay(5_000); if (_uebersprungen.value === meldung) _uebersprungen.value = null }
    }

    private fun zaehlen(jetzt: Long) {
        if (gezaehltBis > 0 && einstellungen.verlaufFuehren) ungesichertMs += jetzt - gezaehltBis
        if (gezaehltBis > 0) gezaehltBis = jetzt
    }

    /** Schreibt das bisher Gezählte weg; muss laufen, bevor ein anderes Video drankommt. */
    fun sehzeitSichern() {
        zaehlen(SystemClock.elapsedRealtime())
        val ms = ungesichertMs
        ungesichertMs = 0
        _stand.value?.video?.let { sehzeit.merken(it, ms, _details.value?.kanalBild) }
    }

    private fun gespart(ms: Long, spruenge: Int) {
        if (einstellungen.verlaufFuehren) _stand.value?.video?.let { sehzeit.merken(it, 0, gespartMs = ms * 100 / einstellungen.tempo, spruenge = spruenge) }
    }

    private fun merken(auchMelden: Boolean = true) {
        val v = _stand.value?.video ?: return
        val stelle = player.currentPosition
        if (!einstellungen.verlaufFuehren || v.live || spieltSeit == 0L || stelle < 3_000) return
        verlauf.merken(v.copy(dauerMs = player.duration.takeIf { it > 0 } ?: v.dauerMs), stelle)
        if (auchMelden && gemeldetMs >= 0 && kotlin.math.abs(stelle - gemeldetMs) > 5_000) melden(stelle)
    }

    /** An YouTubes Verlauf, damit andere Geräte an derselben Stelle weiterspielen. */
    private fun melden(stelle: Long) {
        val v = _stand.value?.video ?: return
        if (!einstellungen.verlaufFuehren || v.live) return
        gemeldetMs = stelle
        scope.launch { versuch { quelle.position(v.id, stelle / 1000f) } }
    }

    private fun beendet() {
        val v = _stand.value?.video
        if (v != null && !v.live && einstellungen.verlaufFuehren && player.duration > 0) {
            verlauf.merken(v.copy(dauerMs = player.duration), player.duration)
            melden(player.duration)
        }
        if (_schlaf.value == SCHLAF_AM_ENDE) { _schlaf.value = null; return }
        // Eine Warteschlange läuft auch ohne „Automatisch weiter“ durch
        if (einstellungen.autoplay || _schlange.value.naechstes != null) weiter()
    }

    private fun abgebrochen(e: PlaybackException) {
        val video = _stand.value?.video ?: return
        val stelle = player.currentPosition
        wegwahl.notieren(video.id, weg?.name ?: "Handy", "abgebrochen: ${e.errorCodeName}")
        val lief = spieltSeit != 0L && SystemClock.elapsedRealtime() - spieltSeit > NEUER_VORFALL_LIVE_MS
        if (if (weg?.live == true) lief else stelle - ab > NEUER_VORFALL_MS) gescheitert.clear()
        val ohneNetz = e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        if (weg != null && ohneNetz) {
            // Ein anderer Weg hülfe ohne Netz nicht
            ab = stelle
            _stand.value = Wiedergabe(video, laedt = false, fehler = NichtSpielbar(Grund.NETZ, null))
            return
        }
        weg?.let { gescheitert += it; wegwahl.sperren(it, SPERRE_FEHLER_MS) } ?: run { dateiKaputt = true }
        starten(video, stelle)
    }
}

private fun Video.mediaItem(): MediaItem = MediaItem.Builder().setMediaId(id).setMediaMetadata(
    MediaMetadata.Builder().setTitle(titel).setArtist(kanal ?: zusatz.ifEmpty { null }).setArtworkUri(bildUrl?.let(Uri::parse)).build(),
).build()
