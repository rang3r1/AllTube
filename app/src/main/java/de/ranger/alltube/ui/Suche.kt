package de.ranger.alltube.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.ranger.alltube.R
import de.ranger.alltube.daten.Ziel
import de.ranger.alltube.daten.json
import de.ranger.alltube.daten.zielAus
import de.ranger.alltube.quelle.Dauer
import de.ranger.alltube.quelle.Merkmal
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.linkAus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONObject

/** [ziel]: eine gemerkte oder geteilte Suche, die sofort läuft. */
@Composable
fun Suche(s: Steuerung, ziel: Ziel.Suchziel?) {
    var gespeichert by rememberSaveable { mutableStateOf(ziel?.json()?.toString()) }
    val aktiv = remember(gespeichert) { gespeichert?.let { zielAus(JSONObject(it)) as? Ziel.Suchziel } }
    var text by rememberSaveable { mutableStateOf(ziel?.text.orEmpty()) }
    // Fokus nur nach einem Tipp ins Feld: Sonst holt ihn Android beim Schließen eines Blatts zurück, samt Tastatur
    var tippt by rememberSaveable { mutableStateOf(ziel == null) }
    var filterblatt by remember { mutableStateOf(false) }
    val fokus = LocalFocusManager.current
    val feld = remember { FocusRequester() }
    fun suchen(t: String, f: Suchfilter = aktiv?.filter ?: Suchfilter()) {
        val sauber = t.trim()
        if (sauber.isEmpty()) return
        fokus.clearFocus()
        tippt = false
        text = sauber
        linkAus(sauber)?.let { return s.oeffnen(it) }
        s.einstellungen.gesucht(sauber)
        gespeichert = Ziel.Suchziel(sauber, f).json().toString()
    }
    LaunchedEffect(tippt) { if (tippt && !s.gross) feld.requestFocus() }
    BackHandler(tippt && aktiv != null) { fokus.clearFocus(); tippt = false; text = aktiv!!.text }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (s.stapel.size > 1) IconButton({ s.zurueck() }) { Symbolbild(Symbol.ZURUECK, stringResource(R.string.zurueck)) }
        Box(Modifier.weight(1f)) {
        TextField(
            text, { text = it }, Modifier.fillMaxWidth().focusRequester(feld).focusProperties { canFocus = tippt }, placeholder = { Text(stringResource(R.string.suchen_nach)) },
            leadingIcon = { Symbolbild(Symbol.SUCHE, null) },
            trailingIcon = { if (text.isNotEmpty()) IconButton({ text = ""; tippt = true }) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.leeren)) } },
            singleLine = true, shape = CircleShape, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { suchen(text) }),
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
        )
        if (!tippt) Box(Modifier.matchParentSize().padding(end = 48.dp).clip(CircleShape).clickable(onClickLabel = stringResource(R.string.suchen_nach)) { tippt = true })
        }
        IconButton({ filterblatt = true }) { Symbolbild(Symbol.FILTER, stringResource(R.string.filter)) }
    }
    if (tippt || aktiv == null) Vorschlaege(text, s) { suchen(it) }
    else {
        FilterZeile(aktiv, s) { suchen(aktiv.text, it) }
        Eintragsliste(s.liste("suche:$gespeichert") { s.quelle.suche(aktiv.text, aktiv.filter) }, s, stringResource(R.string.keine_treffer))
    }
    if (filterblatt) Filterblatt(aktiv?.filter ?: Suchfilter(), s, { filterblatt = false }) { f -> if (text.isBlank()) gespeichert = null else suchen(text, f) }
}

