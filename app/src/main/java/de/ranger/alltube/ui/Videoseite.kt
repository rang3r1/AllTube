package de.ranger.alltube.ui

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import de.ranger.alltube.R
import de.ranger.alltube.offline.Ladestand
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.wiedergabe.Grund
import de.ranger.alltube.wiedergabe.Wiedergabe
import kotlinx.coroutines.CancellationException

@OptIn(UnstableApi::class)
@Composable
fun Bildflaeche(player: Player, bedienung: Boolean, modifier: Modifier = Modifier, vollbild: ((Boolean) -> Unit)? = null) = AndroidView(
    factory = { c ->
        PlayerView(c).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            useController = bedienung
            setShowNextButton(false)
            setShowPreviousButton(false)
            setKeepContentOnPlayerReset(true)
            if (vollbild != null) setFullscreenButtonClickListener(vollbild)
        }
    },
    modifier = modifier, onRelease = { it.player = null }, update = { it.player = player },
)

/** Bildschirm bleibt an, solange etwas läuft. */
@Composable
fun BildschirmAn(player: Player) {
    val view = LocalView.current
    DisposableEffect(player) {
        val l = object : Player.Listener { override fun onIsPlayingChanged(isPlaying: Boolean) { view.keepScreenOn = isPlaying } }
        view.keepScreenOn = player.isPlaying
        player.addListener(l)
        onDispose { player.removeListener(l); view.keepScreenOn = false }
    }
}

/** Player samt Ladeanzeige und Fehler; im Querformat füllt er den Bildschirm. */
@Composable
fun Spielfeld(w: Wiedergabe, s: Steuerung, quer: Boolean, modifier: Modifier) = Box(modifier.background(Color.Black)) {
    val fehler = w.fehler
    if (fehler == null) {
        Bildflaeche(s.spieler.player, true, Modifier.fillMaxSize(), s::vollbild)
        if (w.laedt) Laedt()
    } else Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        val text = when (fehler.grund) {
            Grund.NETZ -> R.string.fehler_netz
            Grund.BOT -> R.string.fehler_bot
            Grund.ALTER -> R.string.fehler_alter
            Grund.VIDEO -> R.string.fehler_video
        }
        Text(stringResource(text), color = Color.White, textAlign = TextAlign.Center)
        if (fehler.grund == Grund.VIDEO && fehler.text != null) Text(fehler.text, color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ s.spieler.erneut() }) { Text(stringResource(R.string.erneut)) }
            if (fehler.grund == Grund.BOT || fehler.grund == Grund.ALTER) Button({ s.gehe(Seite.KONTO) }) { Text(stringResource(R.string.anmelden)) }
        }
    }
    if (!quer) IconButton({ s.gross = false }, Modifier.align(Alignment.TopStart)) {
        androidx.compose.material3.Icon(Symbol.ZUKLAPPEN.bild, stringResource(R.string.schliessen), tint = Color.White)
    }
}

