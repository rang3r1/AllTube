package de.ranger.alltube.offline

import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.youtube.Antwort
import de.ranger.alltube.quelle.youtube.Formatangabe
import de.ranger.alltube.quelle.youtube.Untertitel
import de.ranger.alltube.sprache.Sprachwahl
import de.ranger.alltube.sprache.Textzeile
import de.ranger.alltube.sprache.Tonspur
import de.ranger.alltube.sprache.fassung
import de.ranger.alltube.sprache.json
import de.ranger.alltube.sprache.textzeilenAus
import de.ranger.alltube.wiedergabe.Grund
import de.ranger.alltube.wiedergabe.NichtSpielbar
import de.ranger.alltube.wiedergabe.besterTon
import de.ranger.alltube.wiedergabe.bestesBild
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.coroutineContext

enum class Stufe(val hoehe: Int) { P1080(1080), P720(720), P480(480), TON(0) }
enum class Ladestand { WARTET, LAEDT, FERTIG, FEHLER }
enum class Ladefehler { NETZ, PLATZ, GESPERRT }

data class OfflineVideo(
    val video: Video, val stufe: Stufe, val stand: Ladestand, val geladen: Long = 0, val gesamt: Long = 0,
    val fehler: Ladefehler? = null, val hinzu: Long = 0,
    /** Fertige Fassung, die bis zum Ende des Ladens spielbar bleibt. */
    val ersetzt: Stufe? = null,
) {
    /** Was sich jetzt vom Handy abspielen lässt. */
    val fertigeStufe get() = if (stand == Ladestand.FERTIG) stufe else ersetzt
    val anteil get() = if (gesamt > 0) (geladen.toFloat() / gesamt).coerceIn(0f, 1f) else 0f
}

internal fun OfflineVideo.alsJson() = JSONObject().put("id", video.id).put("titel", video.titel).put("zusatz", video.zusatz)
    .put("dauer", video.dauerMs).put("bild", video.bildUrl).put("kanal", video.kanal).put("kanalId", video.kanalId).put("stufe", stufe.name).put("fertig", stand == Ladestand.FERTIG)
    .put("gesamt", gesamt).put("hinzu", hinzu).put("ersetzt", ersetzt?.name).toString()

/** Null bei kaputten Angaben. Unfertiges wartet nach einem Neustart wieder. */
internal fun offlineAus(text: String): OfflineVideo? = runCatching {
    val o = JSONObject(text)
    val fertig = o.getBoolean("fertig")
    val gesamt = o.getLong("gesamt")
    OfflineVideo(
        Video(o.getString("id"), o.getString("titel"), o.getString("zusatz"), o.getLong("dauer"), o.optString("bild").ifEmpty { null },
            kanal = o.optString("kanal").ifEmpty { null }, kanalId = o.optString("kanalId").ifEmpty { null }),
        Stufe.valueOf(o.getString("stufe")), if (fertig) Ladestand.FERTIG else Ladestand.WARTET, if (fertig) gesamt else 0, gesamt, hinzu = o.getLong("hinzu"),
        ersetzt = o.optString("ersetzt").ifEmpty { null }?.let(Stufe::valueOf),
    )
}.getOrNull()

/** Bild (außer bei nur Ton) und Ton für eine [stufe]; null, wenn YouTube keine ladbaren Dateien nennt. */
fun Antwort.dateien(stufe: Stufe, spur: Tonspur? = null): List<Formatangabe>? {
    val ladbar = formate.filter { it.url != null }
    val ton = ladbar.besterTon(spur) ?: ladbar.besterTon() ?: return null
    if (stufe == Stufe.TON) return listOf(ton)
    // Gibt es nichts so Kleines, dann das Kleinste
    val bild = ladbar.bestesBild(stufe.hoehe) ?: ladbar.filter { !it.ton }.minByOrNull { it.hoehe } ?: return null
    return listOf(bild, ton)
}

/** YouTube drosselt offene Anfragen über die ganze Datei; in Stücken lädt es mit voller Geschwindigkeit. */
private const val STUECK = 10L shl 20
private const val RESERVE = 200L shl 20
private const val VERSUCHE = 4
private const val INFO = "info.json"
private const val VORSCHAU = "vorschau.jpg"
private const val UNTERTITEL = "untertitel.json"

private class KeinPlatz : IOException("Speicher voll")
private class KeinWlan : IOException("Wartet auf WLAN")

/**
 * Gespeicherte Videos: je Video ein Ordner mit info.json, Vorschaubild, „bild“ und „ton“. Halbe Dateien tragen Format und Stand
 * im Namen, deshalb setzt ein Abbruch nur auf derselben Fassung fort. Geladen wird nacheinander in [abarbeiten], das der Dienst aufruft.
 */
