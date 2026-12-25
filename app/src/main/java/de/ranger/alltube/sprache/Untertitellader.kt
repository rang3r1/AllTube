package de.ranger.alltube.sprache

import de.ranger.alltube.quelle.youtube.Antwort
import de.ranger.alltube.quelle.youtube.Untertitel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Wartezeiten vor den Versuchen; das Video läuft währenddessen weiter. */
private val PAUSEN_MS = listOf(0L, 3_000L, 12_000L, 30_000L, 60_000L)
private val VIDEO = Regex("[?&]v=([^&]+)")

/**
 * Lädt den ersten Untertitel aus der Liste, den YouTube hergibt. Maschinell übersetzte drosselt YouTube stark (HTTP 429), deshalb
 * mehrere Versuche und der Weg, der in den Messungen vom 25.12.2026 am ehesten durchkam: Adresse und Prüftoken aus der Antwort [web] an
 * den Web-Zugang, geholt vom [browser]. Zuverlässig ist auch der nicht.
 */
class Untertitellader(
    private val pausenMs: List<Long> = PAUSEN_MS, private val web: suspend (String) -> Antwort? = { null },
    private val direkt: suspend (String) -> String = ::herunterladen, private val browser: suspend (String) -> String,
) {
    suspend fun laden(wahl: List<Untertitel>): List<Textzeile> {
        var letzter: Exception? = null
        for (pause in pausenMs) {
            delay(pause)
            for (u in wahl) try {
                untertitelAus(if (u.uebersetzt) browser(webadresse(u)) else direkt(u.url.alsJson3())).takeIf { it.isNotEmpty() }?.let { return it }
            } catch (e: TimeoutCancellationException) { letzter = e } catch (e: CancellationException) { throw e } catch (e: Exception) { letzter = e }
        }
        throw IOException("Keine Untertitel", letzter)
    }

    private suspend fun webadresse(u: Untertitel): String {
        val a = VIDEO.find(u.url)?.let { web(it.groupValues[1]) }
        val selbe = a?.untertitel?.firstOrNull { it.uebersetzt && it.sprache == u.sprache }
        return if (selbe != null && a.poToken != null) "${selbe.url.alsJson3()}&pot=${a.poToken}&c=${a.clientName}" else u.url.alsJson3()
    }
}

internal fun String.alsJson3() = replace(Regex("[?&]fmt=[^&]*"), "").let { it + (if ('?' in it) "&" else "?") + "fmt=json3" }

private suspend fun herunterladen(url: String): String = withContext(Dispatchers.IO) {
    val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 15_000 }
    try {
        if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
        c.inputStream.bufferedReader().readText()
    } finally { c.disconnect() }
}
