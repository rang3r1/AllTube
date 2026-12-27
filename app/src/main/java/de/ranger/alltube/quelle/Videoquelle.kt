package de.ranger.alltube.quelle

import de.ranger.alltube.quelle.youtube.Antwort
import kotlinx.coroutines.flow.Flow

/** Was in Listen stehen kann; YouTube mischt Videos, Kanäle und Playlists. */
sealed interface Eintrag { val id: String }

/**
 * Ein Video in einer Liste; [zusatz] ist YouTubes Unterzeile, etwa Kanal, Aufrufe und Alter. [gesehen] in Prozent.
 * [keinInteresse] ist YouTubes Schlüssel für „Kein Interesse“ und gilt nur für diese Fundstelle.
 */
data class Video(
    override val id: String, val titel: String, val zusatz: String = "", val dauerMs: Long = 0, val bildUrl: String? = null, val live: Boolean = false,
    val kanal: String? = null, val kanalId: String? = null, val gesehen: Int = 0, val short: Boolean = false, val geplant: Boolean = false,
    val keinInteresse: String? = null,
) : Eintrag

/** [neu]: Seit dem letzten Besuch gibt es neue Videos. */
data class Kanal(override val id: String, val name: String, val bildUrl: String? = null, val zusatz: String = "", val neu: Boolean = false) : Eintrag

data class Playlist(override val id: String, val titel: String, val bildUrl: String? = null, val zusatz: String = "") : Eintrag

/** [weiter] gehört der Quelle und führt zur nächsten Ladung; null heißt Ende. */
class Liste(val eintraege: List<Eintrag>, val weiter: Any? = null) {
    val videos get() = eintraege.filterIsInstance<Video>()
}

data class Kapitel(val titel: String, val abMs: Long, val bildUrl: String? = null)
enum class Bewertung { KEINE, MAG, MAG_NICHT }
/** Glockenstufe eines Abos; [schluessel] gehört der Quelle. */
class Glocke(val titel: String, val aktiv: Boolean, val schluessel: Any)

/** Angaben der Videoseite; was YouTube nicht liefert, ist null und fehlt in der Anzeige. */
data class Details(
    val titel: String?, val kanal: String?, val kanalId: String?, val kanalBild: String?, val abos: String?, val aufrufe: String?, val datum: String?,
    val likes: String?, val beschreibung: String?, val kapitel: List<Kapitel>, val vorschlaege: List<Video>,
    val abonniert: Boolean = false, val bewertung: Bewertung = Bewertung.KEINE, val kommentare: String? = null, val chat: String? = null,
    val glocken: List<Glocke> = emptyList(), val videoId: String = "",
)

/** Startseite und Links liefern Titel oder Kanal nicht mit; was schon da ist, bleibt. */
fun Video.ergaenzt(d: Details?, originaltitel: String? = null) =
    copy(titel = titel.ifEmpty { d?.titel?.ifEmpty { null } ?: originaltitel.orEmpty() }, kanal = kanal ?: d?.kanal, kanalId = kanalId ?: d?.kanalId)

data class Kommentar(val id: String, val text: String, val autor: String, val bildUrl: String?, val datum: String, val likes: String, val antworten: String?, val antwortZahl: String)
class Kommentare(val liste: List<Kommentar>, val weiter: String?)
data class Chatzeile(val id: String, val autor: String, val text: String, val bildUrl: String?)

/** SponsorBlock-Abschnitt. */
data class Abschnitt(val vonMs: Long, val bisMs: Long, val art: Abschnittsart)
enum class Abschnittsart(val schluessel: String) {
    WERBUNG("sponsor"), EIGENWERBUNG("selfpromo"), AUFRUF("interaction"), INTRO("intro"), ABSPANN("outro"), VORSCHAU("preview"), FUELLSTOFF("filler")
}

