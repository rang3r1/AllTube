package de.ranger.alltube.daten

import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Gesehen(val video: Video, val positionMs: Long, val zeit: Long) {
    val prozent get() = if (video.dauerMs > 0) (positionMs * 100 / video.dauerMs).toInt().coerceIn(0, 100) else 0
}

fun Video.json(): JSONObject = JSONObject().put("id", id).put("titel", titel).put("zusatz", zusatz).put("dauer", dauerMs).put("bild", bildUrl)
    .put("kanal", kanal).put("kanalId", kanalId)
fun videoAus(o: JSONObject) = Video(
    o.getString("id"), o.getString("titel"), o.optString("zusatz"), o.optLong("dauer"), o.optString("bild").ifEmpty { null },
    kanal = o.optString("kanal").ifEmpty { null }, kanalId = o.optString("kanalId").ifEmpty { null },
)

private const val HOECHSTENS = 500

/** Verlauf und Abspielstellen auf dem Handy, neueste zuerst; gilt auch ohne Konto. */
class Verlauf(private val datei: File, private val jetzt: () -> Long = System::currentTimeMillis) {
    private val _alle = MutableStateFlow(
        if (datei.exists()) objekte(datei.readText()) { Gesehen(videoAus(it.getJSONObject("video")), it.getLong("position"), it.getLong("zeit")) }.associateBy { it.video.id } else emptyMap(),
    )
    val alle: StateFlow<Map<String, Gesehen>> = _alle

    @Synchronized fun merken(video: Video, positionMs: Long) {
        if (video.live) return
        val neu = Gesehen(video, positionMs, jetzt())
        _alle.value = (listOf(neu) + _alle.value.values.filter { it.video.id != video.id }).take(HOECHSTENS).associateBy { it.video.id }
        schreiben()
    }

    @Synchronized fun entfernen(id: String) { _alle.value -= id; schreiben() }
    @Synchronized fun leeren() { _alle.value = emptyMap(); datei.delete() }

    /** Wo es weitergeht: Kaum Begonnenes und fast Fertiges startet vorn. */
    fun stelle(id: String): Long = _alle.value[id]?.takeIf { it.positionMs > 10_000 && it.prozent < 95 }?.positionMs ?: 0

    private fun schreiben() {
        val neu = File(datei.path + ".neu")
        neu.writeText(JSONArray(_alle.value.values.map { JSONObject().put("video", it.video.json()).put("position", it.positionMs).put("zeit", it.zeit) }).toString())
        if (!neu.renameTo(datei)) { datei.delete(); neu.renameTo(datei) }
    }
}

/** Jedes Wort muss in Titel, Kanal oder Zusatzzeile stehen; der Kontoverlauf nennt den Kanal oft nur dort. */
fun Video.passtZu(suche: String): Boolean {
    val text = "$titel ${kanal.orEmpty()} $zusatz"
    return suche.split(' ').all { text.contains(it, ignoreCase = true) }
}
