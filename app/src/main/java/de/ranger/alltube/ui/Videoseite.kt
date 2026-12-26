package de.ranger.alltube.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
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
import de.ranger.alltube.quelle.Glocke
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Kapitel
import de.ranger.alltube.quelle.Kommentar
import de.ranger.alltube.quelle.Kommentare
import de.ranger.alltube.quelle.Link
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.linkAus
import de.ranger.alltube.wiedergabe.Wiedergabe
import kotlinx.coroutines.CancellationException

/** Was unter dem Video aufgeht; das Video bleibt dabei zu sehen. */
enum class Feld(val titel: Int) { BESCHREIBUNG(R.string.beschreibung), KAPITEL(R.string.kapitel), KOMMENTARE(R.string.kommentare) }

/** [tv] hat Vorrang: Dann ist die Seite die Fernbedienung. [breit]: Vorschläge stehen daneben. */
@Composable
fun Videoseite(w: Wiedergabe?, tv: TvStand?, s: Steuerung, vollbild: Boolean, breit: Boolean, klein: () -> Unit) {
    val v = tv?.video ?: w?.video ?: return
    val details by s.spieler.details.collectAsStateWithLifecycle()
    val kapitel = details?.kapitel.orEmpty()
    var feld by rememberSaveable(v.id) { mutableStateOf<Feld?>(null) }
    val kapitelZeigen = { feld = if (feld == Feld.KAPITEL) null else Feld.KAPITEL }
    if (vollbild && w != null) {
        val daneben = feld == Feld.KAPITEL && kapitel.isNotEmpty()
        BackHandler(daneben) { feld = null }
        Row(Modifier.fillMaxSize().background(Color.Black)) {
            Spielfeld(w, s, true, klein, Modifier.weight(1f).fillMaxHeight(), kapitelZeigen)
            // Neben dem Video ist es immer dunkel
            if (daneben) Nachtfarben {
                Surface(Modifier.width(320.dp).fillMaxHeight()) {
                    Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical))) {
                        Feldkopf(Feld.KAPITEL) { feld = null }
                        Kapitelliste(kapitel, w, null, s, 88.dp)
                    }
                }
            }
        }
        return
    }
    BackHandler(feld != null) { feld = null }
    val schluessel = details?.kommentare
    val erste by produceState<Kommentare?>(null, schluessel) { value = null; value = schluessel?.let { k -> sonstNull { s.quelle.kommentare(k) } } }
    val kopf: LazyListScope.() -> Unit = {
        item(key = "kopf") { Kopf(v, w.takeIf { tv == null }, details, s) { feld = Feld.BESCHREIBUNG } }
        details?.let { d -> d.kanalId?.let { id -> item(key = "kanal") { Kanalkopf(Kanal(id, d.kanal.orEmpty(), d.kanalBild), d, s) } } }
        item(key = "aktionen") { Aktionen(v, details, s) }
        if (kapitel.isNotEmpty() && !v.live) item(key = "kapitel") { Kapitelreihe(kapitel, w, tv, s) { feld = Feld.KAPITEL } }
        details?.chat?.takeIf { v.live }?.let { item(key = "chat") { Chat(it, s) } }
        if (schluessel != null) item(key = "kommentare") { Kommentarkarte(erste?.liste?.firstOrNull()) { feld = Feld.KOMMENTARE } }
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
                    if (tv != null) Fernbedienung(tv, v, kapitel, s, m) else if (w != null) Spielfeld(w, s, false, klein, m, kapitelZeigen)
                }
                AnimatedContent(feld, Modifier.fillMaxSize(), { (slideInVertically { it / 3 } + fadeIn()) togetherWith fadeOut() }, label = "feld") { f ->
                    if (f == null) LazyColumn(Modifier.fillMaxSize(), stand) { kopf(); if (!breit) vorschlaege() }
                    else Column(Modifier.fillMaxSize()) {
                        Feldkopf(f) { feld = null }
                        when (f) {
                            Feld.KAPITEL -> Kapitelliste(kapitel, w, tv, s, 112.dp)
                            Feld.BESCHREIBUNG -> details?.let { Beschreibung(v, w.takeIf { tv == null }, it, s) }
                            Feld.KOMMENTARE -> if (schluessel != null) LazyColumn { item { Kommentarliste(schluessel, s, erste) } }
                        }
                    }
                }
            }
            if (breit) LazyColumn(Modifier.weight(.55f).fillMaxHeight().statusBarsPadding()) { vorschlaege() }
        }
    }
}