/** [adresse] ist die lesbare Kurzform, [url] das Ziel. */
data class Kanallink(val titel: String, val adresse: String, val url: String)
/** Was ein Kanal über sich angibt, Zahlen und Datum schon als Text in der Sprache des Geräts; was fehlt, ist null. */
data class Kanalangaben(
    val handle: String?, val beschreibung: String?, val links: List<Kanallink> = emptyList(), val abos: String? = null, val videos: String? = null,
    val aufrufe: String? = null, val beitritt: String? = null, val land: String? = null,
)

class Playlistwahl(val id: String, val titel: String, val drin: Boolean)
data class Konto(val id: Int, val name: String, val bildUrl: String?, val aktiv: Boolean)
class Reiter(val titel: String, val liste: Liste)
enum class Kanalsortierung { NEUESTE, BELIEBT, AELTESTE }

/** [FUER_DICH] ist ohne Konto bei YouTube leer. */
enum class Bereich { FUER_DICH, GAMING, LIVE, NACHRICHTEN, SPORT }

/** Was die App von YouTube braucht. Alle Aufrufe werfen bei Netzproblemen oder liefern leer. */
interface Videoquelle {
    suspend fun bereich(b: Bereich): Liste
    /** Persönliche Reihen der Startseite mit ihrem Namen; nur mit Konto, wechseln von Abruf zu Abruf. */
    suspend fun themen(): List<Reiter>
    suspend fun suche(text: String, filter: Suchfilter): Liste
    suspend fun weiter(l: Liste): Liste
    suspend fun suchvorschlaege(text: String): List<String>
    suspend fun details(id: String): Details?
    /** [client] ist der Name eines Clients in MediaServiceCore; null, wenn YouTube nicht antwortet. */
    suspend fun laden(client: String, id: String): Antwort?

    suspend fun abos(): Liste
    /** Neueste Videos dieser Kanäle, ohne Shorts, neueste zuerst; geht auch ohne Konto. Zwei Anfragen je Kanal. */
    suspend fun neuesVon(kanaele: List<Kanal>): Liste
    suspend fun kanaele(): List<Kanal>
    suspend fun verlauf(): Liste
    suspend fun playlists(): List<Playlist>
    suspend fun playlist(id: String): Liste
    suspend fun kanal(id: String): List<Reiter>
    /** Kanal-ID zu „@name“; null, wenn es ihn nicht gibt. */
    suspend fun kanalVon(handle: String): String?
    suspend fun kanalangaben(id: String): Kanalangaben?
    suspend fun kanalVideos(id: String, sortierung: Kanalsortierung): Liste
    suspend fun kanalsuche(id: String, text: String): Liste

    suspend fun kommentare(schluessel: String): Kommentare
    fun chat(schluessel: String): Flow<Chatzeile>
    suspend fun abschnitte(id: String, arten: Set<Abschnittsart>): List<Abschnitt>
    suspend fun dislikes(id: String): String?
    /** Von der Gemeinschaft vorgeschlagener sachlicher Titel (DeArrow). */
    suspend fun sachtitel(id: String): String?
    suspend fun originaltitel(id: String): String?

    suspend fun bewerten(id: String, b: Bewertung)
    suspend fun abonnieren(kanalId: String, an: Boolean)
    suspend fun glocke(g: Glocke)
    suspend fun position(id: String, sekunden: Float)
    suspend fun keinInteresse(schluessel: String)
    suspend fun verlaufLeeren()
    suspend fun playlistwahl(videoId: String): List<Playlistwahl>
    suspend fun inPlaylist(playlistId: String, videoId: String, drin: Boolean)
    suspend fun playlistAnlegen(name: String, videoId: String?)
    suspend fun playlistUmbenennen(id: String, name: String)
    suspend fun playlistLoeschen(id: String)

    suspend fun angemeldet(): Boolean
    suspend fun konten(): List<Konto>
    suspend fun kontoWaehlen(id: Int)
    suspend fun kontoEntfernen(id: Int)
    /** Erst „Adresse Code“, nach der Freigabe „ok“. */
    fun anmelden(): Flow<String>
}
