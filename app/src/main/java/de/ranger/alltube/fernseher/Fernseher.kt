package de.ranger.alltube.fernseher

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import de.ranger.alltube.daten.objekte
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** [bildschirm] ist YouTubes Kennung; bei gerade gefundenen Geräten fehlt sie noch. */
data class Tv(val name: String, val bildschirm: String?, internal val fund: Fernsehsuche.Tv? = null)

/** Was der Fernseher zuletzt gemeldet hat; [gemeldetUm] nach elapsedRealtime. */
data class TvStand(
    val name: String, val video: Video? = null, val videoId: String? = null, val spielt: Boolean = false, val laedt: Boolean = true,
    val positionMs: Long = 0, val dauerMs: Long = 0, val lautstaerke: Int = -1, val gemeldetUm: Long = 0,
) {
    fun stelle(jetzt: Long) = (positionMs + if (spielt) jetzt - gemeldetUm else 0).let { if (dauerMs > 0) it.coerceAtMost(dauerMs) else it }
}

private const val API = "https://www.youtube.com/api/lounge/"
/** So lange nach dem Senden meldet der Fernseher oft noch das vorige Video. */
private const val UMSCHALTEN_MS = 5_000L

/** Zerlegt „Länge, Zeilenumbruch, JSON“-Stücke; das JSON kann über mehrere Zeilen gehen. */
internal fun ereignisse(ein: BufferedReader, je: (Long, String, JSONArray) -> Unit) {
    val stueck = StringBuilder()
    while (true) {
        val zeile = ein.readLine() ?: return
        if (stueck.isEmpty() && zeile.isNotEmpty() && zeile.all(Char::isDigit)) continue
        stueck.append(zeile).append('\n')
        val a = try { JSONArray(stueck.toString()) } catch (e: JSONException) { continue }
        stueck.clear()
        for (i in 0 until a.length()) a.getJSONArray(i).let { e -> e.getJSONArray(1).let { je(e.getLong(0), it.getString(0), it) } }
    }
}

/**
 * Fernbedienung für YouTube auf dem Fernseher über das Lounge-Protokoll, wie „Mit TV-Code verbinden“ in der YouTube-App.
 * Gespeichert wird nur die Kennung des Bildschirms; den Zugang holt jede Sitzung frisch.
 */
class Fernseher(private val context: Context, private val prefs: SharedPreferences, private val scope: CoroutineScope) {
    private class Sitzung(val adresse: HttpUrl) {
        @Volatile var sid: String? = null
        @Volatile var gsession: String? = null
        @Volatile var gelesen = 0L
        var rid = 1
        var ofs = 0
        fun url(): HttpUrl.Builder = adresse.newBuilder().addQueryParameter("SID", sid).addQueryParameter("gsessionid", gsession)
    }

    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    private val mutex = Mutex()
    @Volatile private var sitzung: Sitzung? = null
    @Volatile private var gesendetUm = 0L

    private val _stand = MutableStateFlow<TvStand?>(null)
    /** Null, solange nichts verbunden ist. */
    val stand: StateFlow<TvStand?> = _stand
    private val _bekannte = MutableStateFlow(objekte(prefs.getString("bekannte", null)) { Tv(it.getString("name"), it.getString("id")) })
    val bekannte: StateFlow<List<Tv>> = _bekannte
    private val _fehler = MutableStateFlow(false)
    val fehler: StateFlow<Boolean> = _fehler

    /** Geräte im WLAN, dauert rund drei Sekunden. */
    suspend fun suchen(): List<Tv> = withContext(Dispatchers.IO) { runCatching { Fernsehsuche.find(context) }.getOrDefault(emptyList()).map { Tv(it.name, null, it) }.distinctBy { it.name } }

    /** Mit dem Code aus den YouTube-Einstellungen des Fernsehers; wirft bei falschem Code. */
    suspend fun koppeln(code: String): Tv = withContext(Dispatchers.IO) {
        val s = JSONObject(senden("${API}pairing/get_screen", FormBody.Builder().add("pairing_code", code.filter(Char::isDigit)).build())).getJSONObject("screen")
        Tv(s.optString("name", "TV"), s.getString("screenId")).also(::merken)
    }

