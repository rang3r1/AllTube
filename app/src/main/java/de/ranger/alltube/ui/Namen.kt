package de.ranger.alltube.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.ranger.alltube.R
import de.ranger.alltube.daten.Ansicht
import de.ranger.alltube.daten.BeimVerlassen
import de.ranger.alltube.daten.Fundort
import de.ranger.alltube.daten.Knopf
import de.ranger.alltube.daten.Mediathekteil
import de.ranger.alltube.daten.Meldewahl
import de.ranger.alltube.daten.Ordnung
import de.ranger.alltube.daten.Qualitaet
import de.ranger.alltube.daten.Thema
import de.ranger.alltube.offline.Stufe
import de.ranger.alltube.quelle.Abschnittsart
import de.ranger.alltube.quelle.Art
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Dauer
import de.ranger.alltube.quelle.Kanalsortierung
import de.ranger.alltube.quelle.Merkmal
import de.ranger.alltube.quelle.Sortierung
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Zeitraum
import de.ranger.alltube.sprache.Tonart
import de.ranger.alltube.sprache.Tonspur
import de.ranger.alltube.sprache.sprachcode
import java.util.Locale

/** Beschriftungen aller Auswahlwerte an einem Ort. */
@get:StringRes
val Enum<*>.text: Int get() = when (this) {
    Stufe.P1080 -> R.string.stufe_1080
    Stufe.P720 -> R.string.stufe_720
    Stufe.P480 -> R.string.stufe_480
    Stufe.TON -> R.string.stufe_ton
    Mediathekteil.WEITERSEHEN -> R.string.weitersehen
    Mediathekteil.PLAETZE -> R.string.mediathek_plaetze
    Mediathekteil.PLAYLISTS, Fundort.PLAYLISTS -> R.string.playlists
    Mediathekteil.OFFLINE, Fundort.OFFLINE -> R.string.offline
    Mediathekteil.KANAELE, Fundort.KANAELE -> R.string.kanaele
    Mediathekteil.SUCHEN -> R.string.gemerkte_suchen
    Fundort.VERLAUF -> R.string.verlauf
    Ordnung.STANDARD -> R.string.ordnung_standard
    Ordnung.ZULETZT -> R.string.ordnung_zuletzt
    Ordnung.NAME -> R.string.ordnung_name
    Ansicht.LISTE -> R.string.ansicht_liste
    Ansicht.RASTER -> R.string.ansicht_raster
    Ansicht.GROSS -> R.string.ansicht_gross
    Bereich.FUER_DICH -> R.string.fuer_dich
    Bereich.GAMING -> R.string.gaming
    Bereich.LIVE -> R.string.live
    Bereich.NACHRICHTEN -> R.string.nachrichten
    Bereich.SPORT -> R.string.sport
    Knopf.MAG -> R.string.mag
    Knopf.OFFLINE -> R.string.offline
    Knopf.MERKEN -> R.string.merken
    Knopf.TEILEN -> R.string.teilen
    Knopf.FERNSEHER -> R.string.fernseher
    Knopf.SPRACHE -> R.string.sprache
    Knopf.TEMPO -> R.string.tempo
    Knopf.TIMER -> R.string.timer
    Abschnittsart.WERBUNG -> R.string.sb_werbung
    Abschnittsart.EIGENWERBUNG -> R.string.sb_eigenwerbung
    Abschnittsart.AUFRUF -> R.string.sb_aufruf
    Abschnittsart.INTRO -> R.string.sb_intro
    Abschnittsart.ABSPANN -> R.string.sb_abspann
    Abschnittsart.VORSCHAU -> R.string.sb_vorschau
    Abschnittsart.FUELLSTOFF -> R.string.sb_fuellstoff
    Thema.SYSTEM -> R.string.thema_system
    Thema.HELL -> R.string.thema_hell
    Thema.DUNKEL -> R.string.thema_dunkel
    BeimVerlassen.BILD_IN_BILD -> R.string.bild_in_bild
    BeimVerlassen.HINTERGRUND -> R.string.verlassen_hintergrund
    BeimVerlassen.PAUSE -> R.string.verlassen_pause
    Meldewahl.AUS -> R.string.aus
    Meldewahl.LIEBLINGE -> R.string.lieblinge
    Meldewahl.ALLE -> R.string.alle_abos
    Kanalsortierung.NEUESTE -> R.string.neueste
    Kanalsortierung.BELIEBT -> R.string.beliebt
    Kanalsortierung.AELTESTE -> R.string.aelteste
    Sortierung.RELEVANZ -> R.string.relevanz
    Sortierung.AUFRUFE -> R.string.aufrufe
    Zeitraum.HEUTE -> R.string.heute
    Zeitraum.WOCHE -> R.string.woche
    Zeitraum.MONAT -> R.string.monat
    Zeitraum.JAHR -> R.string.jahr
    Art.VIDEO -> R.string.video
    Art.KANAL -> R.string.kanal
    Art.PLAYLIST -> R.string.playlist
    Dauer.UNTER_4 -> R.string.dauer_kurz
    Dauer.VON_4_BIS_20 -> R.string.dauer_mittel
    Dauer.UEBER_20 -> R.string.dauer_lang
    Merkmal.HD -> R.string.hd
    Merkmal.UNTERTITEL -> R.string.untertitel
    Merkmal.LIVE -> R.string.live
    Merkmal.VIERK -> R.string.vierk
    Merkmal.HDR -> R.string.hdr
    else -> R.string.unbekannt
}

val Qualitaet.anzeige @Composable get() = if (this == Qualitaet.AUTO) stringResource(R.string.auto) else "${hoehe}p"

/** Nur was YouTube nach unserer Messung auch beachtet (docs/adr/0002). */
val SORTIERUNGEN = listOf(Sortierung.RELEVANZ, Sortierung.AUFRUFE)
val ZEITRAEUME = Zeitraum.entries - Zeitraum.STUNDE
val ARTEN = Art.entries - Art.FILM

fun Suchfilter.einzeln(): List<Pair<Enum<*>, Suchfilter>> = listOfNotNull(
    sortierung.takeIf { it != Sortierung.RELEVANZ }?.let { it to copy(sortierung = Sortierung.RELEVANZ) }, zeitraum?.let { it to copy(zeitraum = null) },
    art?.let { it to copy(art = null) }, dauer?.let { it to copy(dauer = null) },
) + merkmale.map { it to copy(merkmale = merkmale - it) }

fun tempoText(prozent: Int): String = String.format(Locale.getDefault(), if (prozent % 10 == 0) "%.1f×" else "%.2f×", prozent / 100f)

val SPRACHEN = listOf("en", "de", "ar", "cs", "da", "el", "es", "fi", "fr", "he", "hi", "id", "it", "ja", "ko", "nl", "no", "pl", "pt", "ru", "sv", "th", "tr", "uk", "vi", "zh")
@Composable
fun sprachname(code: String?): String = sprachcode(code)?.let { Locale.forLanguageTag(it).displayLanguage.replaceFirstChar(Char::uppercase) } ?: stringResource(R.string.unbekannt)

@Composable
fun Tonspur.name(): String = "${sprachname(sprache)}, " + stringResource(when (art) { Tonart.ORIGINAL -> R.string.ton_original; Tonart.SYNCHRON -> R.string.ton_synchron; Tonart.AUTOMATISCH -> R.string.ton_automatisch })
