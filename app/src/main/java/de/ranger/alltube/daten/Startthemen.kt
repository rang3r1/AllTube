package de.ranger.alltube.daten

import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Eintrag
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Video
import org.json.JSONArray
import org.json.JSONObject

/** Darstellung der Videolisten. */
enum class Ansicht { LISTE, RASTER, GROSS }

/** Was in der Knopfzeile der Startseite steht, in der Reihenfolge des Nutzers. */
sealed interface Startthema {
    data class Fest(val bereich: Bereich) : Startthema
    /** Vom Nutzer angelegt; der Name ist eindeutig. */
    sealed interface Benannt : Startthema { val name: String }
    /** Eine gemerkte Suche unter eigenem Namen. */
    data class Eigen(override val name: String, val text: String, val filter: Suchfilter = Suchfilter()) : Benannt
    /** Neue Videos nur dieser Kanäle, siehe docs/adr/0005. */
    data class Gruppe(override val name: String, val kanaele: List<Kanal>) : Benannt
    data object Lieblinge : Startthema
    /** Platz der persönlichen Reihen, die YouTube gerade liefert. */
    data object Youtube : Startthema
}

val THEMEN_AB_WERK = listOf(Startthema.Fest(Bereich.FUER_DICH), Startthema.Lieblinge, Startthema.Youtube)

fun Startthema.json(): JSONObject = when (this) {
    is Startthema.Fest -> JSONObject().put("fest", bereich.name)
    is Startthema.Eigen -> JSONObject().put("name", name).put("text", text).put("filter", filter.json())
    is Startthema.Gruppe -> JSONObject().put("name", name).put("kanaele", JSONArray(kanaele.map { it.json() }))
    Startthema.Lieblinge -> JSONObject().put("art", "lieblinge")
    Startthema.Youtube -> JSONObject().put("art", "youtube")
}

fun themenAus(text: String?): List<Startthema> = if (text == null) THEMEN_AB_WERK else objekte(text) { o ->
    when {
        o.has("fest") -> wert<Bereich>(o.getString("fest"))?.let { Startthema.Fest(it) }
        o.has("kanaele") -> Startthema.Gruppe(o.getString("name"), objekte(o.getJSONArray("kanaele").toString()) { kanalAus(it) })
        o.has("text") -> Startthema.Eigen(o.getString("name"), o.getString("text"), filterAus(o.getJSONObject("filter")))
        o.optString("art") == "lieblinge" -> Startthema.Lieblinge
        o.optString("art") == "youtube" -> Startthema.Youtube
        else -> null
    }
}

/** Neues vor YouTubes Themen; [statt] oder ein Thema gleichen Namens wird an seinem Platz ersetzt. */
fun List<Startthema>.mit(neu: Startthema.Benannt, statt: Startthema.Benannt? = null): List<Startthema> {
    fun gleich(t: Startthema) = t is Startthema.Benannt && t.name.equals(neu.name, true)
    val platz = indexOfFirst { it == statt }.takeIf { it >= 0 } ?: indexOfFirst(::gleich).takeIf { it >= 0 }
    if (platz != null) return mapIndexedNotNull { i, t -> if (i == platz) neu else t.takeUnless(::gleich) }
    val vor = indexOf(Startthema.Youtube).takeIf { it >= 0 } ?: size
    return take(vor) + neu + drop(vor)
}

fun Startthema.Gruppe.umschalten(k: Kanal) = copy(kanaele = if (kanaele.any { it.id == k.id }) kanaele.filter { it.id != k.id } else kanaele + k.copy(zusatz = "", neu = false))
fun Startthema.Gruppe.zeigt(e: Eintrag) = e is Video && kanaele.any { it.id == e.kanalId }
/** Sonst fehlten nicht abonnierte Kanäle; [abos] ist null, solange die Liste lädt. */
fun Startthema.Gruppe.imAbofeed(angemeldet: Boolean, abos: List<Kanal>?) = angemeldet && (abos == null || kanaele.all { k -> abos.any { it.id == k.id } })

