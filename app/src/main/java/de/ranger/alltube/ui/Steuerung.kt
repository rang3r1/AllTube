package de.ranger.alltube.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.OrientationEventListener
import android.net.ConnectivityManager
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.ranger.alltube.AllTubeApp
import de.ranger.alltube.R
import de.ranger.alltube.daten.Meldewahl
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.meldung.NeueVideos
import de.ranger.alltube.daten.Startknopf
import de.ranger.alltube.daten.Startthema
import de.ranger.alltube.daten.Ziel
import de.ranger.alltube.daten.mit
import de.ranger.alltube.daten.wert
import de.ranger.alltube.fernseher.Tv
import de.ranger.alltube.offline.OfflineVideo
import de.ranger.alltube.offline.Stufe
import de.ranger.alltube.quelle.Bewertung
import de.ranger.alltube.quelle.Eintrag
import de.ranger.alltube.quelle.Glocke
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Kanalangaben
import de.ranger.alltube.quelle.Link
import de.ranger.alltube.quelle.Liste
import de.ranger.alltube.quelle.Playlist
import de.ranger.alltube.quelle.Reiter
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.linkAus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException

/** Eine nachladende Liste, die Seitenwechsel übersteht. [vorab] steht schon da, solange die erste Ladung dauert. */
@Stable
class Listenstand(private val quelle: Videoquelle, private val scope: CoroutineScope, private val vorab: () -> List<Eintrag> = { emptyList() }, private val holen: suspend () -> Liste) {
    /** Null, solange noch nichts geladen ist. */
    var eintraege by mutableStateOf<List<Eintrag>?>(null)
        private set
    var laedt by mutableStateOf(false)
        private set
    var fehler by mutableStateOf(false)
        private set
    var weiter by mutableStateOf<Any?>(null)
        private set

    fun neu() {
        if (eintraege == null) eintraege = vorab().ifEmpty { null }
        laden { holen().let { it.eintraege to it.weiter } }
    }
    fun mehr() {
        val w = weiter ?: return
        laden { quelle.weiter(Liste(emptyList(), w)).let { n -> (eintraege.orEmpty() + n.eintraege).distinctBy { it.id } to n.weiter } }
    }
    fun ohne(id: String) { eintraege = eintraege?.filter { it.id != id } }

    /** Lädt bis zum Ende; wirft, wenn eine Ladung scheitert. */
    suspend fun alles(): List<Eintrag> {
        // Mixe hören nie auf, Playlists fassen höchstens 5000
        while (weiter != null && eintraege.orEmpty().size < 5_000) {
            val vorher = weiter
            mehr()
            lauf?.join()
            if (fehler || weiter === vorher) throw IOException("Liste unvollständig")
        }
        return eintraege.orEmpty()
    }

    private var lauf: Job? = null
    private fun laden(block: suspend () -> Pair<List<Eintrag>, Any?>) {
        if (laedt) return
        laedt = true
        lauf = scope.launch {
            try { val (e, w) = block(); eintraege = e; weiter = w; fehler = false } catch (e: CancellationException) { throw e } catch (e: Exception) { fehler = true } finally { laedt = false }
        }
    }
}

/** Blätter, die von überall aufgehen. */
sealed interface Blatt {
    data class Aktionen(val video: Video, val liste: Listenstand? = null, val playlist: Playlist? = null) : Blatt
    data class Speichern(val video: Video) : Blatt
    data class Merken(val video: Video) : Blatt
    data object Mehr : Blatt
    data object Menue : Blatt
    data object Themen : Blatt
    /** Neues Thema, oder [alt] ändern; [vorlage] füllt die Suchwörter. */
    data class Thema(val alt: Startthema.Eigen? = null, val vorlage: String = "", val filter: Suchfilter = Suchfilter()) : Blatt
    /** Neues Thema aus Kanälen, auf Wunsch schon mit [kanal], oder [alt] ändern. */
    data class Gruppe(val alt: Startthema.Gruppe? = null, val kanal: Kanal? = null) : Blatt
    data class Zuthema(val kanal: Kanal) : Blatt
    data class Kanalinfo(val name: String, val angaben: Kanalangaben) : Blatt
    data object Knoepfe : Blatt
    data object Mediathek : Blatt
    data object Plaetze : Blatt
    /** Was in der Zeile unter dem Video keinen Platz hat. */
    data class Mehrknoepfe(val video: Video) : Blatt
    data object Fernseher : Blatt
    data object Tempo : Blatt
    data object Qualitaet : Blatt
    data object Sprache : Blatt
    data object Timer : Blatt
    data object Schlange : Blatt
}

