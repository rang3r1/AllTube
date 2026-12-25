package de.ranger.alltube.quelle

import de.ranger.alltube.quelle.youtube.Antwort

/** Ein Video in einer Liste; [zusatz] ist YouTubes Unterzeile, etwa Kanal, Aufrufe und Alter. */
data class Video(val id: String, val titel: String, val zusatz: String = "", val dauerMs: Long = 0, val bildUrl: String? = null, val live: Boolean = false)

data class Kapitel(val titel: String, val abMs: Long)

/** Angaben der Videoseite; was YouTube nicht liefert, ist null und fehlt in der Anzeige. */
data class Details(
    val titel: String?, val kanal: String?, val kanalBild: String?, val abos: String?, val aufrufe: String?, val datum: String?,
    val likes: String?, val beschreibung: String?, val kapitel: List<Kapitel>, val vorschlaege: List<Video>,
)

/** [FUER_DICH] ist ohne Konto bei YouTube leer. */
enum class Bereich { FUER_DICH, MUSIK, GAMING, LIVE, NACHRICHTEN }

/** Was die App von YouTube braucht. Alle Aufrufe werfen bei Netzproblemen oder liefern leer. */
interface Videoquelle {
    suspend fun bereich(b: Bereich): List<Video>
    suspend fun suche(text: String, filter: Suchfilter): List<Video>
    suspend fun details(id: String): Details?
    /** [client] ist der Name eines Clients in MediaServiceCore; null, wenn YouTube nicht antwortet. */
    suspend fun laden(client: String, id: String): Antwort?
    suspend fun angemeldet(): Boolean
}
