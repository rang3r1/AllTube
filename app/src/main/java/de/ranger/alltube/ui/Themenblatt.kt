package de.ranger.alltube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ranger.alltube.R
import de.ranger.alltube.daten.Ansicht
import de.ranger.alltube.daten.Grund
import de.ranger.alltube.daten.Startthema
import de.ranger.alltube.daten.THEMEN_AB_WERK
import de.ranger.alltube.daten.vorschlaege
import de.ranger.alltube.quelle.Bereich
import kotlinx.coroutines.CancellationException

/** Reihenfolge und Auswahl der Themen auf der Startseite. */
@Composable
fun Themenblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.themen_anpassen), zu) {
    val e = s.einstellungen
    e.themen.forEachIndexed { i, t ->
        key(t) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t.anzeige(), Modifier.weight(1f))
                if (i > 0) IconButton({ e.themen = e.themen.toMutableList().apply { add(i - 1, removeAt(i)) } }) { Symbolbild(Symbol.HOCH, stringResource(R.string.nach_oben)) }
                if (t is Startthema.Benannt) IconButton({ s.bearbeiten(t) }) { Symbolbild(Symbol.STIFT, stringResource(R.string.bearbeiten)) }
                IconButton({ e.themen -= t }) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.entfernen, t.anzeige())) }
            }
        }
    }
    Zeile(Symbol.PLUS, stringResource(R.string.thema_neu)) { s.blatt = Blatt.Thema() }
    if (Startthema.Youtube in e.themen && s.angemeldet == true) {
        Abschnittstitel(stringResource(R.string.themen_youtube), Modifier.padding(horizontal = 12.dp))
        Erklaerung(stringResource(R.string.themen_youtube_text))
        (s.themen.map { it.titel } + e.youtubeAus).distinctBy { it.lowercase() }.sorted().forEach { n ->
            Row(Modifier.padding(horizontal = 12.dp)) { Schalter(n, "", e.youtubeAus.none { it.equals(n, true) }) { e.youtubeThema(n, it) } }
        }
    }
    Abschnittstitel(stringResource(R.string.ansicht), Modifier.padding(horizontal = 12.dp))
    Row(Modifier.padding(horizontal = 12.dp)) { Chipreihe(Ansicht.entries, e.ansicht, { stringResource(it.text) }) { e.ansicht = it } }
    val fehlt = (THEMEN_AB_WERK + Bereich.entries.map { Startthema.Fest(it) }).distinct() - e.themen.toSet()
    if (fehlt.isNotEmpty()) {
        Abschnittstitel(stringResource(R.string.themen_weitere), Modifier.padding(horizontal = 12.dp))
        fehlt.forEach { Zeile(Symbol.PLUS, it.anzeige()) { e.themen += it } }
    }
}

/** Neues Thema mit Vorschlägen oder ein vorhandenes ändern. */
@Composable
fun Themaneu(b: Blatt.Thema, s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(if (b.alt == null) R.string.thema_neu else R.string.thema_bearbeiten), zu) {
    var text by remember(b) { mutableStateOf(b.alt?.text ?: b.vorlage) }
    var name by remember(b) { mutableStateOf(b.alt?.name.orEmpty()) }
    var filter by remember(b) { mutableStateOf(b.alt?.filter ?: b.filter) }
    var filterblatt by remember { mutableStateOf(false) }
    if (b.alt == null && b.vorlage.isEmpty()) Row(Modifier.padding(horizontal = 12.dp)) { Themenart(false, s) }
    val feld = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)
    OutlinedTextField(text, { text = it }, feld, label = { Text(stringResource(R.string.suchworte)) }, singleLine = true)
    OutlinedTextField(name, { name = it }, feld, label = { Text(stringResource(R.string.thema_name)) }, placeholder = { Text(text) }, singleLine = true)
    Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Row(Modifier.weight(1f)) { Zeile(Symbol.FILTER, stringResource(R.string.filter), filter.einzeln().size.takeIf { it > 0 }?.toString().orEmpty()) { filterblatt = true } }
        Button({ zu(); s.themaAnlegen(Startthema.Eigen(name.trim().ifEmpty { text.trim() }, text.trim(), filter), b.alt) }, Modifier.padding(end = 12.dp), enabled = text.isNotBlank()) { Text(stringResource(R.string.speichern)) }
    }
    if (filterblatt) Filterblatt(filter, s, { filterblatt = false }) { filter = it }
    val e = s.einstellungen
    val kontosuchen by produceState(emptyList<String>()) {
        // Ohne Eingabe nennt YouTube die letzten Suchen des Kontos
        if (b.alt == null && s.angemeldet == true) try { value = s.quelle.suchvorschlaege("") } catch (x: CancellationException) { throw x } catch (_: Exception) {}
    }
    if (b.alt == null && b.vorlage.isEmpty()) {
        val v = vorschlaege(
            s.themen.map { it.titel }.filter { n -> e.youtubeAus.none { it.equals(n, true) } }, e.letzteSuchen, kontosuchen,
            s.verlauf.alle.value.values.map { it.video.kanal }, e.themen.filterIsInstance<Startthema.Benannt>().map { it.name },
        )
        if (v.isNotEmpty()) Abschnittstitel(stringResource(R.string.passt_zu_dir), Modifier.padding(horizontal = 12.dp))
        v.forEach { x ->
            Zeile(Symbol.PLUS, x.name, stringResource(when (x.grund) { Grund.YOUTUBE -> R.string.grund_youtube; Grund.GESUCHT -> R.string.grund_gesucht; Grund.GESEHEN -> R.string.grund_gesehen })) {
                zu(); s.themaAnlegen(Startthema.Eigen(x.name, x.name))
            }
        }
    }
}
