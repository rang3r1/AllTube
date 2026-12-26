package de.ranger.alltube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.ranger.alltube.R
import de.ranger.alltube.daten.Startthema
import de.ranger.alltube.daten.umschalten
import de.ranger.alltube.quelle.Kanal

/** Beim neuen Thema: Suche oder Kanäle. */
@Composable
fun Themenart(kanaele: Boolean, s: Steuerung) = Chipreihe(listOf(false, true), kanaele, { stringResource(if (it) R.string.kanaele else R.string.suche) }) { s.blatt = if (it) Blatt.Gruppe() else Blatt.Thema() }

/** Name und Kanäle eines Themas; ein eigenes Blatt, weil Hunderte Abos eine Liste brauchen, die nur Sichtbares aufbaut. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gruppenblatt(b: Blatt.Gruppe, s: Steuerung, zu: () -> Unit) = ModalBottomSheet(zu, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    var g by remember(b) { mutableStateOf(b.alt ?: Startthema.Gruppe("", listOfNotNull(b.kanal))) }
    var suche by remember(b) { mutableStateOf("") }
    LaunchedEffect(s.angemeldet) { s.aboKanaeleLaden() }
    val abos = s.aboKanaele
    // Gewähltes steht beim Öffnen oben und springt beim Antippen nicht
    val alle = remember(b, abos) {
        val vorn = g.kanaele
        vorn + (s.einstellungen.lieblinge + abos.orEmpty()).distinctBy { it.id }.filter { k -> vorn.none { it.id == k.id } }.sortedBy { it.name.lowercase() }
    }
    val feld = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)
    Text(stringResource(if (b.alt == null) R.string.thema_neu else R.string.thema_bearbeiten), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
    if (b.alt == null && b.kanal == null) Column(Modifier.padding(horizontal = 12.dp)) { Themenart(true, s) }
    OutlinedTextField(g.name, { g = g.copy(name = it) }, feld, label = { Text(stringResource(R.string.name)) }, singleLine = true)
    Row(Modifier.padding(horizontal = 24.dp, vertical = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(stringResource(R.string.kanaele_gewaehlt, g.kanaele.size), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button({ zu(); s.themaAnlegen(g.copy(name = g.name.trim()), b.alt) }, enabled = g.name.isNotBlank() && g.kanaele.isNotEmpty()) { Text(stringResource(R.string.speichern)) }
    }
    OutlinedTextField(suche, { suche = it }, feld, placeholder = { Text(stringResource(R.string.kanal_suchen)) }, leadingIcon = { Symbolbild(Symbol.SUCHE, null) }, singleLine = true)
    if (alle.isEmpty()) return@ModalBottomSheet if (s.angemeldet == true && abos == null) Laedt(Modifier.fillMaxWidth().padding(24.dp)) else Erklaerung(stringResource(R.string.kanaele_keine))
    LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(bottom = 24.dp)) {
        items(alle.filter { it.name.contains(suche.trim(), true) }, key = { it.id }) { k ->
            Haken(k.name, g.kanaele.any { it.id == k.id }, k) { g = g.umschalten(k) }
        }
    }
}

/** Von der Kanalseite aus: in welchen Themen steht der Kanal. */
@Composable
fun Zuthema(k: Kanal, s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.zu_thema), zu) {
    val e = s.einstellungen
    e.themen.filterIsInstance<Startthema.Gruppe>().forEach { g ->
        val drin = g.kanaele.any { it.id == k.id }
        // Der letzte Kanal bleibt: Ein leeres Thema zeigte nichts
        Haken(g.name, drin) { if (!drin || g.kanaele.size > 1) e.themen = e.themen.map { if (it == g) g.umschalten(k) else it } else s.hinweis(R.string.letzter_kanal) }
    }
    Zeile(Symbol.PLUS, stringResource(R.string.thema_neu)) { s.blatt = Blatt.Gruppe(kanal = k) }
}

@Composable
private fun Haken(text: String, an: Boolean, k: Kanal? = null, um: () -> Unit) =
    Row(Modifier.fillMaxWidth().toggleable(an, role = Role.Checkbox) { um() }.heightIn(min = 56.dp).padding(horizontal = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        if (k != null) Kanalbild(k, 36.dp)
        Text(text, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Checkbox(an, null)
    }
