package de.ranger.alltube.ui

import androidx.annotation.StringRes
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ranger.alltube.R
import de.ranger.alltube.offline.Ladefehler
import de.ranger.alltube.offline.Ladestand
import de.ranger.alltube.offline.OfflineVideo
import de.ranger.alltube.offline.Stufe
import de.ranger.alltube.offline.dateien
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.wiedergabe.Grund
import de.ranger.alltube.wiedergabe.NichtSpielbar

@Composable
fun groesse(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

/** Qualität und Stand in einer Zeile, etwa „720p, 120 MB“. */
@Composable
fun OfflineVideo.standText(): String = "${stringResource(stufe.text)}, " + when (stand) {
    Ladestand.WARTET -> stringResource(R.string.offline_wartet)
    Ladestand.LAEDT -> stringResource(R.string.prozent, (anteil * 100).toInt())
    Ladestand.FERTIG -> groesse(gesamt)
    Ladestand.FEHLER -> stringResource(when (fehler) {
        Ladefehler.PLATZ -> R.string.ladefehler_platz
        Ladefehler.GESPERRT -> R.string.ladefehler_gesperrt
        else -> R.string.ladefehler_netz
    })
}

private sealed interface Angebot {
    data object Laedt : Angebot
    class Gesperrt(@StringRes val text: Int) : Angebot
    class Da(val groessen: Map<Stufe, Long>) : Angebot
}

/** Speichern, Qualität wechseln und löschen an einem Ort. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineBlatt(video: Video, s: Steuerung, zu: () -> Unit) {
    val alle by s.offline.videos.collectAsStateWithLifecycle()
    val da = alle[video.id]
    val auswahl by produceState<Angebot>(Angebot.Laedt, video.id) {
        value = try {
            val a = s.wegwahl.finden(video.id, nurDirekt = true).antwort
            // Hat das Video weniger Auflösung, zeigen mehrere Stufen dasselbe: nur die unterste behalten
            val g = Stufe.entries.mapNotNull { st -> a.dateien(st)?.let { st to it } }.reversed().distinctBy { (_, f) -> f.map { it.itag } }.reversed()
            if (g.isEmpty()) Angebot.Gesperrt(R.string.offline_nicht_moeglich) else Angebot.Da(g.associate { (st, f) -> st to f.sumOf { it.bytes } })
        } catch (e: NichtSpielbar) { Angebot.Gesperrt(if (e.grund == Grund.VIDEO) R.string.offline_nicht_moeglich else e.grund.text) }
    }
    ModalBottomSheet(zu) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            Text(video.titel, Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (da != null) {
                Text(da.standText(), Modifier.padding(horizontal = 24.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (da.stand == Ladestand.FEHLER) Zeile(Symbol.ERNEUT, stringResource(R.string.erneut)) { s.speichern(video, da.stufe); zu() }
                val laeuft = da.stand == Ladestand.LAEDT || da.stand == Ladestand.WARTET
                Zeile(Symbol.LOESCHEN, stringResource(if (laeuft) R.string.laden_abbrechen else R.string.offline_loeschen)) { if (laeuft) s.ladenAbbrechen(da) else s.loeschen(video); zu() }
                Text(stringResource(R.string.andere_qualitaet), Modifier.padding(start = 24.dp, top = 12.dp), style = MaterialTheme.typography.titleSmall)
            } else Text(stringResource(R.string.offline_speichern), Modifier.padding(horizontal = 24.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (val a = auswahl) {
                Angebot.Laedt -> Text(stringResource(R.string.groessen_laden), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                is Angebot.Gesperrt -> Text(stringResource(a.text), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                is Angebot.Da -> a.groessen.forEach { (stufe, bytes) ->
                    val aktiv = da?.stufe == stufe
                    Zeile(if (aktiv) Symbol.HAKEN else if (stufe == Stufe.TON) Symbol.TON else Symbol.OFFLINE, stringResource(stufe.text), if (bytes > 0) groesse(bytes) else "", !aktiv) {
                        s.speichern(video, stufe); zu()
                    }
                }
            }
        }
    }
}

@Composable
fun Zeile(symbol: Symbol, text: String, rechts: String = "", aktiv: Boolean = true, klick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(aktiv, onClick = klick).heightIn(min = 52.dp).padding(horizontal = 24.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
        Symbolbild(symbol, null)
        Text(text, Modifier.weight(1f))
        Text(rechts, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

@Composable
fun OfflineSeite(s: Steuerung) {
    val alle by s.offline.videos.collectAsStateWithLifecycle()
    if (alle.isEmpty()) return Hinweis(stringResource(R.string.offline_leer))
    val videos = alle.values.sortedByDescending { it.hinzu }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            val belegt = alle.values.sumOf { it.geladen }
            Text(stringResource(R.string.belegt, groesse(belegt), groesse(LocalContext.current.filesDir.usableSpace)), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(videos, key = { it.video.id }) { o -> Videokarte(o.video, s, zeile = true, zusatz = o.standText()) { s.spielen(o.video, videos.filter { it.fertigeStufe != null || it === o }.map { it.video }) } }
    }
}