    fun vergessen(tv: Tv) { _bekannte.value -= tv; speichern() }
    private fun merken(tv: Tv) { _bekannte.value = listOf(tv.copy(fund = null)) + _bekannte.value.filter { it.bildschirm != tv.bildschirm && it.name != tv.name }; speichern() }
    private fun speichern() = prefs.edit().putString("bekannte", JSONArray(_bekannte.value.map { JSONObject().put("name", it.name).put("id", it.bildschirm) }).toString()).apply()

    fun spielen(tv: Tv, video: Video, abMs: Long) {
        _fehler.value = false
        _stand.value = TvStand(tv.name, video, video.id, positionMs = abMs, dauerMs = video.dauerMs, gemeldetUm = SystemClock.elapsedRealtime())
        scope.launch(Dispatchers.IO) {
            try {
                mutex.withLock {
                    val ziel = wecken(tv)
                    if (sitzung == null) verbinden(ziel)
                }
                wechseln(video, abMs)
            } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("AllTube", "Fernseher: ${e.message}"); getrennt(); _fehler.value = true }
        }
    }

    /** Anderes Video auf dem schon verbundenen Fernseher. */
    fun naechstes(video: Video, abMs: Long = 0) {
        _stand.update { it?.copy(video = video, videoId = video.id, positionMs = abMs, dauerMs = video.dauerMs, laedt = true, spielt = false) }
        scope.launch(Dispatchers.IO) { try { wechseln(video, abMs) } catch (e: CancellationException) { throw e } catch (e: Exception) { getrennt(); _fehler.value = true } }
    }

    private suspend fun wechseln(video: Video, abMs: Long) {
        gesendetUm = SystemClock.elapsedRealtime()
        befehl("setPlaylist", "videoId" to video.id, "videoIds" to video.id, "currentTime" to "${abMs / 1000}", "currentIndex" to "0")
    }

    fun abspielen() = steuern("play") { it.copy(spielt = true) }
    fun pause() = steuern("pause") { it.copy(positionMs = it.stelle(SystemClock.elapsedRealtime()), spielt = false) }
    fun springen(ms: Long) = steuern("seekTo", "newTime" to "${ms.coerceAtLeast(0) / 1000}") { it.copy(positionMs = ms.coerceAtLeast(0)) }
    fun lautstaerke(wert: Int) = wert.coerceIn(0, 100).let { w -> steuern("setVolume", "volume" to "$w", "muted" to "false") { it.copy(lautstaerke = w) } }

    /** Liefert die Stelle, an der das Handy weitermachen kann. */
    fun trennen(): Long {
        val ms = _stand.value?.stelle(SystemClock.elapsedRealtime()) ?: 0
        val alt = sitzung
        _stand.value = null
        if (alt != null) scope.launch(Dispatchers.IO) { runCatching { befehl("stopVideo") }; getrennt() }
        return ms
    }

    private fun steuern(name: String, vararg werte: Pair<String, String>, sofort: (TvStand) -> TvStand) {
        _stand.update { it?.let(sofort)?.copy(gemeldetUm = SystemClock.elapsedRealtime()) }
        scope.launch(Dispatchers.IO) { try { befehl(name, *werte) } catch (e: CancellationException) { throw e } catch (e: Exception) { getrennt() } }
    }

    /** Ein Fernseher im Standby oder in einer anderen App nimmt Befehle an, spielt aber nichts; deshalb startet YouTube dort zuerst. */
    private fun wecken(tv: Tv): String {
        val fund = tv.fund ?: runCatching { Fernsehsuche.find(context) }.getOrDefault(emptyList()).firstOrNull { it.name == tv.name }
        val id = fund?.let { f -> runCatching { Fernsehsuche.screenId(f) }.onFailure { if (tv.bildschirm == null) throw it }.getOrNull() } ?: tv.bildschirm ?: throw IOException("Nicht gefunden")
        merken(tv.copy(bildschirm = id))
        return id
    }

    private fun verbinden(bildschirm: String) {
        val antwort = senden("${API}pairing/get_lounge_token_batch", FormBody.Builder().add("screen_ids", bildschirm).build())
        val zugang = JSONObject(antwort).getJSONArray("screens").getJSONObject(0).getString("loungeToken")
        val geraet = prefs.getString("geraet", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("geraet", it).apply() }
        val s = Sitzung(HttpUrl.parse("${API}bc/bind")!!.newBuilder().addQueryParameter("device", "REMOTE_CONTROL").addQueryParameter("app", "youtube-desktop")
            .addQueryParameter("name", "AllTube").addQueryParameter("id", geraet).addQueryParameter("mdx-version", "3").addQueryParameter("loungeIdToken", zugang)
            .addQueryParameter("VER", "8").addQueryParameter("CVER", "1").addQueryParameter("zx", Random.nextLong(Long.MAX_VALUE).toString(36)).build())
        lesen(s, senden(s.adresse.newBuilder().addQueryParameter("RID", "1").build().toString(), FormBody.Builder().add("count", "0").build()).reader().buffered())
        if (s.sid == null || s.gsession == null) throw IOException("Keine Sitzung")
        sitzung = s
        scope.launch(Dispatchers.IO) { lauschen(s) }
    }

    private suspend fun lauschen(s: Sitzung) {
        val lang = http.newBuilder().readTimeout(0, TimeUnit.SECONDS).build()
        while (sitzung === s) {
            val url = s.url().addQueryParameter("RID", "rpc").addQueryParameter("CI", "0").addQueryParameter("TYPE", "xmlhttp").addQueryParameter("AID", "${s.gelesen}").build()
            try {
                lang.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) { if (sitzung === s) getrennt(); return }
                    lesen(s, BufferedReader(r.body()!!.charStream()))
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { delay(2_000) }
        }
    }

    private fun lesen(s: Sitzung, ein: BufferedReader) = ereignisse(ein) { nr, name, e ->
        s.gelesen = nr
        val d = e.optJSONObject(1)
        when (name) {
            "c" -> s.sid = e.getString(1)
            "S" -> s.gsession = e.getString(1)
            "nowPlaying", "onStateChange" -> if (d != null) gemeldet(d)
            "onVolumeChanged" -> if (d != null) _stand.update { it?.copy(lautstaerke = d.optInt("volume", it.lautstaerke)) }
            "loungeScreenDisconnected" -> getrennt()
        }
    }

    private fun gemeldet(d: JSONObject) {
        val jetzt = SystemClock.elapsedRealtime()
        val id = d.optString("videoId").ifEmpty { null }
        _stand.update { alt ->
            if (alt == null || id != null && id != alt.videoId && jetzt - gesendetUm < UMSCHALTEN_MS) return@update alt
            val zustand = if (d.has("state")) d.optInt("state") else if (alt.spielt) 1 else 2
            alt.copy(
                // Am Fernseher selbst gewechselt: Dann kennt das Handy nur die Kennung
                video = if (id != null && id != alt.videoId) Video(id, "") else alt.video, videoId = id ?: alt.videoId, spielt = zustand == 1, laedt = zustand == 3,
                positionMs = if (d.has("currentTime")) (d.optDouble("currentTime", 0.0) * 1000).toLong() else alt.stelle(jetzt),
                dauerMs = (d.optDouble("duration", 0.0) * 1000).toLong().takeIf { it > 0 } ?: alt.dauerMs, gemeldetUm = jetzt,
            )
        }
    }

    private fun getrennt() { sitzung = null; _stand.value = null }

    private suspend fun befehl(name: String, vararg werte: Pair<String, String>) = mutex.withLock {
        val s = sitzung ?: throw IOException("Nicht verbunden")
        val form = FormBody.Builder().add("count", "1").add("ofs", "${s.ofs}").add("req0__sc", name)
        werte.forEach { (k, v) -> form.add("req0_$k", v) }
        senden(s.url().addQueryParameter("RID", "${++s.rid}").build().toString(), form.build())
        s.ofs++
    }

    private fun senden(url: String, form: FormBody): String = http.newCall(Request.Builder().url(url).post(form).build()).execute().use { r ->
        val text = r.body()?.string().orEmpty()
        if (!r.isSuccessful) throw IOException("HTTP ${r.code()}")
        text
    }
}
