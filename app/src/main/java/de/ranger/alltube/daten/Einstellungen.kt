package de.ranger.alltube.daten

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import de.ranger.alltube.offline.Stufe
import de.ranger.alltube.quelle.Abschnittsart
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.sprache.Sprachwahl
import org.json.JSONArray
import org.json.JSONObject
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class Thema { SYSTEM, HELL, DUNKEL }
/** Obergrenze der Bildhöhe; 0 richtet sich nach Bildschirm und Verbindung. */
enum class Qualitaet(val hoehe: Int) { AUTO(0), P2160(2160), P1440(1440), P1080(1080), P720(720), P480(480), P360(360) }
enum class BeimVerlassen { BILD_IN_BILD, HINTERGRUND, PAUSE }
enum class Meldewahl { AUS, LIEBLINGE, ALLE }
/** Knöpfe unter dem Video. */
enum class Knopf { MAG, OFFLINE, MERKEN, TEILEN, FERNSEHER, SPRACHE, TEMPO, TIMER }
val KNOEPFE_AB_WERK = listOf(Knopf.MAG, Knopf.OFFLINE, Knopf.MERKEN, Knopf.TEILEN)

private const val LETZTE_SUCHEN = 20

/** Alle Einstellungen als Text in den SharedPreferences; jede Änderung ist sofort in der Oberfläche sichtbar. */
class Einstellungen(private val prefs: SharedPreferences) {
    private val alle = mutableListOf<Wert<*>>()