@Composable
fun Videoseite(w: Wiedergabe, s: Steuerung, quer: Boolean) {
    if (quer) return Spielfeld(w, s, true, Modifier.fillMaxSize())
    val v = w.video
    val details by produceState<Details?>(null, v.id) {
        value = null
        value = try { s.quelle.details(v.id) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    var offen by rememberSaveable(v.id) { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) { Column {
        Box(Modifier.fillMaxWidth().background(Color.Black).statusBarsPadding()) { Spielfeld(w, s, false, Modifier.fillMaxWidth().aspectRatio(16f / 9)) }
        LazyColumn(Modifier.fillMaxSize()) {
            item { Kopf(w, details, offen) { offen = !offen } }
            item { Aktionen(w, s) }
            details?.let { d ->
                d.kanal?.let { item { Kanalzeile(it, d) } }
                if (d.beschreibung != null || d.kapitel.isNotEmpty()) item { Beschreibung(d, offen, { offen = !offen }, s) }
                if (d.vorschlaege.isNotEmpty()) item { Text(stringResource(R.string.als_naechstes), Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleMedium) }
                items(d.vorschlaege, key = { it.id }) { Videokarte(it, s, zeile = true) }
            }
        }
    } }
}

@Composable
private fun Kopf(w: Wiedergabe, d: Details?, offen: Boolean, klick: () -> Unit) =
    Column(Modifier.fillMaxWidth().clickable(onClick = klick).padding(12.dp), Arrangement.spacedBy(4.dp)) {
        Text(d?.titel ?: w.video.titel, style = MaterialTheme.typography.titleLarge, maxLines = if (offen) 10 else 2, overflow = TextOverflow.Ellipsis)
        val zahlen = listOfNotNull(d?.aufrufe, d?.datum, d?.likes?.let { stringResource(R.string.mag_ich, it) }).joinToString("  ")
        Text(zahlen.ifEmpty { w.video.zusatz }, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        if (w.vomHandy) Text(stringResource(R.string.vom_handy), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }

@Composable
private fun Kanalzeile(name: String, d: Details) = Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    AsyncImage(d.kanalBild, null, Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
    Column {
        Text(name, style = MaterialTheme.typography.titleSmall)
        d.abos?.let { Text(if (it.any(Char::isLetter) && ' ' in it) it else stringResource(R.string.abos, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Aktionen(w: Wiedergabe, s: Steuerung) = Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
    if (!w.video.live) OfflineKnopf(w, s)
    Aktion(stringResource(R.string.teilen), { s.teilen(w.video) }) { Symbolbild(Symbol.TEILEN, null, Modifier.size(20.dp)) }
}

/** Tippen speichert sofort in der zuletzt gewählten Qualität oder öffnet, was schon da ist; langes Tippen öffnet immer die Auswahl. */
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OfflineKnopf(w: Wiedergabe, s: Steuerung) {
    val alle by s.offline.videos.collectAsStateWithLifecycle()
    val o = alle[w.video.id]
    val text = when (o?.stand) {
        null, Ladestand.FERTIG -> stringResource(R.string.offline)
        Ladestand.LAEDT -> stringResource(R.string.prozent, (o.anteil * 100).toInt())
        Ladestand.WARTET -> stringResource(R.string.offline_wartet)
        Ladestand.FEHLER -> stringResource(R.string.erneut)
    }
    val klick = {
        when (o?.stand) {
            null -> s.speichern(w.video, s.einstellungen.stufe)
            Ladestand.FEHLER -> s.speichern(w.video, o.stufe)
            else -> s.offlineBlatt(w.video)
        }
    }
    Aktion(text, klick, { s.offlineBlatt(w.video) }, hervor = o?.stand == Ladestand.FERTIG) {
        when (o?.stand) {
            Ladestand.LAEDT -> CircularWavyProgressIndicator({ o.anteil }, Modifier.size(22.dp))
            Ladestand.FERTIG -> Symbolbild(Symbol.HAKEN, stringResource(R.string.offline_gespeichert), Modifier.size(20.dp))
            Ladestand.FEHLER -> Symbolbild(Symbol.ERNEUT, null, Modifier.size(20.dp))
            else -> Symbolbild(Symbol.OFFLINE, null, Modifier.size(20.dp))
        }
    }
}

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Aktion(text: String, klick: () -> Unit, lang: (() -> Unit)? = null, hervor: Boolean = false, bild: @Composable () -> Unit) {
    val farben = MaterialTheme.colorScheme
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides if (hervor) farben.onPrimaryContainer else farben.onSurface) {
        Row(
            Modifier.clip(CircleShape).background(if (hervor) farben.primaryContainer else farben.surfaceVariant)
                .combinedClickable(onLongClick = lang, onClick = klick).heightIn(min = 48.dp).padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) { bild(); Text(text, style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun Beschreibung(d: Details, offen: Boolean, umschalten: () -> Unit, s: Steuerung) = Column(
    Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        .clickable(onClick = umschalten).animateContentSize().padding(12.dp),
    Arrangement.spacedBy(8.dp),
) {
    val primaer = MaterialTheme.colorScheme.primary
    Text(stringResource(R.string.beschreibung), style = MaterialTheme.typography.titleSmall)
    d.beschreibung?.let { t ->
        val text = remember(t, primaer) {
            val stil = TextLinkStyles(SpanStyle(color = primaer, fontWeight = FontWeight.Medium))
            buildAnnotatedString {
                append(t)
                marken(t).forEach { m ->
                    if (m.url != null) addLink(LinkAnnotation.Url(m.url, stil), m.von, m.bis)
                    else addLink(LinkAnnotation.Clickable("zeit", stil) { s.spieler.player.seekTo(m.abMs!!) }, m.von, m.bis)
                }
            }
        }
        // Zugeklappt sind Links aus: Der erste Tipp soll aufklappen
        if (offen) Text(text, style = MaterialTheme.typography.bodyMedium) else Text(t, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
    if (offen && d.kapitel.isNotEmpty()) {
        Text(stringResource(R.string.kapitel), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
        d.kapitel.forEach { k ->
            Row(Modifier.fillMaxWidth().clickable { s.spieler.player.seekTo(k.abMs) }.heightIn(min = 44.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(dauer(k.abMs), color = primaer, style = MaterialTheme.typography.labelLarge)
                Text(k.titel, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Läuft weiter, während man stöbert; Antippen vergrößert. */
@Composable
fun MiniPlayer(w: Wiedergabe, s: Steuerung) = Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).clickable { s.gross = true }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Bildflaeche(s.spieler.player, false, Modifier.height(60.dp).aspectRatio(16f / 9))
    Text(w.video.titel, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    IconButton({ s.spieler.schliessen() }) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.schliessen)) }
}
