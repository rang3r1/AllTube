package de.ranger.alltube.nachweis

import android.util.Log
import com.liskovsoft.sharedutils.okhttp.OkHttpManager
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Bewertung
import de.ranger.alltube.quelle.Kanalsortierung
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.youtube.YtZugang
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Antwortet YouTube mit HTTP 500, muss jeder Abruf scheitern statt leer zu wirken: scripts/live.sh Stoerung STOERUNG.
 * Allein starten: MediaServiceCore übernimmt den HTTP-Client nur einmal je Prozess.
 */
class Stoerung {
    @Test fun jederAbrufScheitert(): Unit = runBlocking {
        var kaputt = false
        val m = OkHttpManager.instance()
        // Als Netz-Interceptor liegt er hinter dem Wächter der App
        val netz = Interceptor { c -> c.proceed(c.request()).let { if (kaputt && "/youtubei/v1/" in c.request().url().encodedPath()) it.newBuilder().code(500).build() else it } }
        OkHttpManager::class.java.getDeclaredField("mClient").apply { isAccessible = true }.set(m, m.client.newBuilder().addNetworkInterceptor(netz).build())
        val q = YtZugang
        val kanal = "UCuAXFkgsw1L7xaCfnd5JJOw"
        val konto = q.angemeldet()
        val suche = q.suche("tagesschau", Suchfilter())
        val abrufe = buildMap<String, suspend () -> Any?> {
            put("suche") { q.suche("tagesschau", Suchfilter()) }
            put("weiter") { q.weiter(suche) }
            for (b in Bereich.entries) put("bereich $b") { q.bereich(b) }
            put("themen") { q.themen() }
            put("playlist") { q.playlist("PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf") }
            put("kanal") { q.kanal(kanal) }
            for (s in Kanalsortierung.entries) put("kanalvideos $s") { q.kanalVideos(kanal, s) }
            put("kanalsuche") { q.kanalsuche(kanal, "never") }
            if (konto) {
                put("abos") { q.abos() }
                put("kanäle") { q.kanaele() }
                put("verlauf") { q.verlauf() }
                put("playlists") { q.playlists() }
                put("playlistwahl") { q.playlistwahl("dQw4w9WgXcQ") }
                // Das Video gibt es nicht, am Konto ändert sich nichts
                put("bewerten") { q.bewerten("gibtsnicht!", Bewertung.MAG) }
            }
        }
        kaputt = true
        val geglueckt = abrufe.filterValues { runCatching { it() }.isSuccess }.keys
        Log.i("AllTube", "STOERUNG|${abrufe.size} Abrufe, trotzdem geglückt: $geglueckt")
        assertTrue("Trotz Störung geglückt: $geglueckt", geglueckt.isEmpty())
    }
}