    private inner class Wert<T>(val name: String, private val lesen: (String?) -> T, private val schreiben: (T) -> String) : ReadWriteProperty<Any?, T> {
        private val zustand = mutableStateOf(lesen(prefs.getString(name, null)))
        init { alle += this }
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = zustand.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) { zustand.value = value; prefs.edit().putString(name, schreiben(value)).apply() }
        fun neu() { zustand.value = lesen(prefs.getString(name, null)) }
    }

    private fun schalter(name: String, standard: Boolean) = Wert(name, { it?.toBooleanStrictOrNull() ?: standard }, { it.toString() })
    private fun zahl(name: String, standard: Int) = Wert(name, { it?.toIntOrNull() ?: standard }, { it.toString() })
    private inline fun <reified T : Enum<T>> wahl(name: String, standard: T) = Wert(name, { wert<T>(it) ?: standard }, { it.name })
    private inline fun <reified T : Enum<T>> mehrere(name: String, standard: List<T>) =
        Wert(name, { t -> t?.split(',')?.mapNotNull { wert<T>(it) } ?: standard }, { l -> l.joinToString(",") { it.name } })
    private fun texte(name: String, standard: List<String> = emptyList()) = Wert(name, { t -> t?.let { runCatching { JSONArray(it).texte() }.getOrNull() } ?: standard }, { JSONArray(it).toString() })
    private fun kanaele(name: String) = Wert(name, { t -> objekte(t) { kanalAus(it) } }, { l -> JSONArray(l.map { it.json() }).toString() })
    private fun ziele(name: String, lesen: (String?) -> List<Ziel>) = Wert(name, lesen, { l -> JSONArray(l.map { it.json() }).toString() })

    // Menü und Aussehen
    var leiste by ziele("leiste", ::leisteAus)
    /** Kanäle, Playlists und Suchen, die unter „Mehr“ stehen und in die Leiste passen. */
    var angeheftet by ziele("angeheftet", ::zieleAus)
    var themen by Wert("themen", ::themenAus) { l -> JSONArray(l.map { it.json() }).toString() }
    /** Von YouTube gelieferte Themen, die nicht erscheinen sollen. */
    var youtubeAus by texte("youtubeAus")
    var ansicht by wahl("ansicht", Ansicht.LISTE)
    /** Neueste Videos der Lieblinge, deren Ring schon angetippt wurde. */
    var angeschaut by texte("angeschaut")
    /** Video, das nicht mehr unter „Weitersehen“ stehen soll. */
    var weggewischt by Wert("weggewischt", { it.orEmpty() }, { it })
    var knoepfe by mehrere("knoepfe", KNOEPFE_AB_WERK)
    var thema by wahl("thema", Thema.SYSTEM)
    var systemfarben by schalter("systemfarben", false)

    // Mediathek
    var mediathek by mehrere("mediathek", TEILE_AB_WERK)
    var plaetze by ziele("plaetze") { if (it == null) PLAETZE_AB_WERK else zieleAus(it).take(FESTE_PLAETZE) }
    var ordnung by wahl("ordnung", Ordnung.STANDARD)
    var mediathekRaster by schalter("mediathekRaster", false)
    /** Kennungen geöffneter Playlists und Kanäle, neueste zuerst. */
    var zuletztGeoeffnet by texte("zuletztGeoeffnet")

    // Wiedergabe
    var qualitaetWlan by wahl("qualitaetWlan", Qualitaet.AUTO)
    var qualitaetMobil by wahl("qualitaetMobil", Qualitaet.P720)
    /** In Prozent, 100 ist normal. */
    var tempo by zahl("tempo", 100)
    var sprung by zahl("sprung", 10)
    var autoplay by schalter("autoplay", true)
    var beimVerlassen by wahl("beimVerlassen", BeimVerlassen.BILD_IN_BILD)
    var ueberspringen by mehrere("ueberspringen", listOf(Abschnittsart.WERBUNG, Abschnittsart.EIGENWERBUNG, Abschnittsart.AUFRUF))
    var verlaufFuehren by schalter("verlaufFuehren", true)

    // Sprache
    var uebersetzen by schalter("uebersetzen", true)
    var nieUebersetzen by texte("nieUebersetzen", listOf("de", "en"))
    var zielsprache by Wert("zielsprache", { it ?: "en" }, { it })
    var synchron by schalter("synchron", true)
    val sprachwahl get() = Sprachwahl(uebersetzen, nieUebersetzen.toSet(), zielsprache, synchron)

    // Listen
    var lieblinge by kanaele("lieblinge")
    var ausgeblendet by kanaele("ausgeblendet")
    var shortsAus by schalter("shortsAus", false)
    var gesehenAus by schalter("gesehenAus", false)
    var sachtitel by schalter("sachtitel", false)
    var letzteSuchen by texte("letzteSuchen")

    // Meldungen und Offline
    var meldungen by wahl("meldungen", Meldewahl.LIEBLINGE)
    var meldeShorts by schalter("meldeShorts", false)
    /** Zuletzt gewählte Offline-Qualität. */
    var stufe by wahl("stufe", Stufe.P720)
    var offlineNurWlan by schalter("offlineNurWlan", false)

    var begruesst by schalter("begruesst", false)
    var geuebt by mehrere("geuebt", emptyList<Geste>())
    var tippsWeg by mehrere("tippsWeg", emptyList<TippArt>())
    /** Tag des letzten beantworteten Tipps. */
    var tippTag by zahl("tippTag", 0)

    fun istLiebling(kanalId: String?) = lieblinge.any { it.id == kanalId }
    fun lieblingUmschalten(k: Kanal) { lieblinge = if (istLiebling(k.id)) lieblinge.filter { it.id != k.id } else lieblinge + k.copy(zusatz = "", neu = false) }
    fun anheften(z: Ziel) { if (z in angeheftet) angeheftet -= z else angeheftet += z }
    /** Gelöstes darf auch nicht in der Leiste bleiben. */
    fun loesen(z: Ziel) { angeheftet -= z; if (z in leiste) leiste = (leiste - z + STANDARD).distinct().take(PLAETZE) }
    fun youtubeThema(name: String, an: Boolean) { youtubeAus = youtubeAus.filter { !it.equals(name, true) } + if (an) emptyList() else listOf(name) }
    fun geoeffnet(id: String) { if (zuletztGeoeffnet.firstOrNull() != id) zuletztGeoeffnet = (listOf(id) + (zuletztGeoeffnet - id)).take(100) }
    fun tippErledigt(t: TippArt, heute: Int) { tippsWeg = (tippsWeg + t).distinct(); tippTag = heute }
    fun gesucht(text: String) { letzteSuchen = (listOf(text) + letzteSuchen.filter { !it.equals(text, true) }).take(LETZTE_SUCHEN) }

    fun sichern(): String = JSONObject().put("alltube", 1).put("werte", JSONObject().apply { alle.forEach { w -> prefs.getString(w.name, null)?.let { put(w.name, it) } } }).toString(1)

    /** Nur bekannte Namen; falsch, wenn es keine Sicherung dieser App ist. */
    fun wiederherstellen(text: String): Boolean {
        val werte = runCatching { JSONObject(text).takeIf { it.has("alltube") }?.getJSONObject("werte") }.getOrNull() ?: return false
        prefs.edit().apply { alle.forEach { if (werte.has(it.name)) putString(it.name, werte.getString(it.name)) else remove(it.name) } }.apply()
        alle.forEach { it.neu() }
        return true
    }
}
