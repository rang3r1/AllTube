package de.ranger.alltube.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ranger.alltube.R
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.youtube.YtZugang
import de.ranger.alltube.wiedergabe.Versuch
import kotlinx.coroutines.CancellationException
import java.text.DateFormat
import java.util.Date

private fun Context.kopieren(text: String) = getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("AllTube", text))

@Composable
fun Konto(s: Steuerung) {
    val context = LocalContext.current
    var angemeldet by remember { mutableStateOf<Boolean?>(null) }
    var laeuft by remember { mutableStateOf(false) }
    var schritt by remember { mutableStateOf<String?>(null) }
    var fehler by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { angemeldet = s.quelle.angemeldet() }
    LaunchedEffect(laeuft) {
        if (!laeuft) return@LaunchedEffect
        fehler = false
        try {
            YtZugang.anmelden().collect { schritt = it }
            angemeldet = s.quelle.angemeldet()
            fehler = angemeldet != true
            if (angemeldet == true) s.listen.remove(Bereich.FUER_DICH)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { fehler = true }
        schritt = null
        laeuft = false
    }
    Column(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.hilfe_konto), color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            angemeldet == null -> {}
            angemeldet == true -> Text(stringResource(R.string.konto_an), style = MaterialTheme.typography.titleMedium)
            laeuft -> {
                val (adresse, code) = schritt?.takeIf { ' ' in it }?.let { it.substringBefore(' ') to it.substringAfter(' ') } ?: return@Column Laedt(Modifier.padding(24.dp))
                Text(stringResource(R.string.konto_schritt))
                Text(adresse, color = MaterialTheme.colorScheme.primary)
                Text(code, style = MaterialTheme.typography.displaySmall)
                Button({ context.kopieren(code); context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse))) }) { Text(stringResource(R.string.code_kopieren)) }
            }
            else -> {
                Text(stringResource(if (fehler) R.string.konto_fehler else R.string.konto_aus), style = MaterialTheme.typography.titleMedium)
                Button({ laeuft = true }) { Text(stringResource(R.string.anmelden)) }
            }
        }
    }
}

@Composable
fun Hilfe() = LazyColumn(Modifier.fillMaxSize()) {
    item { Hilfetext(null, R.string.hilfe_leiste_titel, R.string.hilfe_leiste) }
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