/** Zustand und Aktionen, die alle Seiten teilen. */
@Stable
class Steuerung(private val app: AllTubeApp) {
    val quelle get() = app.quelle
    val wegwahl get() = app.wegwahl
    val offline get() = app.offline
    val spieler get() = app.spieler
    val einstellungen get() = app.einstellungen
    val verlauf get() = app.verlauf
    val sehzeit get() = app.sehzeit
    val fernseher get() = app.fernseher
    val updates get() = app.updates

    val stapel = mutableStateListOf(einstellungen.leiste.first())
    val ziel get() = stapel.last()
    /** Videoseite offen; sonst läuft das Video unten klein weiter. */
    var gross by mutableStateOf(false)
    var blatt by mutableStateOf<Blatt?>(null)
    var activity: Activity? = null
    var meldungenErlauben: () -> Unit = {}
    /** Null, bis die Quelle geantwortet hat. */
    var angemeldet by mutableStateOf<Boolean?>(null)
        private set

    private val listen = mutableMapOf<String, Listenstand>()
    fun liste(schluessel: String, vorab: () -> List<Eintrag> = { emptyList() }, holen: suspend () -> Liste) = listen.getOrPut(schluessel) { Listenstand(quelle, app.scope, vorab, holen) }
    /** Nach An- oder Abmelden gilt nichts Geladenes mehr. */
    fun kontoGewechselt() { listen.clear(); aboKanaele = null; themenAuftrag?.cancel(); themen = emptyList(); themenVeraltet = true; kontoPruefen() }
    fun kontoPruefen() { app.scope.launch { angemeldet = quelle.angemeldet() } }

    private val aktionen = Kontoaktionen(quelle, einstellungen) { spieler.detailsAendern(it) }
    var aboKanaele by aktionen::aboKanaele
        private set
    fun aboKanaeleLaden() { if (angemeldet == true && aboKanaele == null) app.scope.launch { try { aboKanaele = quelle.kanaele() } catch (e: CancellationException) { throw e } catch (_: Exception) {} } }

    // Themen der Startseite

