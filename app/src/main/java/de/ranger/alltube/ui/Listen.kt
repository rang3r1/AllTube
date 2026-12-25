package de.ranger.alltube.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import de.ranger.alltube.R
import de.ranger.alltube.offline.Ladestand
import de.ranger.alltube.quelle.Video

/** Schwarz halbdurchsichtig mit Weiß darauf bleibt auf jedem Vorschaubild lesbar. */
@Composable
fun Bildmarke(modifier: Modifier = Modifier, farbe: Color = Color.Black.copy(alpha = .75f), inhalt: @Composable () -> Unit) =
    Box(modifier.padding(6.dp).background(farbe, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp)) { inhalt() }

@Composable
fun Vorschau(video: Video, s: Steuerung, modifier: Modifier = Modifier) {
    val gespeichert by s.offline.videos.collectAsStateWithLifecycle()
    val o = gespeichert[video.id]
    Box(modifier.aspectRatio(16f / 9).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        AsyncImage(remember(video.id, o?.stand) { s.offline.vorschau(video.id) ?: video.bildUrl }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        when (o?.stand) {
            Ladestand.FERTIG -> Bildmarke(Modifier.align(Alignment.BottomStart), MaterialTheme.colorScheme.primary) {
                androidx.compose.material3.Icon(Symbol.HAKEN.bild, stringResource(R.string.offline_gespeichert), Modifier.size(14.dp), MaterialTheme.colorScheme.onPrimary)
            }
            Ladestand.LAEDT -> Bildmarke(Modifier.align(Alignment.BottomStart)) {
                Text(stringResource(R.string.prozent, (o.anteil * 100).toInt()), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
            else -> {}
        }
        if (video.live) Bildmarke(Modifier.align(Alignment.BottomEnd), Color(0xFFC4001A)) {
            Text(stringResource(R.string.live), color = Color.White, style = MaterialTheme.typography.labelSmall)
        } else if (video.dauerMs > 0) Bildmarke(Modifier.align(Alignment.BottomEnd)) {
            Text(dauer(video.dauerMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Drei-Punkte-Menü eines Videos; dasselbe wie bei langem Tippen auf die Karte. */
@Composable
private fun Aktionsmenue(video: Video, s: Steuerung, offen: Boolean, setzen: (Boolean) -> Unit) = Box {
    IconButton({ setzen(true) }) { Symbolbild(Symbol.MENU, stringResource(R.string.aktionen, video.titel), Modifier.size(20.dp)) }
    val gespeichert by s.offline.videos.collectAsStateWithLifecycle()
    DropdownMenu(offen, { setzen(false) }) {
        if (!video.live) {
            val da = video.id in gespeichert
            DropdownMenuItem(
                { Text(stringResource(if (da) R.string.offline_verwalten else R.string.offline_speichern)) },
                { setzen(false); s.offlineBlatt(video) }, leadingIcon = { Symbolbild(Symbol.OFFLINE, null) },
            )
        }
        DropdownMenuItem({ Text(stringResource(R.string.teilen)) }, { setzen(false); s.teilen(video) }, leadingIcon = { Symbolbild(Symbol.TEILEN, null) })
    }
}

/** [zeile]: Bild links statt oben, für dichte Listen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Videokarte(video: Video, s: Steuerung, zeile: Boolean = false, zusatz: String = video.zusatz) {
    var menue by remember { mutableStateOf(false) }
    val klick = Modifier.fillMaxWidth().combinedClickable(onLongClick = { menue = true }) { s.oeffnen(video) }
    if (zeile) Row(klick.padding(start = 12.dp, top = 6.dp, bottom = 6.dp), Arrangement.spacedBy(12.dp)) {
        Vorschau(video, s, Modifier.width(160.dp))
        Texte(video, zusatz, Modifier.weight(1f), 3)
        Aktionsmenue(video, s, menue) { menue = it }
    } else Column(klick.padding(bottom = 12.dp)) {
        Vorschau(video, s, Modifier.padding(horizontal = 12.dp).fillMaxWidth())
        Row(Modifier.padding(start = 12.dp, top = 8.dp)) {
            Texte(video, zusatz, Modifier.weight(1f), 2)
            Aktionsmenue(video, s, menue) { menue = it }
        }
    }
}

@Composable
private fun Texte(video: Video, zusatz: String, modifier: Modifier, zeilen: Int) = Column(modifier, Arrangement.spacedBy(3.dp)) {
    Text(video.titel, style = MaterialTheme.typography.titleSmall, maxLines = zeilen, overflow = TextOverflow.Ellipsis)
    if (zusatz.isNotEmpty()) Text(zusatz, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** Auf breiten Bildschirmen mehrere Spalten. */
@Composable
fun Videoliste(videos: List<Video>, s: Steuerung) = LazyVerticalGrid(GridCells.Adaptive(320.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
    items(videos, key = { it.id }) { Videokarte(it, s) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Laedt(modifier: Modifier = Modifier.fillMaxSize()) = Box(modifier, Alignment.Center) { LoadingIndicator(Modifier.size(56.dp)) }

/** Leere oder gescheiterte Seite: was ist, und was man tun kann. */
@Composable
fun Hinweis(text: String, knopf: String? = null, aktion: () -> Unit = {}) =
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (knopf != null) Button(aktion) { Text(knopf) }
    }
