package de.ranger.alltube.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import de.ranger.alltube.R
import de.ranger.alltube.fernseher.TvStand
import de.ranger.alltube.quelle.Kapitel
import de.ranger.alltube.wiedergabe.Bildtafel
import de.ranger.alltube.wiedergabe.Wiedergabe
import kotlinx.coroutines.delay
import kotlin.math.abs

/** Index des Kapitels an der Stelle [ms], -1 davor. */
fun List<Kapitel>.bei(ms: Long) = indexOfLast { it.abMs <= ms }

/** 0, solange die Dauer des Videos unbekannt ist. */
fun List<Kapitel>.laenge(i: Int, dauerMs: Long) = ((getOrNull(i + 1)?.abMs ?: dauerMs) - this[i].abMs).coerceAtLeast(0)

private fun List<Kapitel>.anteil(i: Int, l: Lauf) = laenge(i, l.dauerMs).let { if (it > 0) ((l.ms - this[i].abMs).toFloat() / it).coerceIn(0f, 1f) else 0f }

/** Erkennt beim Spulen, dass der Finger zur Ausgangsstelle zurückgekehrt ist; alle Werte sind Anteile der Zeitleiste. */
class Spulgriff(private val start: Float, private val naehe: Float) {
    private var weg = false

    /** Wahr, wenn Loslassen hier abbricht. */
    fun zieht(x: Float): Boolean {
        val nah = abs(x - start) <= naehe
        if (!nah) weg = true
        return weg && nah
    }
}

/** Stelle auf dem Fernseher oder hier. */
@Composable
fun laufVon(tv: TvStand?, s: Steuerung): Lauf {
    if (tv == null) return lauf(s.spieler.player)
    val ms by produceState(tv.positionMs, tv) { while (true) { value = tv.stelle(SystemClock.elapsedRealtime()); delay(500) } }
    return Lauf(ms, tv.dauerMs, 0, tv.spielt)
}

@Composable
private fun bildtafel(w: Wiedergabe?, dauerMs: Long) = remember(w?.antwort, dauerMs) { if (dauerMs > 0) Bildtafel.aus(w?.antwort?.bildtafel, dauerMs) else null }

/** Eigenes Bild des Kapitels, sonst das aus der Zeitleiste. Mit [anteil] ist es das laufende: Rand und Fortschritt. */
@Composable
private fun Kapitelbild(k: Kapitel, tafel: Bildtafel?, breite: Dp, anteil: Float?) {
    val form = RoundedCornerShape(8.dp)
    val farbe = MaterialTheme.colorScheme.primary
    Box(
        Modifier.width(breite).aspectRatio(16f / 9).clip(form).background(MaterialTheme.colorScheme.surfaceVariant).then(if (anteil != null) Modifier.border(3.dp, farbe, form) else Modifier),
        Alignment.Center,
    ) {
        if (k.bildUrl != null) AsyncImage(k.bildUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else tafel?.bei(k.abMs)?.let { Kachelbild(it, breite) }
        if (anteil != null) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(5.dp).background(Color.White.copy(alpha = .6f))) {
            Box(Modifier.fillMaxWidth(anteil).height(5.dp).background(farbe))
        }
    }
}

@Composable
fun Kapitelreihe(kapitel: List<Kapitel>, w: Wiedergabe?, tv: TvStand?, s: Steuerung, alle: () -> Unit) = Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
    val l = laufVon(tv, s)
    val jetzt = kapitel.bei(l.ms)
    val tafel = bildtafel(w, l.dauerMs)
    val stand = rememberLazyListState((jetzt - 1).coerceAtLeast(0))
    // Wandert mit, reißt aber niemandem die Reihe aus der Hand
    LaunchedEffect(jetzt) { if (jetzt >= 0 && !stand.isScrollInProgress) stand.animateScrollToItem((jetzt - 1).coerceAtLeast(0)) }
    Row(Modifier.fillMaxWidth().padding(start = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(stringResource(R.string.kapitel), style = MaterialTheme.typography.titleSmall)
        Text(if (jetzt >= 0) stringResource(R.string.von_anzahl, jetzt + 1, kapitel.size) else "", Modifier.weight(1f), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        TextButton(alle) { Text(stringResource(R.string.alle_anzeigen)) }
    }
    LazyRow(state = stand, contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(kapitel) { i, k ->
            val an = i == jetzt
            Column(Modifier.width(128.dp).selectable(an) { s.springen(k.abMs) }, Arrangement.spacedBy(4.dp)) {
                Box {
                    Kapitelbild(k, tafel, 128.dp, if (an) kapitel.anteil(i, l) else null)
                    Text(
                        dauer(k.abMs), Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 8.dp).background(Color.Black.copy(alpha = .75f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp),
                        Color.White, style = MaterialTheme.typography.labelMedium,
                    )
                }
                Text(
                    k.titel, color = if (an) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontWeight = if (an) FontWeight.SemiBold else null,
                    style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Alle Kapitel untereinander; bleibt nach dem Sprung offen. */
@Composable
fun Kapitelliste(kapitel: List<Kapitel>, w: Wiedergabe?, tv: TvStand?, s: Steuerung, bild: Dp) {
    val l = laufVon(tv, s)
    val jetzt = kapitel.bei(l.ms)
    val tafel = bildtafel(w, l.dauerMs)
    LazyColumn(Modifier.fillMaxSize(), rememberLazyListState((jetzt - 1).coerceAtLeast(0))) {
        itemsIndexed(kapitel) { i, k ->
            val an = i == jetzt
            val farbe = if (an) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            val grau = if (an) farbe else MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                Modifier.fillMaxWidth().background(if (an) MaterialTheme.colorScheme.primaryContainer else Color.Transparent).selectable(an) { s.springen(k.abMs) }.padding(horizontal = 12.dp, vertical = 6.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                Kapitelbild(k, tafel, bild, if (an) kapitel.anteil(i, l) else null)
                Column(Modifier.weight(1f)) {
                    Text(k.titel, color = farbe, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(dauer(k.abMs), color = grau, style = MaterialTheme.typography.bodySmall)
                        kapitel.laenge(i, l.dauerMs).takeIf { it > 0 }?.let { Text(stringResource(R.string.laenge_min, dauer(it)), color = grau, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}
