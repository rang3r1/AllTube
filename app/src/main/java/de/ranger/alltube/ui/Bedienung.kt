package de.ranger.alltube.ui

import androidx.annotation.StringRes
import android.app.Activity
import android.media.AudioManager
import android.os.SystemClock
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import de.ranger.alltube.R
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.quelle.Abschnitt
import de.ranger.alltube.quelle.Kapitel
import de.ranger.alltube.sprache.bei
import de.ranger.alltube.wiedergabe.Bildtafel
import de.ranger.alltube.wiedergabe.Grund
import de.ranger.alltube.wiedergabe.Kachel
import de.ranger.alltube.wiedergabe.NichtSpielbar
import de.ranger.alltube.wiedergabe.Wiedergabe
import kotlinx.coroutines.delay

private const val AUSBLENDEN_MS = 3_500L
private val HALB = Color.Black.copy(alpha = .5f)

@OptIn(UnstableApi::class)
@Composable
fun Bildflaeche(player: Player, modifier: Modifier = Modifier) = AndroidView(
    factory = { c ->
        PlayerView(c).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            useController = false
            setKeepContentOnPlayerReset(true)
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

/** Läuft oder lädt gerade; pausiert und zu Ende zählen nicht. */
@Composable
fun inGang(player: Player): Boolean {
    fun stand() = player.playWhenReady && player.playbackState != Player.STATE_ENDED
    var an by remember(player) { mutableStateOf(stand()) }
    DisposableEffect(player) {
        val l = object : Player.Listener { override fun onEvents(p: Player, events: Player.Events) { an = stand() } }
        an = stand()
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }
    return an
}

/** Was die Anzeige vom Player braucht, viermal je Sekunde gelesen. */
data class Lauf(val ms: Long = 0, val dauerMs: Long = 0, val gepuffertMs: Long = 0, val spielt: Boolean = false)

private fun Player.lauf() = Lauf(currentPosition, duration.coerceAtLeast(0), bufferedPosition, playWhenReady && playbackState != Player.STATE_ENDED)

@Composable
fun lauf(p: Player): Lauf {
    var l by remember(p) { mutableStateOf(p.lauf()) }
    LaunchedEffect(p) { while (true) { l = p.lauf(); delay(250) } }
    return l
}

@Composable
fun Untertitelzeile(s: Steuerung, modifier: Modifier = Modifier) {
    val u by s.spieler.untertitel.collectAsStateWithLifecycle()
    if (u.zeilen.isEmpty()) return
    val text = u.zeilen.bei(lauf(s.spieler.player).ms) ?: return
    Text(text, modifier.padding(horizontal = 24.dp, vertical = 8.dp).background(Color.Black.copy(alpha = .75f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 2.dp), Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
}

@Composable
private fun Bildknopf(symbol: Symbol, text: String, modifier: Modifier = Modifier, groesse: Int = 24, klick: () -> Unit) =
    IconButton(klick, modifier) { Icon(symbol.bild, text, Modifier.size(groesse.dp), Color.White) }

/** Player mit eigener Bedienung: Tippen zeigt sie, Doppeltipp springt und jeder weitere Tipp addiert, zwei Finger zoomen, Halten spult doppelt so schnell, senkrecht wischen im Vollbild regelt Helligkeit und Ton. */
@Composable
fun Spielfeld(w: Wiedergabe, s: Steuerung, vollbild: Boolean, klein: () -> Unit, modifier: Modifier, kapitelZeigen: () -> Unit) {
    val p = s.spieler.player
    val l = lauf(p)
    val details by s.spieler.details.collectAsStateWithLifecycle()
    val abschnitte by s.spieler.abschnitte.collectAsStateWithLifecycle()
    val rueck by s.spieler.uebersprungen.collectAsStateWithLifecycle()
    val schlange by s.spieler.schlange.collectAsStateWithLifecycle()
    var sichtbar by remember { mutableStateOf(true) }
    var beruehrt by remember { mutableLongStateOf(0) }
    var zieht by remember { mutableStateOf(false) }
    var anzeige by remember { mutableStateOf<String?>(null) }
    var ausschnitt by remember(w.video.id) { mutableStateOf(Ausschnitt()) }
    val folge = remember { Sprungfolge() }
    val context = LocalContext.current
    val sprung = s.einstellungen.sprung
    val jetztVollbild by rememberUpdatedState(vollbild)
    val bedienungText = stringResource(R.string.bedienung_zeigen)
    val schnell = stringResource(R.string.doppelt_schnell)
    val lautText = stringResource(R.string.lautstaerke)
    val hellText = stringResource(R.string.helligkeit)

    LaunchedEffect(sichtbar, l.spielt, beruehrt, zieht) { if (sichtbar && l.spielt && !zieht) { delay(AUSBLENDEN_MS); sichtbar = false } }
    LaunchedEffect(anzeige) { if (anzeige != null && anzeige != schnell) { delay(1_000); anzeige = null } }

    Box(modifier.background(Color.Black).clipToBounds()) {
        w.fehler?.let { Fehlerbild(it, s); Bildknopf(Symbol.ZUKLAPPEN, stringResource(R.string.schliessen)) { s.vollbild(false); s.gross = false }; return@Box }
        Bildflaeche(p, Modifier.fillMaxSize().graphicsLayer { scaleX = ausschnitt.zoom; scaleY = ausschnitt.zoom; translationX = ausschnitt.weg.x; translationY = ausschnitt.weg.y })
        Untertitelzeile(s, Modifier.align(Alignment.BottomCenter).padding(bottom = if (sichtbar) 56.dp else 8.dp))
        Box(
            Modifier.fillMaxSize()
                .semantics { onClick(bedienungText) { sichtbar = !sichtbar; true } }
                .zoombar({ ausschnitt }) { if (it.zoom != ausschnitt.zoom) anzeige = "%.1f×".format(it.zoom); ausschnitt = it }
                .pointerInput(sprung, w.video.live) {
                    var gedrueckt = false
                    fun springen(vor: Boolean, anzahl: Int, sprungzahl: Int) {
                        p.seekTo((p.currentPosition + (if (vor) 1 else -1) * anzahl * sprung * 1000L).coerceAtLeast(0))
                        anzeige = "${if (vor) "+" else "−"}${sprungzahl * sprung} s"
                    }
                    detectTapGestures(
                        onPress = {
                            tryAwaitRelease()
                            if (gedrueckt) { gedrueckt = false; anzeige = null; p.setPlaybackSpeed(s.einstellungen.tempo / 100f) }
                        },
                        onLongPress = { if (!w.video.live) { gedrueckt = true; anzeige = schnell; p.setPlaybackSpeed(2f) } },
                        onDoubleTap = { o ->
                            val vor = o.x > size.width / 2
                            val jetzt = SystemClock.uptimeMillis()
                            springen(vor, if (folge.laeuft(vor, jetzt)) 2 else 1, folge.doppelt(vor, jetzt))
                        },
                        onTap = { o ->
                            val vor = o.x > size.width / 2
                            val jetzt = SystemClock.uptimeMillis()
                            if (folge.laeuft(vor, jetzt)) springen(vor, 1, folge.einzeln(vor, jetzt)) else sichtbar = !sichtbar
                        },
                    )
                }
                .pointerInput(Unit) {
                    val audio = context.getSystemService(AudioManager::class.java)
                    var links = false
                    var wert = 0f
                    var weg = 0f
                    detectVerticalDragGestures(
                        onDragStart = { o ->
                            links = o.x < size.width / 2
                            weg = 0f
                            wert = if (links) helligkeit(s.activity) else audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        },
                        onDragEnd = { if (!jetztVollbild) { if (weg > size.height / 4) s.gross = false else if (weg < -size.height / 4) s.vollbild(true) } },
                    ) { c, dy ->
                        c.consume()
                        weg += dy
                        if (!jetztVollbild) return@detectVerticalDragGestures
                        wert = (wert - dy / size.height).coerceIn(0f, 1f)
                        if (links) s.activity?.window?.let { f -> f.attributes = f.attributes.apply { screenBrightness = wert.coerceAtLeast(.01f) } }
                        else audio.setStreamVolume(AudioManager.STREAM_MUSIC, (wert * audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toInt(), 0)
                        anzeige = "${if (links) hellText else lautText} ${(wert * 100).toInt()} %"
                    }
                },
        )
        if (w.laedt) Laedt()
        AnimatedVisibility(sichtbar, Modifier.fillMaxSize(), fadeIn(), fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .35f)).then(if (vollbild) Modifier.safeDrawingPadding() else Modifier)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Bildknopf(Symbol.ZUKLAPPEN, stringResource(R.string.schliessen)) { if (vollbild) s.vollbild(false); s.gross = false }
                    Text(if (vollbild) w.video.titel.ifEmpty { details?.titel.orEmpty() } else "", Modifier.weight(1f), Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Bildknopf(Symbol.FERNSEHER, stringResource(R.string.fernseher)) { s.blatt = Blatt.Fernseher }
                    Bildknopf(Symbol.UNTERTITEL, stringResource(R.string.sprache)) { s.blatt = Blatt.Sprache }
                    Bildknopf(Symbol.KLEINBILD, stringResource(R.string.bild_in_bild), klick = klein)
                    Bildknopf(Symbol.EINSTELLUNGEN, stringResource(R.string.qualitaet)) { s.blatt = Blatt.Qualitaet }
                }
                if (!w.laedt && !zieht) Row(Modifier.align(Alignment.Center), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
                    Bildknopf(Symbol.RUECK, stringResource(R.string.voriges), Modifier.background(HALB, CircleShape), 28) { beruehrt++; s.spieler.zurueck() }
                    Bildknopf(if (l.spielt) Symbol.PAUSE else Symbol.SPIELEN, stringResource(if (l.spielt) R.string.pause else R.string.abspielen), Modifier.size(64.dp).background(HALB, CircleShape), 40) {
                        beruehrt++
                        if (l.spielt) p.pause() else { if (p.playbackState == Player.STATE_ENDED) p.seekTo(0); p.play() }
                    }
                    Bildknopf(Symbol.VOR, schlange.naechstes?.let { stringResource(R.string.naechstes_ist, it.titel) } ?: stringResource(R.string.naechstes), Modifier.background(HALB, CircleShape), 28) { beruehrt++; s.spieler.weiter() }
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    Row(Modifier.padding(start = 12.dp).alpha(if (zieht) 0f else 1f), verticalAlignment = Alignment.CenterVertically) {
                        if (w.video.live) Text(stringResource(R.string.live), color = Color.White, style = MaterialTheme.typography.labelLarge)
                        else {
                            Text("${dauer(l.ms)} / ${dauer(l.dauerMs)}", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                        Box(Modifier.weight(1f)) {
                            if (!w.video.live) details?.kapitel?.let { k -> k.getOrNull(k.bei(l.ms)) }?.let {
                                Row(
                                    Modifier.padding(start = 8.dp).clickable(onClickLabel = stringResource(R.string.kapitel)) { beruehrt++; kapitelZeigen() }.minimumInteractiveComponentSize()
                                        .background(Color.White.copy(alpha = .2f), RoundedCornerShape(8.dp)).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(it.titel, Modifier.weight(1f, false), Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Icon(Symbol.WEITER.bild, null, Modifier.size(18.dp), Color.White)
                                }
                            }
                        }
                        Bildknopf(if (vollbild) Symbol.VOLLBILD_AUS else Symbol.VOLLBILD, stringResource(if (vollbild) R.string.vollbild_aus else R.string.vollbild)) { s.vollbild(!vollbild) }
                    }
                    if (!w.video.live) Zeitleiste(l, details?.kapitel.orEmpty(), abschnitte, remember(w.antwort, l.dauerMs > 0) { Bildtafel.aus(w.antwort?.bildtafel, l.dauerMs) }, { zieht = it }) { p.seekTo(it) }
                }
            }
        }
        anzeige?.let { Text(it, Modifier.align(Alignment.TopCenter).padding(top = 16.dp).background(HALB, CircleShape).padding(horizontal = 16.dp, vertical = 8.dp), Color.White) }
        rueck?.let { u ->
            Row(Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 64.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = .8f)).clickable { s.spieler.rueckgaengig() }.padding(12.dp), Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.uebersprungen, stringResource(u.abschnitt.art.text)), color = Color.White, style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.rueckgaengig), color = MaterialTheme.colorScheme.inversePrimary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun helligkeit(a: Activity?): Float = a?.window?.attributes?.screenBrightness?.takeIf { it >= 0 } ?: .5f

val Grund.text @StringRes get() = when (this) {
    Grund.NETZ -> R.string.fehler_netz
    Grund.BOT -> R.string.fehler_bot
    Grund.ALTER -> R.string.fehler_alter
    Grund.VIDEO -> R.string.fehler_video
}

@Composable
private fun Fehlerbild(fehler: NichtSpielbar, s: Steuerung) =
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Text(stringResource(fehler.grund.text), color = Color.White, textAlign = TextAlign.Center)
        if (fehler.grund == Grund.VIDEO && fehler.text != null) Text(fehler.text, color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ s.spieler.erneut() }) { Text(stringResource(R.string.erneut)) }
            if (s.angemeldet != true && (fehler.grund == Grund.BOT || fehler.grund == Grund.ALTER)) Button({ s.gehe(Seite.KONTO) }) { Text(stringResource(R.string.anmelden)) }
        }
    }

/** Zeitleiste mit Kapitellücken und farbigen SponsorBlock-Abschnitten; beim Ziehen zeigt sie Bild und Kapitel der Stelle. Zurück zur Ausgangsstelle ziehen bricht ab. */
@Composable
fun Zeitleiste(l: Lauf, kapitel: List<Kapitel>, abschnitte: List<Abschnitt>, tafel: Bildtafel?, zieht: (Boolean) -> Unit = {}, springen: (Long) -> Unit) {
    var hand by remember { mutableStateOf<Float?>(null) }
    val dauerMs by rememberUpdatedState(l.dauerMs)
    val gehe by rememberUpdatedState(springen)
    var abbruch by remember { mutableStateOf(false) }
    val alle by rememberUpdatedState(kapitel)
    val jetzt by rememberUpdatedState(if (l.dauerMs > 0) (l.ms.toFloat() / l.dauerMs).coerceIn(0f, 1f) else 0f)
    val haptik by rememberUpdatedState(LocalHapticFeedback.current)
    val farbe = MaterialTheme.colorScheme.inversePrimary
    val name = stringResource(R.string.stelle)
    val anteil = hand ?: if (l.dauerMs > 0) (l.ms.toFloat() / l.dauerMs).coerceIn(0f, 1f) else 0f
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        val breite = maxWidth
        hand?.let { h ->
            val ms = (h * dauerMs).toLong()
            // Ohne eigene Höhe, sonst schiebt die Vorschau die Leiste unter dem Finger weg
            Column(Modifier.align(Alignment.TopStart).offset(x = (breite * h - 80.dp).coerceIn(0.dp, (breite - 160.dp).coerceAtLeast(0.dp))).width(160.dp).height(0.dp).wrapContentHeight(Alignment.Bottom, unbounded = true), horizontalAlignment = Alignment.CenterHorizontally) {
                tafel?.bei(ms)?.let { Kachelbild(it) }
                val schild = Modifier.background(Color.Black.copy(alpha = .75f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp)
                if (abbruch) Text(stringResource(R.string.spulen_abbrechen), schild, Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                else {
                    kapitel.getOrNull(kapitel.bei(ms))?.let { Text(it.titel, schild, Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Text(dauer(ms), schild, Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Canvas(
            Modifier.fillMaxWidth().height(32.dp).semantics {
                contentDescription = name
                stateDescription = dauer((anteil * dauerMs).toLong())
                progressBarRangeInfo = ProgressBarRangeInfo(anteil, 0f..1f)
                setProgress { gehe((it * dauerMs).toLong()); true }
            }.pointerInput(Unit) {
                awaitEachGesture {
                    val start = awaitFirstDown()
                    start.consume()
                    zieht(true)
                    val griff = Spulgriff(jetzt, 12.dp.toPx() / size.width)
                    var bei: Int? = null
                    fun nach(x: Float) {
                        val h = (x / size.width).coerceIn(0f, 1f)
                        hand = h
                        val vorher = abbruch
                        abbruch = griff.zieht(h)
                        val k = alle.bei((h * dauerMs).toLong())
                        if (abbruch && !vorher) haptik.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        else if (bei != null && bei != k) haptik.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        bei = k
                    }
                    nach(start.position.x)
                    do {
                        val e = awaitPointerEvent()
                        e.changes.first().let { nach(it.position.x); it.consume() }
                    } while (e.changes.any { it.pressed })
                    hand?.let { if (dauerMs > 0 && !abbruch) gehe((it * dauerMs).toLong()) }
                    hand = null
                    abbruch = false
                    zieht(false)
                }
            },
        ) {
            val h = 4.dp.toPx()
            val y = size.height / 2 - h / 2
            fun balken(von: Float, bis: Float, f: Color) = drawRoundRect(f, Offset(von * size.width, y), Size((bis - von).coerceAtLeast(0f) * size.width, h), CornerRadius(h / 2))
            balken(0f, 1f, Color.White.copy(alpha = .35f))
            if (l.dauerMs > 0) {
                balken(0f, (l.gepuffertMs.toFloat() / l.dauerMs).coerceIn(0f, 1f), Color.White.copy(alpha = .35f))
                balken(0f, anteil, farbe)
                abschnitte.forEach { balken((it.vonMs.toFloat() / l.dauerMs).coerceIn(0f, 1f), (it.bisMs.toFloat() / l.dauerMs).coerceIn(0f, 1f), Color(0xFFFFC107)) }
                kapitel.drop(1).forEach { drawRect(Color.Black, Offset(it.abMs.toFloat() / l.dauerMs * size.width - 1.dp.toPx(), y), Size(2.dp.toPx(), h)) }
            }
            drawCircle(farbe, (if (hand != null) 9.dp else 6.dp).toPx(), Offset(anteil * size.width, size.height / 2))
        }
    }
}

/** Ein Bild aus dem Bogen: der ganze Bogen, so verschoben, dass nur die Kachel zu sehen ist. */
@Composable
fun Kachelbild(k: Kachel, b: Dp = 160.dp) {
    val h = minOf(b * k.hoehe / k.breite, b * 9 / 16)
    Box(Modifier.size(b, h).clip(RoundedCornerShape(8.dp)).background(Color.Black).clipToBounds(), Alignment.TopStart) {
        AsyncImage(k.url, null, Modifier.align(Alignment.TopStart).offset(-b * k.spalte, -h * k.zeile).ueberstehend(b * k.spalten, h * k.zeilen), contentScale = ContentScale.FillBounds)
    }
}

/** Misst größer als der Platz und bleibt oben links, statt wie requiredSize zu zentrieren. */
private fun Modifier.ueberstehend(b: Dp, h: Dp) = layout { m, _ ->
    val bild = m.measure(Constraints.fixed(b.roundToPx(), h.roundToPx()))
    layout(0, 0) { bild.place(0, 0) }
}
