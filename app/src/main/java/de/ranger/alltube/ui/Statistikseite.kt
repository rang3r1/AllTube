package de.ranger.alltube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.ranger.alltube.R
import de.ranger.alltube.daten.Kanalplatz
import de.ranger.alltube.daten.Sehstueck
import de.ranger.alltube.daten.Spanne
import de.ranger.alltube.daten.statistik
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** „6 Std. 40 Min.“; ab hundert Stunden ohne Minuten. */
@Composable
private fun zeit(ms: Long): String {
    val min = ms / 60_000
    return when {
        min < 1 -> stringResource(R.string.zeit_unter_minute)
        min < 60 -> stringResource(R.string.zeit_min, min)
        min % 60 == 0L || min >= 6_000 -> stringResource(R.string.zeit_std, min / 60)
        else -> stringResource(R.string.zeit_std_min, min / 60, min % 60)
    }
}

@Composable
private fun videozahl(n: Int) = pluralStringResource(R.plurals.videos_zahl, n, n)

@Composable
fun Statistikseite(s: Steuerung) {
    var spanne by rememberSaveable { mutableStateOf(Spanne.WOCHE) }
    var runde by remember { mutableIntStateOf(0) }
    var leeren by remember { mutableStateOf(false) }
    val alle by produceState<List<Sehstueck>?>(null, runde) {
        s.spieler.sehzeitSichern()
        value = withContext(Dispatchers.IO) { s.sehzeit.alle() }
    }
    Kopfzeile(stringResource(R.string.statistik), s) {
        if (!alle.isNullOrEmpty()) IconButton({ leeren = true }) { Symbolbild(Symbol.LOESCHEN, stringResource(R.string.statistik_leeren)) }
    }
    if (leeren) Rueckfrage(stringResource(R.string.statistik_leeren), stringResource(R.string.statistik_leeren_text), stringResource(R.string.statistik_leeren), { leeren = false }) { s.sehzeit.leeren(); runde++ }
    val da = alle ?: return Laedt()
    val zaehlt = s.einstellungen.verlaufFuehren
    if (da.isEmpty()) return if (zaehlt) Hinweis(stringResource(R.string.statistik_leer)) else Hinweis(stringResource(R.string.statistik_aus), stringResource(R.string.einstellungen)) { s.zurEinstellung(R.string.verlauf_fuehren) }
    val st = remember(da, spanne) { statistik(da, spanne, LocalDate.now()) }
    val gedaempft = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Chipreihe(Spanne.entries, spanne, { stringResource(it.text) }) { spanne = it } }
        if (!zaehlt) item { Text(stringResource(R.string.statistik_aus), Modifier.padding(12.dp), color = gedaempft) }
        item {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                Text(zeit(st.ms), style = MaterialTheme.typography.displaySmall)
                Text(stringResource(R.string.statistik_angesehen, videozahl(st.videos)), color = gedaempft)
            }
        }
        if (st.ms > 0) {
            item { Abschnittstitel(stringResource(R.string.statistik_wochentage)) }
            item(key = spanne) { Wochentage(st.wochentage) }
        }
        st.kanaele.firstOrNull()?.let { k ->
            item { Abschnittstitel(stringResource(R.string.statistik_lieblingskanal), Modifier.padding(top = 12.dp)) }
            item {
                Card({ s.kanal(k.kanal) }, Modifier.fillMaxWidth().padding(horizontal = 12.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)) {
                    Row(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                        Kanalbild(k.kanal, 64.dp)
                        Column {
                            Text(k.kanal.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(R.string.statistik_zeit_videos, zeit(k.ms), videozahl(k.videos)))
                        }
                    }
                }
            }
        }
        if (st.kanaele.size > 1) {
            item { Abschnittstitel(stringResource(R.string.statistik_kanaele), Modifier.padding(top = 12.dp)) }
            items(st.kanaele.drop(1).take(9), key = { it.kanal.id }) { Kanalbalken(it, st.kanaele.first().ms, s) }
        }
        if (st.laengste.isNotEmpty()) {
            item { Abschnittstitel(stringResource(R.string.statistik_laengste), Modifier.padding(top = 12.dp)) }
            items(st.laengste.take(5), key = { it.video.id }) { Videokarte(it.video, s, zeile = true, zusatz = listOfNotNull(it.video.kanal, zeit(it.ms)).joinToString(", ")) }
        }
        if (st.gespartMs > 0) {
            item { Abschnittstitel(stringResource(R.string.statistik_gespart), Modifier.padding(top = 12.dp)) }
            item {
                Column(Modifier.padding(horizontal = 12.dp)) {
                    Text(zeit(st.gespartMs), style = MaterialTheme.typography.titleLarge)
                    Text(pluralStringResource(R.plurals.abschnitte_uebersprungen, st.spruenge, st.spruenge), color = gedaempft)
                }
            }
        }
        item {
            val seit = remember(da) { LocalDate.ofEpochDay(da.minOf { it.tag }).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }
            Text(stringResource(R.string.statistik_fuss, seit), Modifier.padding(horizontal = 12.dp, vertical = 24.dp), color = gedaempft, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Der stärkste Tag ist beschriftet; ein Tipp zeigt einen anderen. */
@Composable
private fun Wochentage(ms: List<Long>) {
    val most = ms.max()
    var gewaehlt by remember(ms) { mutableIntStateOf(ms.indexOf(most)) }
    Column {
        Text(stringResource(R.string.statistik_tag, DayOfWeek.of(gewaehlt + 1).getDisplayName(TextStyle.FULL, Locale.getDefault()), zeit(ms[gewaehlt])), Modifier.padding(horizontal = 12.dp).clearAndSetSemantics {}, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
            ms.forEachIndexed { i, wert ->
                val tag = DayOfWeek.of(i + 1)
                val ansage = stringResource(R.string.statistik_tag, tag.getDisplayName(TextStyle.FULL, Locale.getDefault()), zeit(wert))
                val farbe = MaterialTheme.colorScheme.primary
                Column(Modifier.weight(1f).clickable { gewaehlt = i }.clearAndSetSemantics { contentDescription = ansage }, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                    Box(Modifier.height(112.dp).fillMaxWidth(), Alignment.BottomCenter) {
                        if (wert > 0) Box(Modifier.fillMaxWidth().fillMaxHeight((wert.toFloat() / most).coerceAtLeast(.03f)).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(if (i == gewaehlt) farbe else farbe.copy(alpha = .4f)))
                    }
                    Text(tag.getDisplayName(TextStyle.SHORT, Locale.getDefault()).removeSuffix("."), style = MaterialTheme.typography.labelMedium, maxLines = 1, color = if (i == gewaehlt) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Kanalbalken(k: Kanalplatz, most: Long, s: Steuerung) = Row(Modifier.fillMaxWidth().clickable { s.kanal(k.kanal) }.padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Kanalbild(k.kanal, 40.dp)
    Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(k.kanal.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(zeit(k.ms), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Box(Modifier.fillMaxWidth((k.ms.toFloat() / most).coerceIn(.01f, 1f)).height(6.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)))
    }
}