/** Gesetzte Filter, einzeln entfernbar, und „Suche merken“. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterZeile(z: Ziel.Suchziel, s: Steuerung, neu: (Suchfilter) -> Unit) = FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
    val e = s.einstellungen
    z.filter.einzeln().forEach { (wert, ohne) -> InputChip(true, { neu(ohne) }, { Text(stringResource(wert.text)) }, trailingIcon = { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.filter_weg)) }) }
    val an = z in e.angeheftet
    FilterChip(an, { if (an) e.loesen(z) else { e.anheften(z); s.hinweis(R.string.suche_gemerkt) } }, { Text(stringResource(R.string.suche_merken)) }, leadingIcon = { Symbolbild(Symbol.ANHEFTEN, null) })
    FilterChip(false, { s.blatt = Blatt.Thema(vorlage = z.text, filter = z.filter) }, { Text(stringResource(R.string.als_thema)) }, leadingIcon = { Symbolbild(Symbol.START, null) })
}

/** Beim Tippen YouTubes Vorschläge, davor gemerkte und letzte Suchen. */
@Composable
private fun Vorschlaege(text: String, s: Steuerung, suchen: (String) -> Unit) {
    val e = s.einstellungen
    val vorschlaege by produceState(emptyList<String>(), text) {
        if (text.isBlank()) { value = emptyList(); return@produceState }
        delay(200)
        try { value = s.quelle.suchvorschlaege(text) } catch (x: CancellationException) { throw x } catch (_: Exception) {}
    }
    LazyColumn(Modifier.fillMaxSize()) {
        if (text.isNotBlank()) items(vorschlaege) { Zeile(Symbol.SUCHE, it) { suchen(it) } }
        else {
            items(e.angeheftet.filterIsInstance<Ziel.Suchziel>()) { z -> Zeile(Symbol.ANHEFTEN, z.text, "${z.filter.einzeln().size}".takeIf { it != "0" }.orEmpty()) { s.gehe(z) } }
            if (e.letzteSuchen.isEmpty()) item { Text(stringResource(R.string.suche_leer), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else {
                item { Abschnittstitel(stringResource(R.string.letzte_suchen)) { TextButton({ e.letzteSuchen = emptyList() }) { Text(stringResource(R.string.loeschen)) } } }
                items(e.letzteSuchen) { Zeile(Symbol.VERLAUF, it) { suchen(it) } }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Filterblatt(anfang: Suchfilter, s: Steuerung, zu: () -> Unit, anwenden: (Suchfilter) -> Unit) = ModalBottomSheet(zu, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    var f by remember { mutableStateOf(anfang) }
    val e = s.einstellungen
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp), Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.filter), style = MaterialTheme.typography.titleLarge)
        Gruppe(R.string.sortieren, SORTIERUNGEN, { it == f.sortierung }) { f = f.copy(sortierung = it) }
        Gruppe(R.string.art, ARTEN, { it == f.art }) { f = f.copy(art = it.takeIf { x -> x != f.art }) }
        Gruppe(R.string.hochgeladen, ZEITRAEUME, { it == f.zeitraum }) { f = f.copy(zeitraum = it.takeIf { x -> x != f.zeitraum }) }
        Gruppe(R.string.laenge, Dauer.entries, { it == f.dauer }) { f = f.copy(dauer = it.takeIf { x -> x != f.dauer }) }
        Gruppe(R.string.merkmale, Merkmal.entries, { it in f.merkmale }) { f = f.copy(merkmale = if (it in f.merkmale) f.merkmale - it else f.merkmale + it) }
        Schalter(stringResource(R.string.shorts_aus), stringResource(R.string.gilt_ueberall), e.shortsAus) { e.shortsAus = it }
        Schalter(stringResource(R.string.gesehen_aus), stringResource(R.string.gilt_ueberall), e.gesehenAus) { e.gesehenAus = it }
        Row(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
            Button({ zu(); anwenden(f) }, Modifier.weight(1f)) { Text(stringResource(R.string.anwenden)) }
            TextButton({ f = Suchfilter() }) { Text(stringResource(R.string.zuruecksetzen)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T : Enum<T>> Gruppe(titel: Int, werte: List<T>, an: (T) -> Boolean, wahl: (T) -> Unit) = Column {
    Text(stringResource(titel), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { werte.forEach { FilterChip(an(it), { wahl(it) }, { Text(stringResource(it.text)) }) } }
}
