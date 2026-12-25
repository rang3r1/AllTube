package de.ranger.alltube

import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.youtube.Antwort
import de.ranger.alltube.quelle.youtube.Formatangabe

fun format(itag: Int, mime: String, url: String?, hoehe: Int = 0, bytes: Long = 0, lmt: Long = 1) =
    Formatangabe(itag, mime, url, 1000, hoehe * 16 / 9, hoehe, 30, lmt, null, null, null, false, "0-1", "2-3", bytes)

fun antwort(formate: List<Formatangabe> = emptyList(), status: String? = null, sabr: String? = null, live: Boolean = false, hls: String? = null) =
    Antwort("X", status, status == null, 60_000, live, formate, hls, sabr, sabr, null, "X", "1", "agent", null, null, "id")

class FakeQuelle(var konto: Boolean = true, val antworten: (String) -> Antwort?) : Videoquelle {
    val gefragt = mutableListOf<String>()
    override suspend fun bereich(b: Bereich) = emptyList<Video>()
    override suspend fun suche(text: String, filter: Suchfilter) = emptyList<Video>()
    override suspend fun details(id: String): Details? = null
    override suspend fun laden(client: String, id: String): Antwort? { gefragt += client; return antworten(client) }
    override suspend fun angemeldet() = konto
}
