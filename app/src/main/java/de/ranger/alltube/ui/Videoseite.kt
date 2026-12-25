package de.ranger.alltube.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import de.ranger.alltube.R
import de.ranger.alltube.daten.Knopf
import de.ranger.alltube.fernseher.TvStand
import de.ranger.alltube.offline.Ladestand
import de.ranger.alltube.quelle.Bewertung
import de.ranger.alltube.quelle.Chatzeile
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Kommentar
import de.ranger.alltube.quelle.Link
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.linkAus
import de.ranger.alltube.wiedergabe.Wiedergabe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** [tv] hat Vorrang: Dann ist die Seite die Fernbedienung. [breit]: Vorschläge stehen daneben. */
@Composable
fun Videoseite(w: Wiedergabe?, tv: TvStand?, s: Steuerung, vollbild: Boolean, breit: Boolean, klein: () -> Unit) {
    val v = tv?.video ?: w?.video ?: return
    if (vollbild && w != null) return Spielfeld(w, s, true, klein, Modifier.fillMaxSize())
    val details by s.spieler.details.collectAsStateWithLifecycle()
    var kommentare by rememberSaveable(v.id) { mutableStateOf(false) }
    val kopf: LazyListScope.() -> Unit = {
        item(key = "kopf") { Kopf(v, w.takeIf { tv == null }, details, s) }
        details?.let { d -> d.kanalId?.let { id -> item(key = "kanal") { Kanalkopf(Kanal(id, d.kanal.orEmpty(), d.kanalBild), d, s) } } }
        item(key = "aktionen") { Aktionen(v, details, s) }
        details?.let { d ->
            item(key = "beschreibung") { Beschreibung(v, w, d, s) }
            d.chat?.takeIf { v.live }?.let { item(key = "chat") { Chat(it, s) } }
            if (d.kommentare != null) item(key = "kommentare") { Karte({ kommentare = true }) { Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) { Symbolbild(Symbol.KOMMENTAR, null); Text(stringResource(R.string.kommentare), style = MaterialTheme.typography.titleSmall) } } }
        }
    }
    val vorschlaege: LazyListScope.() -> Unit = {
        item(key = "naechstes") { NaechstesKopf(s) }
        items(details?.vorschlaege.orEmpty().filter(s::sichtbar).distinctBy { it.id }, key = { "v" + it.id }) { Videokarte(it, s, zeile = true) }
    }
    val stand = rememberLazyListState()
    LaunchedEffect(v.id) { stand.scrollToItem(0) }
    Surface(Modifier.fillMaxSize()) {
        Row(Modifier.navigationBarsPadding()) {
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().background(Color.Black).statusBarsPadding()) {
                    val m = Modifier.fillMaxWidth().aspectRatio(16f / 9)
                    if (tv != null) Fernbedienung(tv, v, s, m) else if (w != null) Spielfeld(w, s, false, klein, m)
                }
                LazyColumn(Modifier.fillMaxSize(), stand) { kopf(); if (!breit) vorschlaege() }
            }
            if (breit) LazyColumn(Modifier.weight(.55f).fillMaxHeight().statusBarsPadding()) { vorschlaege() }
        }
    }
    details?.kommentare?.let { k -> if (kommentare) Kommentarblatt(k, s) { kommentare = false } }
}

