package de.ranger.alltube.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import de.ranger.alltube.R
import de.ranger.alltube.daten.Ansicht
import de.ranger.alltube.daten.Einstellungen
import de.ranger.alltube.daten.Geste
import de.ranger.alltube.daten.Meldewahl
import de.ranger.alltube.daten.PLAETZE
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.quelle.Abschnittsart

/** Findet, was alle Wörter der [frage] enthält; Treffer im Titel zuerst. [text] liefert Titel und Erklärung. */
fun <T> hilfetreffer(frage: String, alle: List<T>, text: (T) -> Pair<String, String>): List<T> {
    val worte = frage.split(' ').filter { it.isNotEmpty() }
    if (worte.isEmpty()) return emptyList()
    fun String.trifft() = worte.all { contains(it, ignoreCase = true) }
    return alle.filter { text(it).let { (titel, mehr) -> "$titel $mehr".trifft() } }.sortedByDescending { text(it).first.trifft() }
}

private sealed interface Punkt { val titel: Int; val text: Int? }
/** Ein Wunsch lässt sich an Ort und Stelle umlegen. */
private class Wunsch(override val titel: Int, override val text: Int?, val an: (Einstellungen) -> Boolean, val setzen: Steuerung.(Boolean) -> Unit) : Punkt
private class Erklaert(val symbol: Symbol, override val titel: Int, override val text: Int, val knopf: Int = R.string.anpassen, val hin: (Steuerung.() -> Unit)? = null) : Punkt
/** Steht nur in den Einstellungen; ein Tipp führt genau dorthin. */
private class Einstellbar(override val titel: Int, override val text: Int? = null) : Punkt

private val WUENSCHE = listOf(
    R.string.wunsch_ruhe to listOf(
        Wunsch(R.string.shorts_aus, null, { it.shortsAus }) { einstellungen.shortsAus = it },
        Wunsch(R.string.gesehen_aus, null, { it.gesehenAus }) { einstellungen.gesehenAus = it },
        Wunsch(R.string.sachtitel, R.string.sachtitel_text, { it.sachtitel }) { einstellungen.sachtitel = it },
    ),
    R.string.wunsch_neues to listOf(
        Wunsch(R.string.wunsch_melden, R.string.wunsch_melden_text, { it.meldungen != Meldewahl.AUS }) { melden(if (it) Meldewahl.LIEBLINGE else Meldewahl.AUS) },
        Wunsch(R.string.shorts_melden, null, { it.meldeShorts }) { einstellungen.meldeShorts = it },
    ),
    R.string.wunsch_bequem to listOf(
        Wunsch(R.string.wunsch_werbung, R.string.wunsch_werbung_text, { Abschnittsart.WERBUNG in it.ueberspringen }) { an ->
            einstellungen.ueberspringen = if (an) einstellungen.ueberspringen + Abschnittsart.WERBUNG else einstellungen.ueberspringen - Abschnittsart.WERBUNG
        },
        Wunsch(R.string.uebersetzen, R.string.uebersetzen_text, { it.uebersetzen }) { einstellungen.uebersetzen = it },
        Wunsch(R.string.automatisch, R.string.automatisch_text, { it.autoplay }) { einstellungen.autoplay = it },
    ),
)

private val ERKLAERT = listOf(
    Erklaert(Symbol.SPIELEN, R.string.hilfe_player_titel, R.string.hilfe_player, R.string.ausprobieren) { gehe(Seite.GESTEN) },
    Erklaert(Symbol.STIFT, R.string.knoepfe_anpassen, R.string.hilfe_knoepfe) { blatt = Blatt.Knoepfe },
    Erklaert(Symbol.WEITER, R.string.kapitel, R.string.hilfe_kapitel),
    Erklaert(Symbol.LISTE, R.string.themen_anpassen, R.string.hilfe_themen) { blatt = Blatt.Themen },
    Erklaert(Symbol.STERN, R.string.lieblinge, R.string.hilfe_lieblinge, R.string.kanaele_zeigen) { gehe(Seite.ABOS) },
    Erklaert(Symbol.GLOCKE, R.string.benachrichtigungen, R.string.hilfe_meldungen) { zurEinstellung(R.string.neue_videos_melden) },
    Erklaert(Symbol.SPRACHE, R.string.sprache, R.string.hilfe_sprache) { zurEinstellung(R.string.uebersetzen) },
    Erklaert(Symbol.FERNSEHER, R.string.fernseher, R.string.hilfe_fernseher),
    Erklaert(Symbol.FILTER, R.string.sponsorblock, R.string.hilfe_sponsorblock) { zurEinstellung(R.string.sponsorblock) },
    Erklaert(Symbol.MEHR, R.string.menue_anpassen, R.string.hilfe_leiste) { blatt = Blatt.Menue },
) + (Seite.entries - Seite.GESTEN - Seite.HILFE).map { Erklaert(it.icon, it.titel, it.hilfe, R.string.oeffnen) { gehe(it) } }

