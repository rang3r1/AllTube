package de.ranger.alltube.sprache

import org.json.JSONArray
import org.json.JSONObject

data class Textzeile(val vonMs: Long, val bisMs: Long, val text: String)

/** YouTubes json3-Format. Anhängsel automatischer Mitschriften (aAppend) sind nur Zeilenumbrüche für mitlaufenden Text. */
fun untertitelAus(json: String): List<Textzeile> {
    val a = JSONObject(json).optJSONArray("events") ?: return emptyList()
    val roh = List(a.length()) { a.getJSONObject(it) }.filter { !it.has("aAppend") }.mapNotNull { e ->
        val s = e.optJSONArray("segs") ?: return@mapNotNull null
        val text = (0 until s.length()).joinToString("") { s.getJSONObject(it).optString("utf8") }.replace('\n', ' ').trim()
        val von = e.optLong("tStartMs")
        if (text.isEmpty()) null else Textzeile(von, von + e.optLong("dDurationMs", 3_000), text)
    }.sortedBy { it.vonMs }
    // Mitschriften überlappen; ohne Kürzen stünden zwei Zeilen gleichzeitig da
    return roh.mapIndexed { i, z -> roh.getOrNull(i + 1)?.let { if (it.vonMs < z.bisMs && it.vonMs > z.vonMs) z.copy(bisMs = it.vonMs) else z } ?: z }
}

fun List<Textzeile>.bei(ms: Long): String? {
    val i = binarySearch { it.vonMs.compareTo(ms) }.let { if (it >= 0) it else -it - 2 }
    return getOrNull(i)?.takeIf { ms < it.bisMs }?.text
}

fun List<Textzeile>.json(): String = JSONArray(map { JSONArray().put(it.vonMs).put(it.bisMs).put(it.text) }).toString()
fun textzeilenAus(json: String): List<Textzeile> = JSONArray(json).let { a -> List(a.length()) { a.getJSONArray(it) }.map { Textzeile(it.getLong(0), it.getLong(1), it.getString(2)) } }