class Offline(
    private val ordner: File,
    private val antwort: suspend (String) -> Antwort,
    private val dienstStarten: () -> Unit,
    private val jetzt: () -> Long = System::currentTimeMillis,
    private val pauseMs: Long = 3_000,
    private val frei: () -> Long = { ordner.usableSpace },
    private val sprachwahl: () -> Sprachwahl = { Sprachwahl(an = false) },
    private val untertitelHolen: suspend (List<Untertitel>) -> List<Textzeile> = { emptyList() },
    /** Falsch, solange auf WLAN gewartet werden soll. */
    private val darfLaden: () -> Boolean = { true },
) {
    private val _videos = MutableStateFlow(
        ordner.listFiles().orEmpty().mapNotNull { d -> File(d, INFO).takeIf { it.exists() }?.let { offlineAus(it.readText()) } }.associateBy { it.video.id },
    )
    val videos: StateFlow<Map<String, OfflineVideo>> = _videos
    @Volatile private var laufend: Pair<String, Job>? = null

    /** Auch für „andere Qualität“ und „Erneut versuchen“. */
    suspend fun speichern(video: Video, stufe: Stufe) {
        val alt = _videos.value[video.id]
        if (alt != null && alt.stufe == stufe && alt.stand != Ladestand.FEHLER) return
        val fertig = alt?.fertigeStufe
        if (alt != null && alt.stufe != stufe) austragen(video.id)
        val neu = OfflineVideo(video, stufe, Ladestand.WARTET, hinzu = alt?.hinzu ?: jetzt(), ersetzt = fertig)
        if (fertig == stufe) return withContext(Dispatchers.IO) {
            // Zurück zur alten Fassung: Sie ist noch da
            val d = File(ordner, video.id)
            d.listFiles().orEmpty().filter { it.name.endsWith(".teil") }.forEach { it.delete() }
            val bytes = File(d, "ton").length() + if (stufe == Stufe.TON) 0 else File(d, "bild").length()
            _videos.update { it + (video.id to neu) }
            setzen(neu.copy(stand = Ladestand.FERTIG, geladen = bytes, gesamt = bytes, ersetzt = null))
        }
        withContext(Dispatchers.IO) { setzen(neu) }
        dienstStarten()
    }

    /** Aus der Liste, bevor der Ladevorgang endet: So trägt er nichts mehr ein. */
    private suspend fun austragen(id: String) {
        _videos.update { it - id }
        laufend?.takeIf { it.first == id }?.second?.cancelAndJoin()
    }

    suspend fun loeschen(id: String) {
        austragen(id)
        withContext(Dispatchers.IO) { File(ordner, id).deleteRecursively() }
    }

    fun fortsetzen() { if (_videos.value.values.any { it.stand == Ladestand.WARTET }) dienstStarten() }

    /** Bild- (null bei nur Ton) und Tondatei, sobald eine Fassung vollständig da ist. */
    fun dateien(id: String): Pair<File?, File>? {
        val stufe = _videos.value[id]?.fertigeStufe ?: return null
        val ton = File(ordner, "$id/ton").takeIf { it.exists() } ?: return null
        return if (stufe == Stufe.TON) null to ton else File(ordner, "$id/bild").takeIf { it.exists() }?.let { it to ton }
    }

    fun untertitel(id: String): List<Textzeile> =
        File(ordner, "$id/$UNTERTITEL").takeIf { it.exists() }?.let { d -> runCatching { textzeilenAus(d.readText()) }.getOrNull() }.orEmpty()

    fun vorschau(id: String): File? = File(ordner, "$id/$VORSCHAU").takeIf { it.exists() }

    suspend fun abarbeiten() = coroutineScope {
        while (darfLaden()) {
            val v = _videos.value.values.filter { it.stand == Ladestand.WARTET }.minByOrNull { it.hinzu } ?: break
            // Erst eintragen, dann loslaufen: sonst verpasst loeschen() einen gerade startenden Ladevorgang
            val los = CompletableDeferred<Unit>()
            val job = launch {
                los.await()
                try { laden(v) } finally {
                    // Der Dienst wurde beendet: sonst bliebe das Video bis zum Neustart der App auf „lädt“
                    _videos.update { m -> m[v.video.id]?.takeIf { it.stand == Ladestand.LAEDT }?.let { m + (v.video.id to it.copy(stand = Ladestand.WARTET)) } ?: m }
                }
            }
            laufend = v.video.id to job
            los.complete(Unit)
            job.join()
            laufend = null
        }
    }

    private suspend fun laden(v: OfflineVideo) = withContext(Dispatchers.IO) {
        val id = v.video.id
        var versuch = 0
        var zuletzt = 0L
        while (true) {
            try {
                wlanPruefen()
                ladenEinmal(v)
                return@withContext
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                val stand = _videos.value[id] ?: return@withContext
                // Jeder Fortschritt gibt neue Versuche
                if (stand.geladen > zuletzt) { versuch = 0; zuletzt = stand.geladen }
                val fehler = when {
                    e is KeinPlatz -> Ladefehler.PLATZ
                    e is NichtSpielbar && e.grund != Grund.NETZ -> Ladefehler.GESPERRT
                    else -> Ladefehler.NETZ
                }
                if (fehler != Ladefehler.NETZ || ++versuch >= VERSUCHE) {
                    setzen(if (e is KeinWlan) stand.copy(stand = Ladestand.WARTET) else stand.copy(stand = Ladestand.FEHLER, fehler = fehler))
                    return@withContext
                }
                delay(pauseMs * versuch)
            }
        }
    }

    /** Vor jeder Anfrage: Mitten im Laden kann das Handy auf mobile Daten wechseln. Ein kurzer Aussetzer kostet nur einen Versuch. */
    private fun wlanPruefen() { if (!darfLaden()) throw KeinWlan() }

    private suspend fun ladenEinmal(v: OfflineVideo) {
        val id = v.video.id
        val a = antwort(id) // immer frisch: URLs laufen ab
        val fassung = fassung(a, sprachwahl())
        val formate = a.dateien(v.stufe, fassung.ton) ?: throw NichtSpielbar(Grund.VIDEO, null)
        val ziel = File(ordner, id).apply { mkdirs() }
        val teile = formate.map { it to File(ziel, "${if (it.ton) "ton" else "bild"}-${it.itag}-${it.lmt}.teil") }
        ziel.listFiles().orEmpty().filter { d -> d.name.endsWith(".teil") && teile.none { it.second == d } }.forEach { it.delete() }
        val gesamt = formate.sumOf { it.bytes }
        if (frei() < gesamt - teile.sumOf { it.second.length() } + RESERVE) throw KeinPlatz()
        if (!File(ziel, VORSCHAU).exists()) v.video.bildUrl?.let { url ->
            runCatching { URL(url).openStream().use { it.readBytes() } }.onSuccess { File(ziel, VORSCHAU).writeBytes(it) }
        }
        // Ohne Untertitel ist das Video trotzdem brauchbar
        if (fassung.untertitel.isNotEmpty() && !File(ziel, UNTERTITEL).exists()) try {
            File(ziel, UNTERTITEL).writeText(untertitelHolen(fassung.untertitel).json())
        } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        setzen(v.copy(stand = Ladestand.LAEDT, geladen = teile.sumOf { it.second.length() }, gesamt = gesamt, fehler = null))
        for ((f, datei) in teile) holen(f.url!!, a.userAgent, datei) { n ->
            _videos.update { m -> m[id]?.let { m + (id to it.copy(geladen = it.geladen + n)) } ?: m }
        }
        val summe = teile.sumOf { it.second.length() }
        for ((f, datei) in teile) Files.move(datei.toPath(), File(ziel, if (f.ton) "ton" else "bild").toPath(), StandardCopyOption.REPLACE_EXISTING)
        setzen(v.copy(stand = Ladestand.FERTIG, geladen = summe, gesamt = summe, fehler = null, ersetzt = null))
        if (v.stufe == Stufe.TON) File(ziel, "bild").delete()
    }

    private suspend fun holen(url: String, agent: String, datei: File, fortschritt: (Int) -> Unit) {
        RandomAccessFile(datei, "rw").use { aus ->
            var pos = aus.length()
            aus.seek(pos)
            var ende = Long.MAX_VALUE
            val puffer = ByteArray(256 * 1024)
            while (pos < ende) {
                wlanPruefen()
                val c = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("User-Agent", agent)
                    setRequestProperty("Range", "bytes=$pos-${pos + STUECK - 1}")
                }
                try {
                    // 416: Die Datei war schon vollständig, nur das Umbenennen fehlte
                    if (c.responseCode == 416 && pos > 0) return
                    if (c.responseCode != 206) throw IOException("HTTP ${c.responseCode}")
                    ende = c.getHeaderField("Content-Range")?.substringAfterLast('/')?.toLongOrNull() ?: throw IOException("Länge unbekannt")
                    val vorher = pos
                    c.inputStream.use { ein ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = ein.read(puffer)
                            if (n < 0) break
                            aus.write(puffer, 0, n)
                            pos += n
                            fortschritt(n)
                        }
                    }
                    if (pos == vorher) throw IOException("Leere Antwort")
                } finally { c.disconnect() }
            }
        }
    }

    private fun setzen(v: OfflineVideo) {
        // Beim Laden gelöscht: nicht wiederbeleben
        if (v.stand != Ladestand.WARTET && v.video.id !in _videos.value) return
        val d = File(ordner, v.video.id).apply { mkdirs() }
        // Erst daneben schreiben: Ein Absturz mitten im Schreiben darf den Eintrag nicht zerstören
        val neu = File(d, "$INFO.neu").apply { writeText(v.alsJson()) }
        if (!neu.renameTo(File(d, INFO))) { File(d, INFO).delete(); neu.renameTo(File(d, INFO)) }
        _videos.update { it + (v.video.id to v) }
    }
}
