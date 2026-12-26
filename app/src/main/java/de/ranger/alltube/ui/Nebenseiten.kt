package de.ranger.alltube.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ranger.alltube.R
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Konto
import de.ranger.alltube.wiedergabe.Versuch
import kotlinx.coroutines.CancellationException
import java.text.DateFormat
import java.util.Date

private fun Context.kopieren(text: String) = getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("AllTube", text))

@Composable
fun Kontoseite(s: Steuerung) {
    val context = LocalContext.current
    var konten by remember { mutableStateOf<List<Konto>>(emptyList()) }
    var runde by remember { mutableIntStateOf(0) }
    var laeuft by remember { mutableStateOf(false) }
    var schritt by remember { mutableStateOf<String?>(null) }
    var fehler by remember { mutableStateOf(false) }
    var weg by remember { mutableStateOf<Konto?>(null) }
    val gewechselt = { s.kontoGewechselt(); runde++; Unit }
    LaunchedEffect(runde) { konten = try { s.quelle.konten() } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() } }
    LaunchedEffect(laeuft) {
        if (!laeuft) return@LaunchedEffect
        fehler = false
        try {
            s.quelle.anmelden().collect { schritt = it }
            fehler = !s.quelle.angemeldet()
            gewechselt()
        } catch (e: CancellationException) { throw e } catch (e: Exception) { fehler = true }
        schritt = null
        laeuft = false
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.hilfe_konto), color = MaterialTheme.colorScheme.onSurfaceVariant)
        konten.forEach { k ->
            Row(Modifier.fillMaxWidth().clickable(!k.aktiv) { s.tun(danach = gewechselt) { s.quelle.kontoWaehlen(k.id) } }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Kanalbild(Kanal("", k.name, k.bildUrl), 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(k.name, style = MaterialTheme.typography.titleMedium)
                    if (k.aktiv) Text(stringResource(R.string.konto_aktiv), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                }
                IconButton({ weg = k }) { Symbolbild(Symbol.LOESCHEN, stringResource(R.string.konto_abmelden, k.name)) }
            }
        }
        if (laeuft) {
            val (adresse, code) = schritt?.takeIf { ' ' in it }?.let { it.substringBefore(' ') to it.substringAfter(' ') } ?: return@Column Laedt(Modifier.padding(24.dp))
            Text(stringResource(R.string.konto_schritt))
            Text(adresse, color = MaterialTheme.colorScheme.primary)
            Text(code, style = MaterialTheme.typography.displaySmall)
            Button({ context.kopieren(code); context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse))) }) { Text(stringResource(R.string.code_kopieren)) }
        } else {
            if (fehler) Text(stringResource(R.string.konto_fehler), color = MaterialTheme.colorScheme.error)
            Button({ laeuft = true }) { Text(stringResource(if (konten.isEmpty()) R.string.anmelden else R.string.konto_weiteres)) }
        }
    }
    weg?.let { k -> Rueckfrage(stringResource(R.string.konto_abmelden, k.name), stringResource(R.string.konto_abmelden_text), stringResource(R.string.abmelden), { weg = null }) { s.tun(danach = gewechselt) { s.quelle.kontoEntfernen(k.id) } } }
}

private val HILFEN = listOf(
    Triple(Symbol.SPIELEN, R.string.hilfe_player_titel, R.string.hilfe_player),
    Triple(Symbol.WEITER, R.string.kapitel, R.string.hilfe_kapitel),
    Triple(Symbol.LISTE, R.string.themen_anpassen, R.string.hilfe_themen),
    Triple(Symbol.STERN, R.string.lieblinge, R.string.hilfe_lieblinge),
    Triple(Symbol.GLOCKE, R.string.benachrichtigungen, R.string.hilfe_meldungen),
    Triple(Symbol.SPRACHE, R.string.sprache, R.string.hilfe_sprache),
    Triple(Symbol.FERNSEHER, R.string.fernseher, R.string.hilfe_fernseher),
    Triple(Symbol.FILTER, R.string.sponsorblock, R.string.hilfe_sponsorblock),
)

@Composable
fun Hilfe(s: Steuerung) = LazyColumn(Modifier.fillMaxSize()) {
    item { Zeile(Symbol.DIAGNOSE, stringResource(R.string.diagnose)) { s.gehe(Seite.DIAGNOSE) } }
    item { Hilfetext(null, R.string.hilfe_leiste_titel, R.string.hilfe_leiste) }
    items(HILFEN) { (symbol, titel, text) -> Hilfetext(symbol, titel, text) }
    items(Seite.entries) { Hilfetext(it.icon, it.titel, it.hilfe) }
}

@Composable
private fun Hilfetext(symbol: Symbol?, titel: Int, text: Int) = Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), Arrangement.spacedBy(16.dp)) {
    Symbolbild(symbol ?: Symbol.MEHR, null)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(titel), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Versuch.text() = "${DateFormat.getTimeInstance().format(Date(zeit))}  $weg  $videoId\n$ergebnis"

@Composable
fun Diagnose(s: Steuerung) {
    val context = LocalContext.current
    val versuche = remember { s.wegwahl.versuche }
    if (versuche.isEmpty()) return Hinweis(stringResource(R.string.diagnose_leer))
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Button({ context.kopieren(versuche.joinToString("\n") { it.text() }) }) { Text(stringResource(R.string.kopieren)) } }
        items(versuche) { Text(it.text(), style = MaterialTheme.typography.bodySmall) }
    }
}

/** Einmal beim ersten Start: was die App anders macht und wo es steht. */
@Composable
fun Begruessung(s: Steuerung) {
    if (s.einstellungen.begruesst) return
    val zu = { s.einstellungen.begruesst = true }
    AlertDialog(zu, { if (s.angemeldet == true) Button(zu) { Text(stringResource(R.string.fertig)) } else Button({ zu(); s.gehe(Seite.KONTO) }) { Text(stringResource(R.string.anmelden)) } },
        dismissButton = { if (s.angemeldet != true) TextButton(zu) { Text(stringResource(R.string.ohne_konto)) } },
        title = { Text(stringResource(R.string.willkommen)) }, text = { Text(stringResource(R.string.willkommen_text)) })
}