@Composable
private fun Kopf(v: Video, w: Wiedergabe?, d: Details?, s: Steuerung) = Column(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(4.dp)) {
    val sachlich = titel(v, s)
    val name = if (sachlich != v.titel) sachlich else d?.titel ?: v.titel
    val dislikes by produceState<String?>(null, v.id) { value = null; value = sonstNull { s.quelle.dislikes(v.id) } }
    Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
    w?.antwort?.originaltitel?.takeIf { it.isNotBlank() && it != name }?.let { Text(stringResource(R.string.original, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    val zahlen = listOfNotNull(d?.aufrufe, d?.datum, d?.likes?.let { stringResource(R.string.mag_ich, it) }, dislikes?.let { stringResource(R.string.mag_nicht_zahl, it) }).joinToString("  ")
    Text(zahlen.ifEmpty { v.zusatz }, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    if (w?.vomHandy == true) Text(stringResource(R.string.vom_handy), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    val u by s.spieler.untertitel.collectAsStateWithLifecycle()
    val sprache = w?.ton?.let { stringResource(R.string.spricht, sprachname(it.sprache)) } ?: u.spur?.let { stringResource(if (u.fehler) R.string.untertitel_fehler else if (u.laedt) R.string.untertitel_laedt else R.string.untertitel_an, sprachname(it.sprache)) }
    if (w != null && sprache != null) Text(sprache, Modifier.clickable { s.blatt = Blatt.Sprache }, MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
}

private suspend fun <T> sonstNull(block: suspend () -> T?): T? = try { block() } catch (e: CancellationException) { throw e } catch (_: Exception) { null }

@Composable
private fun Kanalkopf(k: Kanal, d: Details, s: Steuerung) = Row(Modifier.fillMaxWidth().clickable { s.kanal(k) }.padding(start = 12.dp, end = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Kanalbild(k, 40.dp)
    Column(Modifier.weight(1f).padding(start = 4.dp)) {
        Text(k.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        d.abos?.let { Text(abozahl(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    Stern(k, s)
    if (d.abonniert && d.glocken.isNotEmpty()) Box {
        var offen by remember { mutableStateOf(false) }
        IconButton({ offen = true }) { Symbolbild(Symbol.GLOCKE, stringResource(R.string.glocke)) }
        DropdownMenu(offen, { offen = false }) { d.glocken.forEach { g -> DropdownMenuItem({ Text(g.titel) }, { offen = false; s.glocke(g) }, leadingIcon = { if (g.aktiv) Symbolbild(Symbol.HAKEN, null) }) } }
    }
    Aboknopf(k, d.abonniert, s)
}

/** YouTube schickt mal die nackte Zahl, mal schon mit Wort. */
@Composable
fun abozahl(t: String) = if (t.any(Char::isLetter) && ' ' in t) t else stringResource(R.string.abos, t)

@Composable
fun Aboknopf(k: Kanal, an: Boolean, s: Steuerung) =
    if (an) FilledTonalButton({ s.abonnieren(k, false) }) { Text(stringResource(R.string.abonniert)) } else Button({ s.abonnieren(k, true) }) { Text(stringResource(R.string.abonnieren)) }

@Composable
private fun Aktionen(v: Video, d: Details?, s: Steuerung) = Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
    val lang = { s.blatt = Blatt.Knoepfe }
    s.einstellungen.knoepfe.forEach { k ->
        when (k) {
            Knopf.MAG -> {
                Aktion(d?.likes ?: stringResource(R.string.mag), { s.bewerten(v, Bewertung.MAG) }, lang, d?.bewertung == Bewertung.MAG) { Symbolbild(Symbol.MAG, stringResource(R.string.mag), Modifier.size(20.dp)) }
                Aktion("", { s.bewerten(v, Bewertung.MAG_NICHT) }, lang, d?.bewertung == Bewertung.MAG_NICHT) { Symbolbild(Symbol.MAG_NICHT, stringResource(R.string.mag_nicht), Modifier.size(20.dp)) }
            }
            Knopf.OFFLINE -> if (!v.live) OfflineKnopf(v, s)
            Knopf.MERKEN -> Aktion(stringResource(k.text), { s.mitKonto { s.blatt = Blatt.Merken(v) } }, lang) { Symbolbild(Symbol.MERKEN, null, Modifier.size(20.dp)) }
            Knopf.TEILEN -> Aktion(stringResource(k.text), { s.teilen(v) }, lang) { Symbolbild(Symbol.TEILEN, null, Modifier.size(20.dp)) }
            Knopf.FERNSEHER -> Aktion(stringResource(k.text), { s.blatt = Blatt.Fernseher }, lang) { Symbolbild(Symbol.FERNSEHER, null, Modifier.size(20.dp)) }
            Knopf.SPRACHE -> Aktion(stringResource(k.text), { s.blatt = Blatt.Sprache }, lang) { Symbolbild(Symbol.SPRACHE, null, Modifier.size(20.dp)) }
            Knopf.TEMPO -> Aktion(tempoText(s.einstellungen.tempo), { s.blatt = Blatt.Tempo }, lang) { Symbolbild(Symbol.TEMPO, stringResource(k.text), Modifier.size(20.dp)) }
            Knopf.TIMER -> { val an by s.spieler.schlaf.collectAsStateWithLifecycle(); Aktion(stringResource(k.text), { s.blatt = Blatt.Timer }, lang, an != null) { Symbolbild(Symbol.TIMER, null, Modifier.size(20.dp)) } }
        }
    }
}

/** Tippen speichert sofort in der zuletzt gewählten Qualität oder öffnet, was schon da ist; langes Tippen öffnet immer die Auswahl. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OfflineKnopf(v: Video, s: Steuerung) {
    val alle by s.offline.videos.collectAsStateWithLifecycle()
    val o = alle[v.id]
    val text = when (o?.stand) {
        null, Ladestand.FERTIG -> stringResource(R.string.offline)
        Ladestand.LAEDT -> stringResource(R.string.prozent, (o.anteil * 100).toInt())
        Ladestand.WARTET -> stringResource(R.string.offline_wartet)
        Ladestand.FEHLER -> stringResource(R.string.erneut)
    }
    val klick = {
        when (o?.stand) {
            null -> s.speichern(v, s.einstellungen.stufe)
            Ladestand.FEHLER -> s.speichern(v, o.stufe)
            else -> s.blatt = Blatt.Speichern(v)
        }
    }
    Aktion(text, klick, { s.blatt = Blatt.Speichern(v) }, hervor = o?.stand == Ladestand.FERTIG) {
        when (o?.stand) {
            Ladestand.LAEDT -> CircularWavyProgressIndicator({ o.anteil }, Modifier.size(22.dp))
            Ladestand.FERTIG -> Symbolbild(Symbol.HAKEN, stringResource(R.string.offline_gespeichert), Modifier.size(20.dp))
            Ladestand.FEHLER -> Symbolbild(Symbol.ERNEUT, null, Modifier.size(20.dp))
            else -> Symbolbild(Symbol.OFFLINE, null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Aktion(text: String, klick: () -> Unit, lang: (() -> Unit)? = null, hervor: Boolean = false, bild: @Composable () -> Unit) {
    val farben = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides if (hervor) farben.onPrimaryContainer else farben.onSurface) {
        Row(
            Modifier.clip(CircleShape).background(if (hervor) farben.primaryContainer else farben.surfaceVariant)
                .combinedClickable(onLongClick = lang, onClick = klick).heightIn(min = 48.dp).padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) { bild(); if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun Karte(klick: (() -> Unit)? = null, inhalt: @Composable () -> Unit) = Column(
    Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        .then(if (klick != null) Modifier.clickable(onClick = klick) else Modifier).animateContentSize().padding(12.dp),
    Arrangement.spacedBy(8.dp),
) { inhalt() }

/** Links innerhalb von YouTube bleiben in der App, Zeitmarken springen. */
@Composable
private fun verlinkt(t: String, s: Steuerung): AnnotatedString {
    val primaer = MaterialTheme.colorScheme.primary
    return remember(t, primaer) {
        val stil = TextLinkStyles(SpanStyle(color = primaer, fontWeight = FontWeight.Medium))
        buildAnnotatedString {
            append(t)
            marken(t).forEach { m ->
                val link = when {
                    m.url == null -> LinkAnnotation.Clickable("zeit", stil) { s.springen(m.abMs!!) }
                    else -> when (val l = linkAus(m.url)) {
                        null -> LinkAnnotation.Url(m.url, stil)
                        is Link.Zuvideo, is Link.Zukanal, is Link.Zuplaylist -> LinkAnnotation.Clickable("youtube", stil) { s.oeffnen(l) }
                    }
                }
                if (link is LinkAnnotation.Url) addLink(link, m.von, m.bis) else addLink(link as LinkAnnotation.Clickable, m.von, m.bis)
            }
        }
    }
}

@Composable
private fun Beschreibung(v: Video, w: Wiedergabe?, d: Details, s: Steuerung) {
    var offen by rememberSaveable(v.id) { mutableStateOf(false) }
    val abschnitte by s.spieler.abschnitte.collectAsStateWithLifecycle()
    val grau = MaterialTheme.colorScheme.onSurfaceVariant
    Karte({ offen = !offen }) {
        Text(stringResource(R.string.beschreibung), style = MaterialTheme.typography.titleSmall)
        // Zugeklappt sind Links aus: Der erste Tipp soll aufklappen
        d.beschreibung?.let { if (offen) Text(verlinkt(it, s), style = MaterialTheme.typography.bodyMedium) else Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        if (!offen) return@Karte
        if (d.kapitel.isNotEmpty()) {
            Text(stringResource(R.string.kapitel), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
            d.kapitel.forEach { Stelle(it.abMs, it.titel, s) }
        }
        if (abschnitte.isNotEmpty()) {
            Text(stringResource(R.string.wird_uebersprungen), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
            abschnitte.forEach { Stelle(it.vonMs, "${stringResource(it.art.text)}, ${dauer(it.bisMs - it.vonMs)}", s) }
        }
        if (w != null && !w.vomHandy && w.weg != null) {
            Text(stringResource(R.string.technik), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
            val p = s.spieler.player
            val bild = p.videoFormat?.let { "${it.width}×${it.height}, ${it.frameRate.toInt().coerceAtLeast(0)} fps, ${it.codecs.orEmpty()}" }
            val ton = p.audioFormat?.let { "${it.codecs.orEmpty()}, ${it.sampleRate / 1000} kHz" }
            val zeilen = listOfNotNull(bild, ton, w.weg.name, p.videoDecoderCounters?.let { stringResource(R.string.ausgelassen, it.droppedBufferCount) }, v.id)
            zeilen.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = grau) }
        }
    }
}

@Composable
private fun Stelle(abMs: Long, text: String, s: Steuerung) = Row(Modifier.fillMaxWidth().clickable { s.springen(abMs) }.heightIn(min = 44.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Text(dauer(abMs), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun NaechstesKopf(s: Steuerung) {
    val schlange by s.spieler.schlange.collectAsStateWithLifecycle()
    val rest = schlange.videos.size - schlange.index - 1
    if (rest > 0) Zeile(Symbol.MERKEN, stringResource(R.string.schlange_rest, rest)) { s.blatt = Blatt.Schlange }
    Abschnittstitel(stringResource(R.string.als_naechstes)) {
        val e = s.einstellungen
        Text(stringResource(R.string.automatisch), Modifier.padding(end = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Switch(e.autoplay, { e.autoplay = it })
    }
}

/** Die letzten Zeilen des Livechats, nur zum Mitlesen. */
@Composable
private fun Chat(schluessel: String, s: Steuerung) {
    var offen by rememberSaveable(schluessel) { mutableStateOf(false) }
    val zeilen = remember(schluessel) { mutableStateListOf<Chatzeile>() }
    LaunchedEffect(schluessel, offen) {
        if (offen) try { s.quelle.chat(schluessel).collect { zeilen += it; if (zeilen.size > 60) zeilen.removeAt(0) } } catch (e: CancellationException) { throw e } catch (_: Exception) {}
    }
    Karte({ offen = !offen }) {
        Text(stringResource(R.string.livechat), style = MaterialTheme.typography.titleSmall)
        if (offen) zeilen.takeLast(12).forEach { z ->
            Text(buildAnnotatedString { pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); append(z.autor); pop(); append("  "); append(z.text) }, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Kommentarblatt(schluessel: String, s: Steuerung, zu: () -> Unit) = ModalBottomSheet(zu) {
    LazyColumn(Modifier.fillMaxHeight(.8f)) {
        item { Text(stringResource(R.string.kommentare), Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge) }
        item { Kommentarliste(schluessel, s) }
    }
}

/** Auch für Antworten benutzt; lädt auf Knopfdruck weiter. */
@Composable
private fun Kommentarliste(schluessel: String, s: Steuerung) {
    val da = remember(schluessel) { mutableStateListOf<Kommentar>() }
    var weiter by remember(schluessel) { mutableStateOf<String?>(schluessel) }
    var holen by remember(schluessel) { mutableStateOf(true) }
    var fehler by remember(schluessel) { mutableStateOf(false) }
    LaunchedEffect(schluessel, holen) {
        val w = weiter
        if (!holen || w == null) return@LaunchedEffect
        try { val k = s.quelle.kommentare(w); da += k.liste.filter { n -> da.none { it.id == n.id } }; weiter = k.weiter; fehler = false } catch (e: CancellationException) { throw e } catch (e: Exception) { fehler = true }
        holen = false
    }
    Column {
        da.forEach { Kommentarzeile(it, s) }
        when {
            holen -> Laedt(Modifier.fillMaxWidth().padding(16.dp))
            fehler -> TextButton({ holen = true }) { Text(stringResource(R.string.erneut)) }
            weiter != null -> TextButton({ holen = true }) { Text(stringResource(R.string.mehr_laden)) }
            da.isEmpty() -> Text(stringResource(R.string.keine_kommentare), Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun Kommentarzeile(k: Kommentar, s: Steuerung) {
    var antworten by rememberSaveable(k.id) { mutableStateOf(false) }
    val grau = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
        AsyncImage(k.bildUrl, null, Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text("${k.autor}  ${k.datum}", style = MaterialTheme.typography.labelMedium, color = grau)
            Text(verlinkt(k.text, s), style = MaterialTheme.typography.bodyMedium)
            if (k.likes.isNotBlank()) Text(stringResource(R.string.mag_ich, k.likes), style = MaterialTheme.typography.labelMedium, color = grau)
            if (k.antworten != null) TextButton({ antworten = !antworten }) { Text(if (antworten) stringResource(R.string.antworten_zu) else k.antwortZahl.ifBlank { stringResource(R.string.antworten) }) }
            if (antworten) Kommentarliste(k.antworten!!, s)
        }
    }
}

/** Steuert das Video auf dem Fernseher. */
@Composable
private fun Fernbedienung(tv: TvStand, v: Video, s: Steuerung, modifier: Modifier) = Box(modifier.background(Color.Black)) {
    val stelle by produceState(tv.positionMs, tv) { while (true) { value = tv.stelle(android.os.SystemClock.elapsedRealtime()); delay(500) } }
    AsyncImage(v.bildUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = .3f)
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(Modifier.fillMaxSize().padding(horizontal = 4.dp), Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ s.gross = false }) { Symbolbild(Symbol.ZUKLAPPEN, stringResource(R.string.schliessen)) }
                Text(stringResource(if (tv.laedt) R.string.tv_verbindet else R.string.tv_spielt, tv.name), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton({ s.vomFernseher(v) }) { Text(stringResource(R.string.tv_zurueck), color = Color.White) }
            }
            Row(Modifier.align(Alignment.CenterHorizontally), Arrangement.spacedBy(16.dp)) {
                TextButton({ s.fernseher.springen(stelle - s.einstellungen.sprung * 1000L) }) { Text("−${s.einstellungen.sprung} s", color = Color.White) }
                IconButton({ if (tv.spielt) s.fernseher.pause() else s.fernseher.abspielen() }) { Symbolbild(if (tv.spielt) Symbol.PAUSE else Symbol.SPIELEN, stringResource(if (tv.spielt) R.string.pause else R.string.abspielen), Modifier.size(40.dp)) }
                TextButton({ s.fernseher.springen(stelle + s.einstellungen.sprung * 1000L) }) { Text("+${s.einstellungen.sprung} s", color = Color.White) }
            }
            Column(Modifier.padding(horizontal = 8.dp)) {
                if (tv.lautstaerke >= 0) Row(verticalAlignment = Alignment.CenterVertically) {
                    var hand by remember { mutableStateOf<Float?>(null) }
                    Symbolbild(Symbol.TON, stringResource(R.string.lautstaerke), Modifier.size(20.dp))
                    Slider(hand ?: tv.lautstaerke.toFloat(), { hand = it }, Modifier.padding(start = 12.dp).weight(1f).height(32.dp), valueRange = 0f..100f, onValueChangeFinished = { hand?.let { s.fernseher.lautstaerke(it.toInt()) }; hand = null })
                }
                Text("${dauer(stelle)} / ${dauer(tv.dauerMs)}", style = MaterialTheme.typography.labelLarge)
                Zeitleiste(Lauf(stelle, tv.dauerMs), emptyList(), emptyList(), null) { s.fernseher.springen(it) }
            }
        }
    }
}

/** Läuft weiter, während man stöbert; Antippen vergrößert. */
@Composable
fun MiniPlayer(w: Wiedergabe?, tv: TvStand?, s: Steuerung) {
    val v = tv?.video ?: w?.video ?: return
    val l = lauf(s.spieler.player)
    val spielt = tv?.spielt ?: l.spielt
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).clickable { s.gross = true }, verticalAlignment = Alignment.CenterVertically) {
        if (tv == null) Bildflaeche(s.spieler.player, Modifier.height(60.dp).aspectRatio(16f / 9)) else AsyncImage(v.bildUrl, null, Modifier.height(60.dp).aspectRatio(16f / 9), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(v.titel, style = MaterialTheme.typography.titleSmall, maxLines = if (tv == null) 2 else 1, overflow = TextOverflow.Ellipsis)
            if (tv != null) Text(tv.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        IconButton({ if (tv != null) { if (spielt) s.fernseher.pause() else s.fernseher.abspielen() } else if (spielt) s.spieler.player.pause() else s.spieler.player.play() }) {
            Symbolbild(if (spielt) Symbol.PAUSE else Symbol.SPIELEN, stringResource(if (spielt) R.string.pause else R.string.abspielen))
        }
        IconButton({ if (tv != null) s.fernseher.trennen(); s.spieler.schliessen() }) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.schliessen)) }
    }
}
