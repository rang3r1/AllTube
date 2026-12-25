package de.ranger.alltube.nachweis

import android.util.Log
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.youtube.YtZugang
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

/** Welcher Zugang gibt Livestreams her, deren Bildstücke wirklich laden? Ohne URLs im Log. */
class LiveMessung {
    private fun holen(url: String, agent: String): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", agent)
        return c.responseCode.let { it to if (it == 200) c.inputStream.use { s -> s.readBytes().decodeToString() } else "" }
    }

    private fun hls(url: String, agent: String): String {
        val (c1, haupt) = holen(url, agent)
        val liste = haupt.lines().lastOrNull { it.startsWith("http") } ?: return "haupt=$c1"
        val (c2, stuecke) = holen(liste, agent)
        val letzte = stuecke.lines().filter { it.startsWith("http") }.takeLast(3)
        return "haupt=$c1 liste=$c2 stuecke=${letzte.map { holen(it, agent).first }}"
    }

    @Test fun live() = runBlocking {
        for (v in YtZugang.bereich(Bereich.LIVE).videos.filter { it.live }.take(2))
            for (client in listOf("TV", "TV_DOWNGRADED", "TV_SIMPLY", "WEB", "WEB_SAFARI", "MWEB", "WEB_EMBED", "IOS", "VISIONOS", "ANDROID_VR")) {
                val zeile = runCatching {
                    val a = YtZugang.laden(client, v.id) ?: return@runCatching "keine Antwort"
                    val pot = a.poToken
                    "live=${a.live} hls=${a.hlsUrl != null} sabr=${a.sabrUrl != null} url=${a.formate.count { it.url != null }} pot=${pot != null} ${a.status.orEmpty().take(50)}" +
                        (a.hlsUrl?.let { " | ${hls(it, a.userAgent)}" + (pot?.let { p -> " | mit pot ${hls(a.hlsUrl!!.trimEnd('/') + "/pot/" + p, a.userAgent)}" } ?: "") } ?: "")
                }.getOrElse { "Fehler $it".take(120).replace(Regex("https?://\\S+"), "…") }
                Log.i("AllTube", "LIVE|${v.id}|$client|$zeile")
            }
    }
}