/** Ein Knopf; [youtube] nennt die Reihe, wenn [thema] nur YouTubes Platz ist. */
data class Startknopf(val thema: Startthema, val youtube: String? = null) {
    val schluessel get() = when (thema) {
        is Startthema.Fest -> "fest:${thema.bereich.name}"
        is Startthema.Benannt -> "eigen:${thema.name.lowercase()}"
        Startthema.Lieblinge -> "lieblinge"
        Startthema.Youtube -> "yt:$youtube"
    }
}

private fun List<String>.hat(name: String) = any { it.equals(name, true) }

fun startknoepfe(themen: List<Startthema>, youtube: List<String>, ausgeblendet: List<String>, angemeldet: Boolean, lieblinge: Boolean): List<Startknopf> {
    val eigene = themen.filterIsInstance<Startthema.Benannt>().map { it.name }
    return themen.flatMap { t ->
        when (t) {
            is Startthema.Fest -> if (t.bereich == Bereich.FUER_DICH && !angemeldet) emptyList() else listOf(Startknopf(t))
            is Startthema.Benannt -> listOf(Startknopf(t))
            Startthema.Lieblinge -> if (lieblinge) listOf(Startknopf(t)) else emptyList()
            Startthema.Youtube -> if (!angemeldet) emptyList() else youtube.filter { !ausgeblendet.hat(it) && !eigene.hat(it) }.map { Startknopf(t, it) }
        }
    }.distinctBy { it.schluessel }.ifEmpty { (Bereich.entries - Bereich.FUER_DICH).map { Startknopf(Startthema.Fest(it)) } }
}

private val ANHANG = Regex(" (und weitere|and more)$", RegexOption.IGNORE_CASE)
fun themenname(titel: String) = titel.trim().replace(ANHANG, "")

// shortcut: YouTube kennzeichnet seine festen Reihen nicht; erkannt werden die Namen in den beiden Sprachen der App
private val FESTE_REIHE = Regex("hochgeladen|empfohlen|zufällig|deine |shorts|uploaded|recommended|random|your ", RegexOption.IGNORE_CASE)
/** Falsch bei Reihen wie „Kürzlich hochgeladen“, deren Name als Suche Unsinn ergibt. */
fun alsSucheTauglich(name: String) = !FESTE_REIHE.containsMatchIn(name)

enum class Grund { YOUTUBE, GESUCHT, GESEHEN }
data class Themenvorschlag(val name: String, val grund: Grund)

private const val OFT_GESEHEN = 3

/** Aus YouTubes Themen, eigenen Suchen und Kanälen, von denen mehrere Videos im Verlauf stehen. */
fun vorschlaege(youtube: List<String>, letzteSuchen: List<String>, kontosuchen: List<String>, geseheneKanaele: List<String?>, vorhanden: List<String>): List<Themenvorschlag> {
    val kanaele = geseheneKanaele.filterNotNull().groupingBy { it }.eachCount().filter { it.value >= OFT_GESEHEN }.entries.sortedByDescending { it.value }.map { it.key }
    return (youtube.filter(::alsSucheTauglich).map { Themenvorschlag(it, Grund.YOUTUBE) } + (letzteSuchen + kontosuchen).distinctBy { it.lowercase() }.take(12).map { Themenvorschlag(it, Grund.GESUCHT) } +
        kanaele.take(6).map { Themenvorschlag(it, Grund.GESEHEN) }).filter { !vorhanden.hat(it.name) }.distinctBy { it.name.lowercase() }
}

private val TRENNER = Regex("\\s*[|:(\\[]|\\s[-–—]\\s|[.!?](\\s|$)")
/** Der Anfang eines Videotitels als Vorlage für ein Thema; der Nutzer kürzt selbst weiter. */
fun suchworteAus(titel: String): String = titel.split(TRENNER).first().trim().ifEmpty { titel.trim() }
