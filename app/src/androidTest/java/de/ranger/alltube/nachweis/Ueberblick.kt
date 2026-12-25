package de.ranger.alltube.nachweis

import android.util.Log
import de.ranger.alltube.quelle.youtube.YtZugang
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Kein Test im engen Sinn: schreibt je Video und Client auf, was YouTube anbietet. Ohne URLs und Token. */
class Ueberblick {
    @Test fun angebot() = runBlocking {
        Log.i("AllTube", "ANGEBOT|angemeldet=${YtZugang.istAngemeldet()}")
        for ((art, id) in VIDEOS) for (client in listOf("TV", "TV_DOWNGRADED", "TV_SAMSUNG", "VISIONOS", "WEB")) {
            val zeile = runCatching {
                val a = YtZugang.laden(client, id) ?: return@runCatching "keine Antwort"
                val url = a.formate.filter { it.url != null }
                "url=${url.size}/${a.formate.size}|hoehe=${url.maxOfOrNull { it.hoehe } ?: 0}/${a.formate.maxOfOrNull { it.hoehe } ?: 0}" +
                    "|fps=${a.formate.maxOfOrNull { it.fps } ?: 0}|spuren=${a.formate.mapNotNull { it.tonspurId }.distinct().size}|min=${a.dauerMs / 60000}" +
                    "|hls=${a.hlsUrl != null}|sabr=${a.sabrUrl != null && a.sabrKonfig != null}|pot=${a.poToken?.length ?: 0}|${a.status.orEmpty().take(60)}"
            }.getOrElse { "Fehler ${it.javaClass.simpleName}" }
            Log.i("AllTube", "ANGEBOT|$art|$client|$zeile")
        }
    }
}
