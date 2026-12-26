package de.ranger.alltube.daten

import androidx.annotation.StringRes
import de.ranger.alltube.R
import de.ranger.alltube.quelle.Art
import de.ranger.alltube.quelle.Dauer
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Merkmal
import de.ranger.alltube.quelle.Playlist
import de.ranger.alltube.quelle.Sortierung
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Zeitraum
import de.ranger.alltube.ui.Symbol
import org.json.JSONArray
import org.json.JSONObject

const val PLAETZE = 5

/** Alle festen Seiten der App, je mit Hilfetext. Nur [waehlbar] passt in die Leiste. Ohne [mehr] steht die Seite nicht unter „Mehr“, weil es einen näheren Weg gibt: Lupe, Themen auf Start, Hilfe. */
enum class Seite(@StringRes val titel: Int, val icon: Symbol, @StringRes val hilfe: Int, val waehlbar: Boolean = true, val mehr: Boolean = true) {
    START(R.string.start, Symbol.START, R.string.hilfe_start),
    ABOS(R.string.abos_titel, Symbol.ABOS, R.string.hilfe_abos),
    SUCHE(R.string.suche, Symbol.SUCHE, R.string.hilfe_suche, mehr = false),
    OFFLINE(R.string.offline, Symbol.OFFLINE, R.string.hilfe_offline),
    MEDIATHEK(R.string.mediathek, Symbol.MEDIATHEK, R.string.hilfe_mediathek),
    VERLAUF(R.string.verlauf, Symbol.VERLAUF, R.string.hilfe_verlauf),
    STATISTIK(R.string.statistik, Symbol.STATISTIK, R.string.hilfe_statistik),
    LIVE(R.string.live, Symbol.LIVE, R.string.hilfe_live, mehr = false),
    GAMING(R.string.gaming, Symbol.GAMING, R.string.hilfe_gaming, mehr = false),
    NACHRICHTEN(R.string.nachrichten, Symbol.NACHRICHTEN, R.string.hilfe_nachrichten, mehr = false),
    SPORT(R.string.sport, Symbol.SPORT, R.string.hilfe_sport, mehr = false),
    KONTO(R.string.konto, Symbol.KONTO, R.string.hilfe_konto, waehlbar = false),
    EINSTELLUNGEN(R.string.einstellungen, Symbol.EINSTELLUNGEN, R.string.hilfe_einstellungen, waehlbar = false),
    HILFE(R.string.hilfe, Symbol.HILFE, R.string.hilfe_hilfe, waehlbar = false),
    GESTEN(R.string.gesten, Symbol.SPIELEN, R.string.hilfe_player, waehlbar = false, mehr = false),
    DIAGNOSE(R.string.diagnose, Symbol.DIAGNOSE, R.string.hilfe_diagnose, waehlbar = false, mehr = false),
}

/** Wohin man in der App gehen kann; alles davon passt in die Leiste, Seiten nur wenn wählbar. */
sealed interface Ziel {
    data class Fest(val seite: Seite) : Ziel
    data class Kanalziel(val kanal: Kanal) : Ziel
    data class Playlistziel(val playlist: Playlist) : Ziel
    data class Suchziel(val text: String, val filter: Suchfilter = Suchfilter()) : Ziel
}

val STANDARD: List<Ziel> = listOf(Seite.START, Seite.ABOS, Seite.VERLAUF, Seite.OFFLINE, Seite.MEDIATHEK).map { Ziel.Fest(it) }

fun mehrSeiten(leiste: List<Ziel>) = Seite.entries.filter { it.mehr && Ziel.Fest(it) !in leiste }

/** Immer genau [PLAETZE] verschiedene Punkte: Unbekanntes fällt weg, Fehlendes füllt der Standard auf. */
fun leisteAus(text: String?): List<Ziel> =
    (zieleAus(text).filter { it !is Ziel.Fest || it.seite.waehlbar } + STANDARD).distinct().take(PLAETZE)

/** [platz] bekommt [neu]; steht [neu] schon woanders in der Leiste, tauschen beide. */
fun List<Ziel>.mit(platz: Int, neu: Ziel): List<Ziel> = mapIndexed { i, s -> if (i == platz) neu else if (s == neu) this[platz] else s }

// JSON-Fassungen für Einstellungen und Sicherung

fun Kanal.json(): JSONObject = JSONObject().put("id", id).put("name", name).put("bild", bildUrl)
fun kanalAus(o: JSONObject) = Kanal(o.getString("id"), o.getString("name"), o.optString("bild").ifEmpty { null })

fun Suchfilter.json(): JSONObject = JSONObject().put("sortierung", sortierung.name).put("zeitraum", zeitraum?.name).put("art", art?.name)
    .put("dauer", dauer?.name).put("merkmale", JSONArray(merkmale.map { it.name }))

inline fun <reified T : Enum<T>> wert(name: String?): T? = enumValues<T>().firstOrNull { it.name == name }

fun filterAus(o: JSONObject) = Suchfilter(
    wert(o.optString("sortierung")) ?: Sortierung.RELEVANZ, wert<Zeitraum>(o.optString("zeitraum")), wert<Art>(o.optString("art")), wert<Dauer>(o.optString("dauer")),
    o.optJSONArray("merkmale").texte().mapNotNull { wert<Merkmal>(it) }.toSet(),
)

fun Ziel.json(): JSONObject = when (this) {
    is Ziel.Fest -> JSONObject().put("seite", seite.name)
    is Ziel.Kanalziel -> JSONObject().put("kanal", kanal.json())
    is Ziel.Playlistziel -> JSONObject().put("playlist", JSONObject().put("id", playlist.id).put("titel", playlist.titel))
    is Ziel.Suchziel -> JSONObject().put("suche", text).put("filter", filter.json())
}

fun zielAus(o: JSONObject): Ziel? = runCatching {
    when {
        o.has("seite") -> wert<Seite>(o.getString("seite"))?.let { Ziel.Fest(it) }
        o.has("kanal") -> Ziel.Kanalziel(kanalAus(o.getJSONObject("kanal")))
        o.has("playlist") -> o.getJSONObject("playlist").let { Ziel.Playlistziel(Playlist(it.getString("id"), it.getString("titel"))) }
        o.has("suche") -> Ziel.Suchziel(o.getString("suche"), filterAus(o.getJSONObject("filter")))
        else -> null
    }
}.getOrNull()

fun zieleAus(text: String?): List<Ziel> = objekte(text) { zielAus(it) }

fun JSONArray?.texte(): List<String> = if (this == null) emptyList() else List(length()) { optString(it) }

/** Kaputte Einträge fallen einzeln weg statt alles zu verwerfen. */
fun <T : Any> objekte(text: String?, aus: (JSONObject) -> T?): List<T> {
    val a = runCatching { JSONArray(text.orEmpty()) }.getOrNull() ?: return emptyList()
    return List(a.length()) { a.optJSONObject(it) }.mapNotNull { o -> o?.let { runCatching { aus(it) }.getOrNull() } }
}
