package de.ranger.alltube.ui

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.ranger.alltube.R
import de.ranger.alltube.offline.Stufe

const val PLAETZE = 5

/** Alle Seiten der App, je mit Hilfetext. Nur [waehlbar] passt in die Leiste; der Rest steht immer unter „Mehr“. */
enum class Seite(@StringRes val titel: Int, val icon: Symbol, @StringRes val hilfe: Int, val waehlbar: Boolean = true) {
    START(R.string.start, Symbol.START, R.string.hilfe_start),
    SUCHE(R.string.suche, Symbol.SUCHE, R.string.hilfe_suche),
    OFFLINE(R.string.offline, Symbol.OFFLINE, R.string.hilfe_offline),
    MUSIK(R.string.musik, Symbol.MUSIK, R.string.hilfe_musik),
    LIVE(R.string.live, Symbol.LIVE, R.string.hilfe_live),
    GAMING(R.string.gaming, Symbol.GAMING, R.string.hilfe_gaming),
    NACHRICHTEN(R.string.nachrichten, Symbol.NACHRICHTEN, R.string.hilfe_nachrichten),
    KONTO(R.string.konto, Symbol.KONTO, R.string.hilfe_konto, waehlbar = false),
    HILFE(R.string.hilfe, Symbol.HILFE, R.string.hilfe_hilfe, waehlbar = false),
    DIAGNOSE(R.string.diagnose, Symbol.DIAGNOSE, R.string.hilfe_diagnose, waehlbar = false),
}

val STANDARD = Seite.entries.take(PLAETZE)

/** Immer genau [PLAETZE] verschiedene Punkte: Unbekanntes fällt weg, Fehlendes füllt der Standard auf. */
fun leisteAus(text: String?): List<Seite> =
    (text.orEmpty().split(',').mapNotNull { n -> Seite.entries.firstOrNull { it.name == n && it.waehlbar } } + STANDARD)
        .distinct().take(PLAETZE)

/** [platz] bekommt [neu]; steht [neu] schon woanders in der Leiste, tauschen beide. */
fun List<Seite>.mit(platz: Int, neu: Seite): List<Seite> = mapIndexed { i, s -> if (i == platz) neu else if (s == neu) this[platz] else s }

class Einstellungen(private val prefs: SharedPreferences) {
    var leiste by mutableStateOf(leisteAus(prefs.getString("leiste", null)))
        private set

    /** Zuletzt gewählte Offline-Qualität. */
    var stufe by mutableStateOf(Stufe.entries.firstOrNull { it.name == prefs.getString("stufe", null) } ?: Stufe.P720)
        private set

    fun leisteSetzen(l: List<Seite>) {
        leiste = l
        prefs.edit().putString("leiste", l.joinToString(",") { it.name }).apply()
    }

    fun stufeMerken(s: Stufe) {
        stufe = s
        prefs.edit().putString("stufe", s.name).apply()
    }
}