    /** Schlüssel des gewählten Knopfs. */
    var startwahl by mutableStateOf<String?>(null)
    var themen by mutableStateOf<List<Reiter>>(emptyList())
        private set
    var themenVeraltet by mutableStateOf(true)
    private var themenAuftrag: Job? = null
    /** Scheitert das, fehlen nur YouTubes Knöpfe; das nächste Auffrischen von „Für dich“ versucht es erneut. */
    fun themenLaden() {
        if (!themenVeraltet || angemeldet != true) return
        themenVeraltet = false
        themenAuftrag?.cancel()
        themenAuftrag = app.scope.launch {
            try { val neu = quelle.themen(); listen.keys.removeAll { it.startsWith("yt:") }; themen = neu } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
    }
    /** Zuerst das schon Geladene. Beim Auffrischen kann YouTube das Thema weglassen, dann bleibt der alte Stand. */
    fun themenliste(name: String): Listenstand {
        var erst = true
        fun da() = themen.firstOrNull { it.titel == name }
        return liste("yt:$name") {
            if (!erst) quelle.themen().let { neu -> themen = neu + listOfNotNull(da()).filter { neu.none { n -> n.titel == name } } }
            erst = false
            da()?.liste ?: Liste(emptyList())
        }
    }
    fun bearbeiten(t: Startthema.Benannt) { blatt = when (t) { is Startthema.Eigen -> Blatt.Thema(t); is Startthema.Gruppe -> Blatt.Gruppe(t) } }
    fun themaAnlegen(t: Startthema.Benannt, statt: Startthema.Benannt? = null) {
        einstellungen.themen = einstellungen.themen.mit(t, statt)
        startwahl = Startknopf(t).schluessel
        hinweis(R.string.thema_gespeichert)
    }

    // Gehen

    fun gehe(s: Seite) = gehe(Ziel.Fest(s))
    fun gehe(z: Ziel) {
        blatt = null
        gross = false
        when (z) { is Ziel.Playlistziel -> einstellungen.geoeffnet(z.playlist.id); is Ziel.Kanalziel -> einstellungen.geoeffnet(z.kanal.id); else -> {} }
        if (z != ziel) stapel += z
    }
    /** Tipp auf die Leiste oder Einstieg von außen: beginnt neu. Alles andere legt sich mit [gehe] auf die aktuelle Seite, damit Zurück dorthin führt. */
    fun wechseln(z: Ziel) { gehe(z); stapel.clear(); stapel += z }
    fun kanal(k: Kanal) = gehe(Ziel.Kanalziel(k))
    fun kanal(v: Video) { v.kanalId?.let { kanal(Kanal(it, v.kanal.orEmpty())) } }
    /** Falsch, wenn es nichts mehr zurückzugehen gibt. */
    fun zurueck(): Boolean {
        if (stapel.size > 1) { stapel.removeAt(stapel.lastIndex); return true }
        val erste = einstellungen.leiste.first()
        if (ziel == erste) return false
        stapel[0] = erste
        return true
    }

    fun spielen(v: Video, liste: List<Video> = emptyList(), abMs: Long? = null) {
        blatt = null
        gross = true
        if (fernseher.stand.value != null) { spieler.detailsLaden(v); fernseher.naechstes(v, abMs ?: 0) } else spieler.spielen(v, liste, abMs)
    }

    /** Eine Playlist ab [v]: beginnt sofort mit dem Geladenen, der Rest kommt nach. */
    fun spielenAb(v: Video, stand: Listenstand, mischen: Boolean = false) {
        val da = stand.eintraege.orEmpty().filterIsInstance<Video>()
        spielen(v, if (mischen) listOf(v) + (da - v).shuffled() else da)
        // Der Fernseher kennt keine Warteschlange
        if (stand.weiter == null || fernseher.stand.value != null) return
        val nr = spieler.listenNr
        tun { val rest = stand.alles().filterIsInstance<Video>() - da.toSet(); spieler.nachreichen(nr, rest, mischen) }
    }

    fun allesSpeichern(stand: Listenstand) {
        fun sichern() = stand.eintraege.orEmpty().filterIsInstance<Video>().filter { !it.live && !it.geplant && it.id !in offline.videos.value }.forEach { speichern(it, einstellungen.stufe) }
        sichern()
        if (stand.weiter != null) tun { stand.alles(); sichern() }
    }

    /** Links, geteilter Text, Kurzbefehle und Benachrichtigungen. */
    fun oeffnen(i: Intent) {
        wert<Seite>(i.getStringExtra("seite"))?.let { return wechseln(Ziel.Fest(it)) }
        val text = i.dataString ?: i.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val l = linkAus(text)
        if (l != null) oeffnen(l, i.getStringExtra("titel").orEmpty()) else if (i.action == Intent.ACTION_SEND) gehe(Ziel.Suchziel(text.take(100))) else hinweis(R.string.link_unbekannt)
    }
    fun oeffnen(l: Link, titel: String = "") = when (l) {
        is Link.Zuvideo -> spielen(Video(l.id, titel, bildUrl = "https://i.ytimg.com/vi/${l.id}/mqdefault.jpg"), abMs = l.abMs)
        is Link.Zukanal -> kanal(Kanal(l.id, l.id.takeIf { it.startsWith("@") }.orEmpty()))
        is Link.Zuplaylist -> gehe(Ziel.Playlistziel(Playlist(l.id, "")))
    }

    fun springen(ms: Long) = if (fernseher.stand.value != null) fernseher.springen(ms) else spieler.player.seekTo(ms)
    fun aufFernseher(tv: Tv, v: Video) {
        blatt = null
        spieler.player.pause()
        fernseher.spielen(tv, v, spieler.player.currentPosition.coerceAtLeast(0))
    }
    /** Hier an derselben Stelle weiter. */
    fun vomFernseher(v: Video) { val ms = fernseher.trennen(); spieler.spielen(v, abMs = ms) }

    /** Titel der Einstellung, zu der die Hilfe führt. */
    var gesucht by mutableStateOf<Int?>(null)
    fun zurEinstellung(titel: Int) { gesucht = titel; gehe(Seite.EINSTELLUNGEN) }

    // Tun

    fun melden(w: Meldewahl) { einstellungen.meldungen = w; NeueVideos.planen(app, einstellungen); if (w != Meldewahl.AUS) meldungenErlauben() }

    fun hinweis(@StringRes text: Int) = Toast.makeText(app, text, Toast.LENGTH_SHORT).show()
    /** Führt im Bereich der App aus: Beenden der Oberfläche darf den Auftrag nicht verschlucken. */
    fun tun(@StringRes erfolg: Int? = null, danach: () -> Unit = {}, block: suspend () -> Unit) {
        app.scope.launch {
            try { block(); erfolg?.let(::hinweis) } catch (e: CancellationException) { throw e } catch (e: Exception) { hinweis(R.string.aktion_fehler); return@launch }
            danach()
        }
    }

    /** Aktionen im Konto führen ohne Anmeldung zur Kontoseite. */
    fun mitKonto(block: () -> Unit) { if (angemeldet == true) block() else { hinweis(R.string.konto_noetig); gehe(Seite.KONTO) } }

    fun speichern(v: Video, stufe: Stufe) {
        meldungenErlauben()
        einstellungen.stufe = stufe
        app.scope.launch { offline.speichern(v, stufe) }
    }
    /** Eine schon fertige andere Fassung bleibt. */
    fun ladenAbbrechen(o: OfflineVideo) { app.scope.launch { o.ersetzt?.let { offline.speichern(o.video, it) } ?: offline.loeschen(o.video.id) } }
    fun loeschen(v: Video) { app.scope.launch { offline.loeschen(v.id) } }

    fun bewerten(v: Video, b: Bewertung) = mitKonto {
        val alt = spieler.details.value?.takeIf { it.videoId == v.id }?.bewertung ?: return@mitKonto
        tun { aktionen.bewerten(v.id, alt, if (alt == b) Bewertung.KEINE else b) }
    }

    fun abonnieren(k: Kanal, an: Boolean, danach: () -> Unit = {}) = mitKonto {
        tun(if (an) R.string.abonniert else R.string.abbestellt, danach) { aktionen.abonnieren(k, an) }
    }

    /** Ein Liebling wird mit abonniert, damit er auch auf anderen Geräten auftaucht. */
    fun liebling(k: Kanal) {
        val neu = !einstellungen.istLiebling(k.id)
        if (neu) meldungenErlauben()
        einstellungen.lieblingUmschalten(k)
        listen.remove("lieblinge")
        if (neu && angemeldet == true && !aktionen.abonniert(k.id)) abonnieren(k, true)
    }

    fun glocke(g: Glocke) = tun {
        quelle.glocke(g)
        // Inzwischen kann ein anderes Video dran sein
        spieler.detailsAendern { d -> if (g in d.glocken) d.copy(glocken = d.glocken.map { Glocke(it.titel, it === g, it.schluessel) }) else d }
    }

    fun keinInteresse(v: Video, l: Listenstand?) { l?.ohne(v.id); v.keinInteresse?.let { k -> tun(R.string.verstanden) { quelle.keinInteresse(k) } } }
    fun kanalAusblenden(v: Video) { v.kanalId?.let { id -> einstellungen.ausgeblendet = einstellungen.ausgeblendet.filter { it.id != id } + Kanal(id, v.kanal.orEmpty()); hinweis(R.string.kanal_ausgeblendet) } }
    /** Der geladene Inhalt stimmt nicht mehr; beim nächsten Blick lädt die App ihn neu. */
    fun playlistVeraltet(id: String) { listen -= "playlist:$id" }
    fun spaeter(v: Video) = mitKonto { tun(R.string.gemerkt, { playlistVeraltet("WL") }) { quelle.inPlaylist("WL", v.id, true) } }

    fun teilen(v: Video, abMs: Long = 0) = teilen(v.titel, "https://youtu.be/${v.id}" + if (abMs > 0) "?t=${abMs / 1000}" else "")
    fun teilen(titel: String, adresse: String) {
        activity?.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, titel).putExtra(Intent.EXTRA_TEXT, adresse), null))
    }

    val imVollbild get() = activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    /** Quer gehalten spränge das Handy beim Verlassen sofort ins Vollbild zurück; hochkant gilt daher, bis es aufrecht ist. */
    private val aufrecht = object : OrientationEventListener(app) {
        override fun onOrientationChanged(grad: Int) {
            if (grad in 0..30 || grad >= 330) { disable(); activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
        }
    }
    fun vollbild(an: Boolean) {
        val a = activity ?: return
        aufrecht.disable()
        val k = a.resources.configuration
        val festhalten = !an && k.orientation == Configuration.ORIENTATION_LANDSCAPE && k.smallestScreenWidthDp < 600 && aufrecht.canDetectOrientation()
        a.requestedOrientation = if (an) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else if (festhalten) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (festhalten) aufrecht.enable()
    }
    fun netz(): Boolean = app.getSystemService(ConnectivityManager::class.java).activeNetwork != null

    /** Was die Einstellungen aus Vorschlägen und Suche heraushalten. */
    fun sichtbar(e: Eintrag): Boolean = when (e) {
        is Kanal -> einstellungen.ausgeblendet.none { it.id == e.id }
        is Playlist -> true
        is Video -> !(einstellungen.shortsAus && e.short) && !(einstellungen.gesehenAus && gesehen(e) >= 90) && (e.kanalId == null || einstellungen.ausgeblendet.none { it.id == e.kanalId })
            // Start und Suche liefern keine Kanal-ID, dort zählt der Name
            && (e.kanal == null || einstellungen.ausgeblendet.none { it.name == e.kanal })
    }
    fun gesehen(v: Video): Int = verlauf.alle.value[v.id]?.prozent ?: v.gesehen
}
