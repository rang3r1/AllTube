package de.ranger.alltube.nachweis

import android.util.Log
import de.ranger.alltube.quelle.Abschnittsart
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Bewertung
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Kanalsortierung
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.youtube.YtZugang
import de.ranger.alltube.ui.Listenstand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Liefert YouTube noch, was die App erwartet? Nach jedem Anheben von MediaServiceCore laufen lassen: scripts/live.sh Vertrag VERTRAG.
 * Nur lesend, das Konto bleibt unberührt. Prüft alles, bevor er scheitert.
 */
class Vertrag {
    @Test fun liefert() = runBlocking {
        val q = YtZugang
        val fehlt = mutableListOf<String>()
        suspend fun pruefe(name: String, block: suspend () -> Any) {
            val r = runCatching { block() }
            val ok = r.getOrNull().let { it is Number && it.toLong() > 0 || it == true }
            Log.i("AllTube", "VERTRAG|$name|${r.getOrElse { it.toString().take(120) }}")
            if (!ok) fehlt += name
        }
        val konto = q.angemeldet()
        for (b in Bereich.entries) if (konto || b != Bereich.FUER_DICH) pruefe("bereich $b") { q.bereich(b).eintraege.size }
        // Die erste Teilantwort allein bringt höchstens vier Reihen
        pruefe("gaming vollständig") { q.bereich(Bereich.GAMING).eintraege.size > 120 }
        val suche = q.suche("tagesschau", Suchfilter())
        pruefe("suche") { suche.videos.size }
        pruefe("suche weiter") { (q.weiter(suche).eintraege.map { it.id } - suche.eintraege.map { it.id }.toSet()).size }
        pruefe("suche Kanäle") { q.suche("tagesschau", Suchfilter(art = de.ranger.alltube.quelle.Art.KANAL)).eintraege.count { it is Kanal } }
        pruefe("vorschläge") { q.suchvorschlaege("tages").size }
        val d = q.details("dQw4w9WgXcQ")
        pruefe("details") { d?.titel != null && d.kanalId != null && d.beschreibung != null }
        pruefe("details vorschläge") { d!!.vorschlaege.size }
        val kommentare = runCatching { q.kommentare(d!!.kommentare!!) }.getOrNull()
        pruefe("kommentare") { kommentare!!.liste.count { it.text.isNotBlank() && it.autor.isNotBlank() } }
        pruefe("kommentare weiter") { (q.kommentare(kommentare!!.weiter!!).liste.map { it.id } - kommentare.liste.map { it.id }.toSet()).size }
        // Mindestens zwei Antworten verlangt: So fällt auf, wenn nur der Elternkommentar durchkommt
        pruefe("antworten") { kommentare!!.liste.first { k -> k.antwortZahl.filter(Char::isDigit).toInt() > 2 }.let { k -> q.kommentare(k.antworten!!).liste.count { it.id.startsWith(k.id + ".") && it.text.isNotBlank() } > 1 } }
        pruefe("dislikes") { q.dislikes("dQw4w9WgXcQ") != null }
        pruefe("sponsorblock") { q.abschnitte("0e3GPea1Tyg", Abschnittsart.entries.toSet()).size }
        val kanal = d!!.kanalId!!
        pruefe("kanal") { q.kanal(kanal).size }
        pruefe("kanalangaben") { q.kanalangaben(kanal).let { it?.handle != null && it.beschreibung != null && it.links.isNotEmpty() && it.videos != null && it.beitritt != null } }
        pruefe("handles") {
            mapOf("@RickAstleyYT" to kanal, "@GOTO-" to "UCs_tLP3AiwYKwdUHpltJPuA", "@TEDx" to "UCsT0YIqwnpJCM-mx7-gSA4Q", "@pokémon" to "UCFctpiB_Hnlk3ejWfHqSm6Q", "@gibtsnichtxyz123987" to null)
                .all { (h, id) -> q.kanalVon(h) == id }
        }
        for (s in Kanalsortierung.entries) pruefe("kanalvideos $s") { q.kanalVideos(kanal, s).videos.size }
        pruefe("sortierungen verschieden") { Kanalsortierung.entries.map { s -> q.kanalVideos(kanal, s).videos.take(5).map { it.id } }.distinct().size == Kanalsortierung.entries.size }
        pruefe("kanalsuche") { q.kanalsuche(kanal, "never").eintraege.size }
        pruefe("kanalsuche mit Anführungszeichen") { q.kanalsuche(kanal, "\"never gonna\"").eintraege.size }
        pruefe("kanalnamen") {
            val namen = (suche.videos + q.kanalVideos(kanal, Kanalsortierung.NEUESTE).videos + q.kanalsuche(kanal, "never").videos + q.kanal(kanal).flatMap { it.liste.videos }).mapNotNull { it.kanal }.toSet()
            Log.i("AllTube", "VERTRAG|namen|$namen")
            "tagesschau" in namen && d.kanal in namen && namen.none { "•" in it || it in setOf("4K", "CC") }
        }
        // Alle Uploads des Kanals, über 400 Videos
        pruefe("playlist vollständig") {
            val l = withContext(Dispatchers.Main) { Listenstand(q, this) { q.playlist("UU" + kanal.drop(2)) }.run { neu(); while (laedt) delay(50); Log.i("AllTube", "VERTRAG|erste Seite|${eintraege?.size}"); alles() } }
            Log.i("AllTube", "VERTRAG|alle Seiten|${l.size}")
            l.size > 400
        }
        pruefe("neues von Kanälen") { q.neuesVon(listOf(Kanal(kanal, "Test"))).videos.count { de.ranger.alltube.quelle.alterInSekunden(it.zusatz) != null } }
        pruefe("ein Kanal lädt weiter") { q.weiter(q.neuesVon(listOf(Kanal(kanal, "Test")))).videos.size }
        if (konto) {
            pruefe("abos") { q.abos().videos.count { it.kanalId != null } }
            pruefe("kanäle") { q.kanaele().size }
            pruefe("verlauf") { q.verlauf().eintraege.size }
            pruefe("playlists") { q.playlists().size }
            pruefe("konten") { q.konten().size }
            // Das Video gibt es nicht, am Konto ändert sich nichts
            pruefe("abgelehnte Bewertung ist ein Fehler") { runCatching { q.bewerten("gibtsnicht!", Bewertung.MAG) }.isFailure }
            pruefe("playlistwahl") { q.playlistwahl("dQw4w9WgXcQ").size }
        }
        assertTrue("Fehlt: $fehlt", fehlt.isEmpty())
    }
}
