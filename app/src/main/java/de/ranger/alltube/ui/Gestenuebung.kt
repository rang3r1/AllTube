package de.ranger.alltube.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.ranger.alltube.R
import de.ranger.alltube.daten.Geste
import kotlinx.coroutines.delay
import kotlin.math.abs

/** Übungsbild: dieselben Gesten wie im [Spielfeld], ohne dass ein Video läuft. */
@Composable
fun Gestenuebung(s: Steuerung) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val e = s.einstellungen
    val sprung = e.sprung
    val offen = Geste.entries.firstOrNull { it !in e.geuebt }
    var anzeige by remember { mutableStateOf<String?>(null) }
    var skala by remember { mutableFloatStateOf(1f) }
    val gezeigt by animateFloatAsState(skala, label = "Bild")
    val schnell = stringResource(R.string.doppelt_schnell)
    val vollbild = stringResource(R.string.vollbild)
    val klein = stringResource(R.string.verkleinert)
    val abgebrochen = stringResource(R.string.spulen_abgebrochen)
    val geschafft = { g: Geste -> if (g !in e.geuebt) e.geuebt += g }
    LaunchedEffect(anzeige) { if (anzeige != null && anzeige != schnell) { delay(1_200); anzeige = null; skala = 1f } }

    Text(
        stringResource(offen?.aufforderung ?: R.string.gesten_fertig),
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
    )
    val beschreibung = stringResource(R.string.uebungsbild)
    Box(Modifier.widthIn(max = 560.dp).fillMaxWidth().aspectRatio(16f / 9), Alignment.Center) {
        Box(
            Modifier.fillMaxSize().scale(gezeigt).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primary).semantics { contentDescription = beschreibung }
                .pointerInput(sprung) {
                    var gedrueckt = false
                    detectTapGestures(
                        onPress = { tryAwaitRelease(); if (gedrueckt) { gedrueckt = false; anzeige = null; geschafft(Geste.HALTEN) } },
                        onLongPress = { gedrueckt = true; anzeige = schnell },
                        onDoubleTap = { anzeige = if (it.x > size.width / 2) "+$sprung s" else "−$sprung s"; geschafft(Geste.DOPPELT) },
                    )
                }
                .pointerInput(Unit) {
                    var weg = 0f
                    detectVerticalDragGestures(onDragStart = { weg = 0f }, onDragEnd = {
                        if (abs(weg) > size.height / 4) { val hoch = weg < 0; skala = if (hoch) 1.06f else .5f; anzeige = if (hoch) vollbild else klein; geschafft(if (hoch) Geste.HOCH else Geste.RUNTER) }
                    }) { c, d -> c.consume(); weg += d }
                },
            Alignment.Center,
        ) { Icon(Symbol.SPIELEN.bild, null, Modifier.size(56.dp), MaterialTheme.colorScheme.onPrimary.copy(alpha = if (anzeige == null) .6f else 0f)) }
        anzeige?.let { Text(it, Modifier.clip(CircleShape).background(Color.Black.copy(alpha = .6f)).padding(horizontal = 16.dp, vertical = 8.dp), Color.White, style = MaterialTheme.typography.titleMedium) }
    }

    var stelle by remember { mutableFloatStateOf(.4f) }
    var start by remember { mutableStateOf<Float?>(null) }
    var weit by remember { mutableStateOf(false) }
    Slider(stelle, { v -> val von = start ?: stelle.also { start = it }; if (abs(v - von) > .12f) weit = true; stelle = v }, Modifier.widthIn(max = 560.dp), onValueChangeFinished = {
        start?.let { if (weit && abs(stelle - it) < .04f) { stelle = it; anzeige = abgebrochen; geschafft(Geste.SPULEN) } }
        start = null; weit = false
    })

    Geste.entries.forEach { g ->
        val da = g in e.geuebt
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(if (da) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant), Alignment.Center) {
                if (da) Icon(Symbol.HAKEN.bild, stringResource(R.string.geschafft), Modifier.size(16.dp), MaterialTheme.colorScheme.onPrimary)
            }
            Text(stringResource(g.wirkung), Modifier.weight(1f), color = if (g == offen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (e.geuebt.isNotEmpty()) TextButton({ e.geuebt = emptyList() }) { Text(stringResource(R.string.von_vorn)) }
}

private val Geste.aufforderung get() = when (this) {
    Geste.DOPPELT -> R.string.ueb_doppelt; Geste.HALTEN -> R.string.ueb_halten; Geste.HOCH -> R.string.ueb_hoch; Geste.RUNTER -> R.string.ueb_runter; Geste.SPULEN -> R.string.ueb_spulen
}
private val Geste.wirkung get() = when (this) {
    Geste.DOPPELT -> R.string.wirkt_doppelt; Geste.HALTEN -> R.string.wirkt_halten; Geste.HOCH -> R.string.wirkt_hoch; Geste.RUNTER -> R.string.wirkt_runter; Geste.SPULEN -> R.string.wirkt_spulen
}