@Composable
private fun Feldkopf(f: Feld, zu: () -> Unit) = Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(stringResource(f.titel), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    IconButton(zu) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.schliessen)) }
}

@Composable
private fun Kopf(v: Video, w: Wiedergabe?, d: Details?, s: Steuerung, mehr: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(d != null, stringResource(R.string.beschreibung), onClick = mehr).padding(12.dp), Arrangement.spacedBy(4.dp)) {
    val sachlich = titel(v, s)
    val name = if (sachlich != v.titel) sachlich else d?.titel ?: v.titel
    Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
    w?.antwort?.originaltitel?.takeIf { it.isNotBlank() && it != name }?.let { Text(stringResource(R.string.original, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    val zahlen = listOfNotNull(d?.aufrufe, d?.datum?.let(::nurDatum)).joinToString(", ").ifEmpty { v.zusatz }
    val mehrText = stringResource(R.string.mehr_dazu)
    val stark = SpanStyle(MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    Text(buildAnnotatedString { append(zahlen); if (d != null) { append(" "); withStyle(stark) { append(mehrText) } } }, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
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
        d.abos?.let { Text(abozahl(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
    Stern(k, s)
    Aboknopf(k, d.abonniert, s, d.glocken)
}

/** YouTube schickt mal die nackte Zahl, mal schon mit Wort. */
@Composable
fun abozahl(t: String) = if (t.any(Char::isLetter) && ' ' in t) t else stringResource(R.string.abos, t)

/** Beenden steckt im Menü, damit ein versehentlicher Tipp kein Abo kostet. */
@Composable
fun Aboknopf(k: Kanal, an: Boolean, s: Steuerung, glocken: List<Glocke> = emptyList()) {
    if (!an) return Button({ s.abonnieren(k, true) }) { Text(stringResource(R.string.abonnieren)) }
    var offen by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton({ offen = true }, contentPadding = PaddingValues(horizontal = 12.dp)) {
            if (glocken.isNotEmpty()) Symbolbild(Symbol.GLOCKE, null, Modifier.padding(end = 4.dp).size(18.dp))
            Text(stringResource(R.string.abonniert))
            Symbolbild(Symbol.ZUKLAPPEN, null, Modifier.size(18.dp))
        }
        DropdownMenu(offen, { offen = false }) {
            glocken.forEach { g -> DropdownMenuItem({ Text(g.titel) }, { offen = false; s.glocke(g) }, leadingIcon = { if (g.aktiv) Symbolbild(Symbol.HAKEN, stringResource(R.string.konto_aktiv)) }) }
            DropdownMenuItem({ Text(stringResource(R.string.abo_beenden)) }, { offen = false; s.abonnieren(k, false) }, leadingIcon = { Symbolbild(Symbol.SCHLIESSEN, null) })
        }
    }
}

private const val FELDER = 5
private val IM_BILD = setOf(Knopf.FERNSEHER, Knopf.SPRACHE)

/** Was neben „Mehr“ in die Zeile passt und was darunter gehört; [Knopf.MAG] braucht zwei Felder. Was schon im Bild steht, kommt nur auf Wunsch dazu. */
fun knopfreihe(an: List<Knopf>, live: Boolean): Pair<List<Knopf>, List<Knopf>> {
    val moeglich = Knopf.entries.filter { !(live && it == Knopf.OFFLINE) }
    var platz = FELDER
    val zeile = an.filter { it in moeglich }.takeWhile { platz -= if (it == Knopf.MAG) 2 else 1; platz >= 0 }
    return zeile to moeglich.filter { it !in zeile && (it in an || it !in IM_BILD) }
}

@Composable
private fun Aktionen(v: Video, d: Details?, s: Steuerung) = Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
    val lang = { s.blatt = Blatt.Knoepfe }
    val dislikes by produceState<String?>(null, v.id) { value = null; value = sonstNull { s.quelle.dislikes(v.id) } }
    knopfreihe(s.einstellungen.knoepfe, v.live).first.forEach { k ->
        when (k) {
            Knopf.MAG -> {
                Aktion(d?.likes?.let { kurzzahl(it) } ?: stringResource(R.string.mag), { s.bewerten(v, Bewertung.MAG) }, lang, d?.bewertung == Bewertung.MAG) { Symbolbild(Symbol.MAG, stringResource(R.string.mag)) }
                Aktion(dislikes?.let { kurzzahl(it) }.orEmpty(), { s.bewerten(v, Bewertung.MAG_NICHT) }, lang, d?.bewertung == Bewertung.MAG_NICHT) { Symbolbild(Symbol.MAG_NICHT, stringResource(R.string.mag_nicht)) }
            }
            Knopf.OFFLINE -> OfflineKnopf(v, s)
            Knopf.TEMPO -> Aktion(tempoText(s.einstellungen.tempo), { s.druecken(k, v) }, lang) { Symbolbild(Symbol.TEMPO, stringResource(k.text)) }
            Knopf.TIMER -> { val an by s.spieler.schlaf.collectAsStateWithLifecycle(); Aktion(stringResource(R.string.timer_kurz), { s.druecken(k, v) }, lang, an != null) { Symbolbild(k.symbol, null) } }
            else -> Aktion(stringResource(k.text), { s.druecken(k, v) }, lang) { Symbolbild(k.symbol, null) }
        }
    }
    Aktion(stringResource(R.string.mehr), { s.blatt = Blatt.Mehrknoepfe(v) }, lang) { Symbolbild(Symbol.PUNKTE, null) }
}

val Knopf.symbol get() = when (this) {
    Knopf.MAG -> Symbol.MAG
    Knopf.OFFLINE -> Symbol.OFFLINE
    Knopf.MERKEN -> Symbol.MERKEN
    Knopf.TEILEN -> Symbol.TEILEN
    Knopf.FERNSEHER -> Symbol.FERNSEHER
    Knopf.SPRACHE -> Symbol.SPRACHE
    Knopf.TEMPO -> Symbol.TEMPO
    Knopf.TIMER -> Symbol.TIMER
}

fun Steuerung.druecken(k: Knopf, v: Video) {
    when (k) {
        Knopf.MAG -> bewerten(v, Bewertung.MAG)
        Knopf.OFFLINE -> blatt = Blatt.Speichern(v)
        Knopf.MERKEN -> mitKonto { blatt = Blatt.Merken(v) }
        Knopf.TEILEN -> teilen(v)
        Knopf.FERNSEHER -> blatt = Blatt.Fernseher
        Knopf.SPRACHE -> blatt = Blatt.Sprache
        Knopf.TEMPO -> blatt = Blatt.Tempo
        Knopf.TIMER -> blatt = Blatt.Timer
    }
}

/** Tippen speichert sofort in der zuletzt gewählten Qualität oder öffnet, was schon da ist; langes Tippen öffnet immer die Auswahl. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.OfflineKnopf(v: Video, s: Steuerung) {
    val alle by s.offline.videos.collectAsStateWithLifecycle()
    val o = alle[v.id]
    val text = when (o?.stand) {
        null, Ladestand.FERTIG -> stringResource(R.string.offline)
        Ladestand.LAEDT -> stringResource(R.string.prozent, (o.anteil * 100).toInt())
        Ladestand.WARTET -> stringResource(R.string.offline_wartet)
        Ladestand.FEHLER -> stringResource(R.string.nochmal)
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
            Ladestand.LAEDT -> CircularWavyProgressIndicator({ o.anteil }, Modifier.size(24.dp))
            Ladestand.FERTIG -> Symbolbild(Symbol.HAKEN, stringResource(R.string.offline_gespeichert))
            Ladestand.FEHLER -> Symbolbild(Symbol.ERNEUT, null)
            else -> Symbolbild(Symbol.OFFLINE, null)
        }
    }
}

/** Symbol über Text, alle gleich breit: So steht die ganze Zeile ohne Wischen da. */
@Composable
private fun RowScope.Aktion(text: String, klick: () -> Unit, lang: (() -> Unit)? = null, hervor: Boolean = false, bild: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides if (hervor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) {
        Column(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).combinedClickable(onLongClick = lang, onClick = klick).semantics { selected = hervor }.heightIn(min = 56.dp).padding(vertical = 8.dp),
            Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
        ) { bild(); Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
fun verlinkt(t: String, s: Steuerung, zeiten: Boolean = true): AnnotatedString {
    val primaer = MaterialTheme.colorScheme.primary
    return remember(t, primaer) {
        val stil = TextLinkStyles(SpanStyle(color = primaer, fontWeight = FontWeight.Medium))
        buildAnnotatedString {
            append(t)
            marken(t).filter { zeiten || it.url != null }.forEach { m ->
                val link = when {
                    m.url == null -> LinkAnnotation.Clickable("zeit", stil) { s.springen(m.abMs!!) }
                    else -> when (val l = linkAus(m.url)) {
                        null -> LinkAnnotation.Url(m.url, stil)
                        is Link.Zuvideo, is Link.Zukanal, is Link.Zuplaylist -> LinkAnnotation.Clickable("youtube", stil) { s.blatt = null; s.oeffnen(l) }
                    }
                }
                if (link is LinkAnnotation.Url) addLink(link, m.von, m.bis) else addLink(link as LinkAnnotation.Clickable, m.von, m.bis)
            }
        }
    }
}

@Composable
private fun Beschreibung(v: Video, w: Wiedergabe?, d: Details, s: Steuerung) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
    val abschnitte by s.spieler.abschnitte.collectAsStateWithLifecycle()
    val grau = MaterialTheme.colorScheme.onSurfaceVariant
    Text(listOfNotNull(d.aufrufe, d.datum).joinToString("\n"), color = grau, style = MaterialTheme.typography.bodyMedium)
    d.beschreibung?.let { Text(verlinkt(it, s), style = MaterialTheme.typography.bodyMedium) }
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

@Composable
private fun Kommentarkarte(k: Kommentar?, klick: () -> Unit) = Karte(klick) {
    Text(stringResource(R.string.kommentare), style = MaterialTheme.typography.titleSmall)
    if (k != null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Gesicht(k.bildUrl, 24.dp)
        Text(k.text, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Gesicht(url: String?, groesse: Dp) = AsyncImage(url, null, Modifier.size(groesse).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant), contentScale = ContentScale.Crop)

/** Auch für Antworten benutzt; lädt auf Knopfdruck weiter. */
@Composable
private fun Kommentarliste(schluessel: String, s: Steuerung, erste: Kommentare? = null) {
    val da = remember(schluessel) { mutableStateListOf<Kommentar>().apply { addAll(erste?.liste.orEmpty()) } }
    var weiter by remember(schluessel) { mutableStateOf(if (erste != null) erste.weiter else schluessel) }
    var holen by remember(schluessel) { mutableStateOf(erste == null) }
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
        Gesicht(k.bildUrl, 32.dp)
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
private fun Fernbedienung(tv: TvStand, v: Video, kapitel: List<Kapitel>, s: Steuerung, modifier: Modifier) = Box(modifier.background(Color.Black)) {
    val stelle = laufVon(tv, s).ms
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
                Zeitleiste(Lauf(stelle, tv.dauerMs), kapitel, emptyList(), null) { s.fernseher.springen(it) }
            }
        }
    }
}

/** Läuft weiter, während man stöbert; Antippen oder Hochziehen vergrößert. */
@Composable
fun MiniPlayer(w: Wiedergabe?, tv: TvStand?, s: Steuerung) {
    val v = tv?.video ?: w?.video ?: return
    val l = lauf(s.spieler.player)
    val spielt = tv?.spielt ?: l.spielt
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).clickable { s.gross = true }.pointerInput(Unit) {
        var weg = 0f
        detectVerticalDragGestures(onDragStart = { weg = 0f }) { c, dy -> c.consume(); weg += dy; if (weg < -24.dp.toPx()) s.gross = true }
    }, verticalAlignment = Alignment.CenterVertically) {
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
