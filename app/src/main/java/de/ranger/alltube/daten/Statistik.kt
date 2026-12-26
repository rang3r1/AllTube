package de.ranger.alltube.daten

import androidx.annotation.StringRes
import de.ranger.alltube.R
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Video
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** Was an einem Tag von einem Video lief. [ms] ist echte Zeit, unabhängig vom Tempo; [gespartMs] haben übersprungene Abschnitte gespart. */
data class Sehstueck(val tag: Long, val video: Video, val ms: Long, val gespartMs: Long = 0, val spruenge: Int = 0, val kanalBild: String? = null)

/**
 * Gezählte Sehzeit, nur auf dem Handy. Während des Schauens kommt je Stück eine Zeile dazu; erst [alle] fasst je Tag und Video zusammen.
 * So bleibt das Schreiben auch nach Jahren billig.
 */
class Sehzeit(private val datei: File, private val heute: () -> Long = { LocalDate.now().toEpochDay() }) {
    @Synchronized fun merken(video: Video, ms: Long, kanalBild: String? = null, gespartMs: Long = 0, spruenge: Int = 0) {
        if (ms <= 0 && spruenge == 0) return
        // Umbruch davor: Eine abgerissene Zeile verdirbt die nächste nicht
        datei.appendText("\n" + Sehstueck(heute(), video, ms, gespartMs, spruenge, kanalBild).json())
    }

    @Synchronized fun alle(): List<Sehstueck> {
        if (!datei.exists()) return emptyList()
        val zeilen = datei.readLines().filter { it.isNotBlank() }
        val je = LinkedHashMap<Pair<Long, String>, Sehstueck>()
        zeilen.mapNotNull { runCatching { stueckAus(JSONObject(it)) }.getOrNull() }.forEach { s -> je.merge(s.tag to s.video.id, s, Sehstueck::plus) }
        if (je.size < zeilen.size) {
            val neu = File(datei.path + ".neu")
            neu.writeText(je.values.joinToString("\n") { it.json().toString() })
            if (!neu.renameTo(datei)) { datei.delete(); neu.renameTo(datei) }
        }
        return je.values.toList()
    }

    @Synchronized fun leeren() { datei.delete() }
}

/** Kanal und Bild kommen manchmal erst nach den ersten Sekunden dazu. */
private fun Sehstueck.plus(s: Sehstueck) = Sehstueck(tag, s.video.takeIf { it.kanalId != null } ?: video, ms + s.ms, gespartMs + s.gespartMs, spruenge + s.spruenge, s.kanalBild ?: kanalBild)

private fun Sehstueck.json(): JSONObject = JSONObject().put("tag", tag).put("video", video.json()).put("ms", ms).put("gespart", gespartMs).put("spruenge", spruenge).put("kanalBild", kanalBild)
private fun stueckAus(o: JSONObject) =
    Sehstueck(o.getLong("tag"), videoAus(o.getJSONObject("video")), o.getLong("ms"), o.optLong("gespart"), o.optInt("spruenge"), o.optString("kanalBild").ifEmpty { null })

/** Zeiträume bis heute, heute eingeschlossen. */
enum class Spanne(@StringRes val text: Int) {
    WOCHE(R.string.spanne_woche), MONAT(R.string.spanne_monat), JAHR(R.string.spanne_jahr), GESAMT(R.string.spanne_gesamt);

    /** Erster Tag, null heißt ohne Grenze. */
    fun ab(heute: LocalDate): LocalDate? = when (this) {
        WOCHE -> heute.minusDays(6)
        MONAT -> heute.minusDays(29)
        JAHR -> heute.minusYears(1).plusDays(1)
        GESAMT -> null
    }
}

data class Kanalplatz(val kanal: Kanal, val ms: Long, val videos: Int)
data class Videoplatz(val video: Video, val ms: Long)

/** [wochentage] beginnt montags. */
data class Statistik(
    val ms: Long, val videos: Int, val wochentage: List<Long>, val kanaele: List<Kanalplatz>, val laengste: List<Videoplatz>, val gespartMs: Long, val spruenge: Int,
)

/** Kürzer Angetipptes zählt zur Sehzeit, aber nicht als Video. */
private const val ALS_VIDEO_MS = 10_000L

fun statistik(alle: List<Sehstueck>, spanne: Spanne, heute: LocalDate): Statistik {
    val ab = spanne.ab(heute)?.toEpochDay() ?: Long.MIN_VALUE
    val drin = alle.filter { it.tag >= ab }
    val tage = LongArray(7)
    drin.forEach { tage[LocalDate.ofEpochDay(it.tag).dayOfWeek.value - 1] += it.ms }
    val videos = drin.groupBy { it.video.id }.values.map { it.reduce(Sehstueck::plus) }.filter { it.ms >= ALS_VIDEO_MS }.sortedByDescending { it.ms }
    val kanaele = videos.filter { it.video.kanalId != null }.groupBy { it.video.kanalId!! }.map { (id, l) ->
        Kanalplatz(Kanal(id, l.firstNotNullOfOrNull { it.video.kanal }.orEmpty(), l.firstNotNullOfOrNull { it.kanalBild }), l.sumOf { it.ms }, l.size)
    }.sortedByDescending { it.ms }
    return Statistik(drin.sumOf { it.ms }, videos.size, tage.toList(), kanaele, videos.map { Videoplatz(it.video, it.ms) }, drin.sumOf { it.gespartMs }, drin.sumOf { it.spruenge })
}