private val EINSTELLBAR = listOf(
    Einstellbar(R.string.nie_uebersetzen), Einstellbar(R.string.zielsprache), Einstellbar(R.string.synchron, R.string.synchron_text), Einstellbar(R.string.neue_videos_melden),
    Einstellbar(R.string.qualitaet_wlan), Einstellbar(R.string.qualitaet_mobil), Einstellbar(R.string.beim_verlassen), Einstellbar(R.string.sprungweite), Einstellbar(R.string.ansicht),
    Einstellbar(R.string.verlauf_fuehren, R.string.verlauf_fuehren_text), Einstellbar(R.string.offline_qualitaet), Einstellbar(R.string.nur_wlan), Einstellbar(R.string.thema),
    Einstellbar(R.string.systemfarben, R.string.systemfarben_text), Einstellbar(R.string.links, R.string.links_text), Einstellbar(R.string.sichern, R.string.sichern_text), Einstellbar(R.string.wiederherstellen),
)
/** Stehen in den Einstellungen nur, solange übersetzt wird. */
private val NUR_UEBERSETZT = setOf(R.string.nie_uebersetzen, R.string.zielsprache, R.string.synchron)

@Composable
fun Hilfe(s: Steuerung) {
    val e = s.einstellungen
    var frage by rememberSaveable { mutableStateOf("") }
    var offen by rememberSaveable { mutableStateOf<Int?>(null) }
    Suchfeld(frage, stringResource(R.string.hilfe_suchen)) { frage = it }
    if (frage.isNotBlank()) {
        val alle = (WUENSCHE.flatMap { it.second } + ERKLAERT + EINSTELLBAR.filter { e.uebersetzen || it.titel !in NUR_UEBERSETZT }).map { p -> p to (stringResource(p.titel) to p.text?.let { stringResource(it) }.orEmpty()) }
        val treffer = hilfetreffer(frage, alle) { it.second }.map { it.first }
        return LazyColumn(Modifier.fillMaxSize()) {
            if (treffer.isEmpty()) item { Hinweis(stringResource(R.string.hilfe_nichts), modifier = Modifier.fillMaxWidth().padding(32.dp)) }
            items(treffer) { p ->
                when (p) {
                    is Wunsch -> Wunschzeile(p, s)
                    is Erklaert -> Erklaerzeile(p, true, s) {}
                    is Einstellbar -> Zeile(Symbol.EINSTELLUNGEN, stringResource(p.titel)) { s.zurEinstellung(p.titel) }
                }
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item { Abschnittstitel(stringResource(R.string.hilfe_modell)) }
        item { Modell(s) }
        item { Abschnittstitel(stringResource(R.string.hilfe_wuensche), Modifier.padding(top = 12.dp)) }
        items(WUENSCHE) { (titel, liste) ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), colors = CardDefaults.cardColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                Text(stringResource(titel), Modifier.padding(start = 12.dp, top = 12.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                liste.forEach { Wunschzeile(it, s) }
            }
        }
        item {
            val n = e.geuebt.size
            Box(Modifier.padding(top = 12.dp)) {
                Hinweiskarte(stringResource(R.string.gesten), if (n == 0) stringResource(R.string.gesten_text) else stringResource(R.string.gesten_stand, n, Geste.entries.size), stringResource(R.string.ausprobieren)) { s.gehe(Seite.GESTEN) }
            }
        }
        item { Abschnittstitel(stringResource(R.string.hilfe_alles), Modifier.padding(top = 12.dp)) }
        items(ERKLAERT) { p -> Erklaerzeile(p, offen == p.titel, s) { offen = if (offen == p.titel) null else p.titel } }
    }
}

@Composable
private fun Wunschzeile(w: Wunsch, s: Steuerung) = Schalter(stringResource(w.titel), w.text?.let { stringResource(it) }.orEmpty(), w.an(s.einstellungen)) { w.setzen(s, it) }

@Composable
private fun Erklaerzeile(p: Erklaert, offen: Boolean, s: Steuerung, klick: () -> Unit) {
    val zustand = stringResource(if (offen) R.string.aufgeklappt else R.string.zugeklappt)
    Row(Modifier.fillMaxWidth().clickable(onClick = klick).semantics { stateDescription = zustand }.animateContentSize().padding(horizontal = 24.dp, vertical = 14.dp), Arrangement.spacedBy(20.dp)) {
        Symbolbild(p.symbol, null)
        Column(Modifier.weight(1f)) {
            Text(stringResource(p.titel))
            if (offen) {
                Text(stringResource(p.text), Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                p.hin?.let { hin -> TextButton({ s.hin() }) { Text(stringResource(p.knopf)) } }
            }
        }
    }
}

private enum class Zone(val titel: Int, val text: Int) {
    LIEBLINGE(R.string.lieblinge, R.string.zone_lieblinge), THEMEN(R.string.zone_themen_titel, R.string.zone_themen),
    ANSICHT(R.string.ansicht, R.string.zone_ansicht), LEISTE(R.string.zone_leiste_titel, R.string.zone_leiste),
}

/** Die eigene Startseite im Kleinen: links der Bereich, rechts sein Name und Stand. Antippen erklärt ihn. */
@Composable
private fun Modell(s: Steuerung) {
    val e = s.einstellungen
    var zone by rememberSaveable { mutableStateOf(Zone.LIEBLINGE) }
    val farben = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 12.dp)) {
        Zone.entries.forEachIndexed { i, z ->
            val an = z == zone
            val form = RoundedCornerShape(topStart = if (i == 0) 24.dp else 4.dp, topEnd = if (i == 0) 24.dp else 4.dp, bottomStart = if (i == Zone.entries.lastIndex) 24.dp else 4.dp, bottomEnd = if (i == Zone.entries.lastIndex) 24.dp else 4.dp)
            Row(Modifier.fillMaxWidth().clip(form).selectable(an, role = Role.Tab) { zone = z }.padding(vertical = 2.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Box(
                    Modifier.width(168.dp).heightIn(min = 64.dp).clip(form).background(if (an) farben.primaryContainer else farben.surfaceVariant).border(2.dp, if (an) farben.primary else Color.Transparent, form).padding(10.dp),
                    Alignment.CenterStart,
                ) {
                    when (z) {
                        Zone.LIEBLINGE -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val l = e.lieblinge.take(4)
                            l.forEach { Kanalbild(it, 30.dp) }
                            repeat(4 - l.size) { Box(Modifier.size(30.dp).clip(CircleShape).background(farben.primary.copy(alpha = .25f))) }
                        }
                        // Rechts abgeschnitten wie die echte Reihe
                        Zone.THEMEN -> Row(Modifier.horizontalScroll(rememberScrollState(), enabled = false), Arrangement.spacedBy(6.dp)) {
                            e.themen.take(4).forEach { t ->
                                Text(t.anzeige(), Modifier.clip(RoundedCornerShape(6.dp)).background(farben.surface).padding(horizontal = 6.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                        Zone.ANSICHT -> Miniansicht(e.ansicht)
                        Zone.LEISTE -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { (e.leiste.map { it.symbol } + Symbol.MEHR).forEach { Icon(it.bild, null, Modifier.size(20.dp), farben.onSurfaceVariant) } }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(z.titel), color = if (an) farben.primary else farben.onSurface, style = MaterialTheme.typography.titleSmall)
                    Text(
                        when (z) {
                            Zone.LIEBLINGE -> pluralStringResource(R.plurals.kanaele_zahl, e.lieblinge.size, e.lieblinge.size)
                            Zone.THEMEN -> pluralStringResource(R.plurals.themen_zahl, e.themen.size, e.themen.size)
                            Zone.ANSICHT -> stringResource(e.ansicht.text)
                            Zone.LEISTE -> stringResource(R.string.plaetze_zahl, PLAETZE)
                        }, color = farben.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        Card(Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(contentColor = farben.onSurface)) {
            Column(Modifier.animateContentSize().padding(16.dp), Arrangement.spacedBy(10.dp)) {
                Text(stringResource(zone.text))
                when (zone) {
                    Zone.LIEBLINGE -> Button({ s.gehe(Seite.ABOS) }) { Text(stringResource(R.string.kanaele_zeigen)) }
                    Zone.THEMEN -> Button({ s.blatt = Blatt.Themen }) { Text(stringResource(R.string.themen_anpassen)) }
                    Zone.ANSICHT -> Chipreihe(Ansicht.entries, e.ansicht, { stringResource(it.text) }) { e.ansicht = it }
                    Zone.LEISTE -> Button({ s.blatt = Blatt.Menue }) { Text(stringResource(R.string.menue_anpassen)) }
                }
            }
        }
        Zeile(Symbol.SPIELEN, stringResource(R.string.knoepfe_anpassen)) { s.blatt = Blatt.Knoepfe }
        Zeile(Symbol.MEDIATHEK, stringResource(R.string.mediathek_anpassen)) { s.blatt = Blatt.Mediathek }
    }
}

@Composable
private fun Miniansicht(a: Ansicht) {
    val farbe = MaterialTheme.colorScheme.primary.copy(alpha = .45f)
    @Composable fun Bild(m: Modifier) = Box(m.clip(RoundedCornerShape(4.dp)).background(farbe))
    @Composable fun Strich(m: Modifier) = Box(m.height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .3f)))
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        when (a) {
            Ansicht.LISTE -> repeat(3) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bild(Modifier.size(48.dp, 27.dp))
                    Column(Modifier.weight(1f).padding(top = 4.dp), Arrangement.spacedBy(5.dp)) { Strich(Modifier.fillMaxWidth()); Strich(Modifier.fillMaxWidth(.6f)) }
                }
            }
            Ansicht.RASTER -> repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(2) { Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) { Bild(Modifier.fillMaxWidth().height(34.dp)); Strich(Modifier.fillMaxWidth(.8f)) } } }
            }
            Ansicht.GROSS -> { Bild(Modifier.fillMaxWidth().height(74.dp)); Strich(Modifier.fillMaxWidth(.8f)) }
        }
    }
}
