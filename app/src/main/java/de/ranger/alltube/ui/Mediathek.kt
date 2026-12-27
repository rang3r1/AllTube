package de.ranger.alltube.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import de.ranger.alltube.R
import de.ranger.alltube.daten.FESTE_PLAETZE
import de.ranger.alltube.daten.Fundort
import de.ranger.alltube.daten.Mediathekteil
import de.ranger.alltube.daten.Mediathekteil.KANAELE
import de.ranger.alltube.daten.Mediathekteil.OFFLINE
import de.ranger.alltube.daten.Mediathekteil.PLAETZE
import de.ranger.alltube.daten.Mediathekteil.PLAYLISTS
import de.ranger.alltube.daten.Mediathekteil.SUCHEN
import de.ranger.alltube.daten.Mediathekteil.WEITERSEHEN
import de.ranger.alltube.daten.Ordnung
import de.ranger.alltube.daten.PLAETZE_AB_WERK
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.daten.Ziel
import de.ranger.alltube.daten.eigenes
import de.ranger.alltube.daten.geordnet
import de.ranger.alltube.daten.gleich
import de.ranger.alltube.daten.nutzbar
import de.ranger.alltube.daten.platziert
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Playlist
import de.ranger.alltube.quelle.Video

private val FILTER = listOf(null, PLAYLISTS, OFFLINE, KANAELE, SUCHEN)
/** So viel zeigt „Alles“ je Abschnitt, der Rest steht hinter dem Filter. */
private const val AUSZUG = 6
private const val VERLAUF_TIEFE = 600

/** Lieblinge und Angeheftetes vorn, dann die Abos. */
private fun Steuerung.eigeneKanaele(): List<Kanal> {
    val abos = aboKanaele.orEmpty()
    val vorn = einstellungen.lieblinge + einstellungen.angeheftet.filterIsInstance<Ziel.Kanalziel>().map { it.kanal }
    return (vorn.map { k -> abos.firstOrNull { it.id == k.id } ?: k } + abos).distinctBy { it.id }
}

/** Die eigenen und dazu angeheftete fremde. */
private fun Steuerung.allePlaylists(): List<Playlist> =
    (eigenePlaylists().eintraege.orEmpty().filterIsInstance<Playlist>() + einstellungen.angeheftet.filterIsInstance<Ziel.Playlistziel>().map { it.playlist }).distinctBy { it.id }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Mediathek(s: Steuerung) {
    var frage by rememberSaveable { mutableStateOf<String?>(null) }
    val f = frage
    if (f != null) return Eigensuche(f, s, { frage = null }) { frage = it }
    val e = s.einstellungen
    val raster = e.mediathekRaster
    val verlauf by s.verlauf.alle.collectAsStateWithLifecycle()
    val gespeichert by s.offline.videos.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<Mediathekteil?>(null) }
    var neu by remember { mutableStateOf(false) }
    val stand = s.eigenePlaylists()
    LaunchedEffect(stand) { if (stand.eintraege == null) stand.neu() }
    LaunchedEffect(s.angemeldet) { s.aboKanaeleLaden() }
    val angefangen = verlauf.values.filter { it.prozent < 95 }.sortedByDescending { it.zeit }.take(12).map { it.video }
    val playlists = s.allePlaylists().geordnet(e.ordnung, e.zuletztGeoeffnet) { it.titel }
    val offline = gespeichert.values.sortedByDescending { it.hinzu }.map { it.video }.geordnet(e.ordnung, verlauf.keys.toList()) { it.titel }
    val kanaele = s.eigeneKanaele().geordnet(e.ordnung, e.zuletztGeoeffnet) { it.name }
    val suchen = e.angeheftet.filterIsInstance<Ziel.Suchziel>()
    val plaetze = e.plaetze.nutzbar(s.angemeldet == true)
    BackHandler(filter != null) { filter = null }

    Kopfzeile(stringResource(R.string.mediathek), s) {
        IconButton({ frage = "" }) { Symbolbild(Symbol.SUCHE, stringResource(R.string.mediathek_durchsuchen)) }
        IconButton({ s.blatt = Blatt.Mediathek }) { Symbolbild(Symbol.STIFT, stringResource(R.string.mediathek_anpassen)) }
    }
    Chipreihe(FILTER, filter, { stringResource(it?.text ?: R.string.alles) }) { filter = it }
    PullToRefreshBox(stand.laedt && stand.eintraege != null, { stand.neu() }, Modifier.fillMaxSize()) {
        val gitter = key(filter) { rememberLazyGridState() }
        LazyVerticalGrid(GridCells.Adaptive(if (raster) 170.dp else 360.dp), Modifier.fillMaxSize(), gitter, PaddingValues(horizontal = if (raster) 4.dp else 0.dp, vertical = 8.dp)) {
            item(key = "oben", span = volleBreite) { Spacer(Modifier.height(1.dp)) }
            val einzeln = filter != null
            for (teil in filter?.let { listOf(it) } ?: e.mediathek) {
                fun <T> List<T>.auszug() = if (einzeln) this else take(AUSZUG)
                fun kopf(anzahl: Int = 0, aktion: @Composable () -> Unit = {}) = item(key = teil.name, span = volleBreite) {
                    if (einzeln) Ordnungszeile(teil, s, aktion) else Abschnittstitel(stringResource(teil.text)) {
                        aktion()
                        if (anzahl > AUSZUG) TextButton({ filter = teil }) { Text(stringResource(R.string.alle_zahl, anzahl)) }
                    }
                }
                fun leer(text: Int) { if (einzeln) item(key = "leer", span = volleBreite) { Hinweis(stringResource(text), modifier = Modifier.fillMaxWidth().padding(32.dp)) } }
                when (teil) {
                    WEITERSEHEN -> if (angefangen.isNotEmpty()) {
                        kopf()
                        item(key = "angefangen", span = volleBreite) { Box(Modifier.padding(bottom = 12.dp)) { Videoreihe(angefangen, s) } }
                    }
                    PLAETZE -> {
                        kopf { TextButton({ s.blatt = Blatt.Plaetze }) { Text(stringResource(R.string.aendern)) } }
                        if (plaetze.isNotEmpty()) item(key = "plaetze", span = volleBreite) { Platzreihe(plaetze, playlists, s) }
                    }
                    PLAYLISTS -> {
                        kopf(playlists.size) { if (s.angemeldet == true) IconButton({ neu = true }) { Symbolbild(Symbol.PLUS, stringResource(R.string.playlist_neu)) } }
                        // Was oben fest steht, muss im Auszug nicht noch einmal stehen
                        val hier = if (einzeln || PLAETZE !in e.mediathek) playlists else playlists.filter { p -> plaetze.none { it.gleich(Ziel.Playlistziel(p)) } }
                        items(hier.auszug(), key = { "p${it.id}" }, span = { GridItemSpan(if (raster) 1 else maxLineSpan) }) { p -> if (raster) Playlistkachel(p, s) else Playlistzeile(p, s) }
                        if (s.angemeldet == false) item(key = "konto", span = volleBreite) {
                            Hinweis(stringResource(R.string.mediathek_konto), stringResource(R.string.anmelden), Modifier.fillMaxWidth().padding(16.dp)) { s.gehe(Seite.KONTO) }
                        } else if (stand.eintraege == null) item(key = "laedt", span = volleBreite) {
                            if (stand.fehler) Hinweis(stringResource(R.string.liste_fehler), stringResource(R.string.erneut), Modifier.fillMaxWidth().padding(16.dp)) { stand.neu() }
                            else Laedt(Modifier.fillMaxWidth().heightIn(min = 72.dp))
                        } else if (playlists.isEmpty()) leer(R.string.liste_leer)
                    }
                    OFFLINE -> if (offline.isNotEmpty()) {
                        kopf(offline.size) { TextButton({ s.gehe(Seite.OFFLINE) }) { Text(stringResource(R.string.verwalten)) } }
                        items(offline.auszug(), key = { "o${it.id}" }) { v -> Videokarte(v, s, zeile = !raster, raster = raster) }
                    } else leer(R.string.offline_leer)
                    KANAELE -> if (kanaele.isNotEmpty()) {
                        kopf(kanaele.size)
                        items(kanaele.auszug(), key = { "k${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { Kanalzeile(it, s) }
                    } else leer(R.string.kanaele_keine)
                    SUCHEN -> if (suchen.isNotEmpty()) {
                        kopf(suchen.size)
                        items(suchen.auszug(), key = { "s${it.text}${it.filter}" }, span = { GridItemSpan(maxLineSpan) }) { z -> Zeile(z.symbol, z.text) { s.gehe(z) } }
                    } else leer(R.string.suchen_keine)
                }
            }
        }
    }
    if (neu) Texteingabe(stringResource(R.string.playlist_neu), "", { neu = false }) { n -> s.tun(danach = stand::neu) { s.quelle.playlistAnlegen(n, null) } }
}

@Composable
private fun Ordnungszeile(teil: Mediathekteil, s: Steuerung, aktion: @Composable () -> Unit) {
    val e = s.einstellungen
    var offen by remember { mutableStateOf(false) }
    if (teil != SUCHEN) Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            TextButton({ offen = true }) {
                Icon(Symbol.FILTER.bild, stringResource(R.string.sortieren), Modifier.padding(end = 8.dp).size(20.dp))
                Text(stringResource(e.ordnung.text))
            }
            DropdownMenu(offen, { offen = false }) { Ordnung.entries.forEach { DropdownMenuItem({ Text(stringResource(it.text)) }, { offen = false; e.ordnung = it }) } }
        }
        aktion()
        if (teil != KANAELE) IconButton({ e.mediathekRaster = !e.mediathekRaster }) {
            Symbolbild(if (e.mediathekRaster) Symbol.LISTE else Symbol.RASTER, stringResource(if (e.mediathekRaster) R.string.ansicht_liste else R.string.ansicht_raster))
        }
    }
}

@Composable
private fun Ziel.platzname(playlists: List<Playlist>) = when (this) {
    is Ziel.Playlistziel -> playlists.firstOrNull { it.id == playlist.id }?.titel ?: playlist.titel.ifEmpty { stringResource(if (playlist.id == "WL") R.string.spaeter else R.string.mag_liste) }
    else -> name
}

/** Zwei nebeneinander, auf breiten Bildschirmen alle vier. */
@Composable
private fun Platzreihe(plaetze: List<Ziel>, playlists: List<Playlist>, s: Steuerung) = BoxWithConstraints(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
    val spalten = if (maxWidth >= 600.dp) FESTE_PLAETZE else 2
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        plaetze.chunked(spalten).forEach { reihe ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                reihe.forEach { z -> key(z) { Platz(z, playlists, s, Modifier.weight(1f)) } }
                repeat(spalten - reihe.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Platz(z: Ziel, playlists: List<Playlist>, s: Steuerung, modifier: Modifier) {
    val gespeichert by s.offline.videos.collectAsStateWithLifecycle()
    val verlauf by s.verlauf.alle.collectAsStateWithLifecycle()
    var bilder = emptyList<Any?>()
    var zusatz = ""
    when (z) {
        is Ziel.Playlistziel -> {
            val p = playlists.firstOrNull { it.id == z.playlist.id }
            val inhalt = s.playlistinhalt(z.playlist.id)
            // Erst nach der Übersicht: Die Quelle arbeitet nacheinander
            val uebersicht = s.eigenePlaylists()
            val bereit = uebersicht.eintraege != null || uebersicht.fehler
            LaunchedEffect(inhalt, bereit, uebersicht.eintraege) { if (bereit && inhalt.eintraege == null) inhalt.neu() }
            bilder = inhalt.eintraege.orEmpty().filterIsInstance<Video>().map { it.bildUrl }.ifEmpty { listOfNotNull(p?.bildUrl) }
            zusatz = p?.zusatz.orEmpty().substringBefore(',')
        }
        is Ziel.Kanalziel -> bilder = listOfNotNull(s.eigeneKanaele().firstOrNull { it.id == z.kanal.id }?.bildUrl ?: z.kanal.bildUrl)
        is Ziel.Fest -> when (z.seite) {
            Seite.OFFLINE -> {
                bilder = gespeichert.values.sortedByDescending { it.hinzu }.map { s.offline.vorschau(it.video.id) ?: it.video.bildUrl }
                zusatz = pluralStringResource(R.plurals.videos_zahl, gespeichert.size, gespeichert.size)
            }
            Seite.VERLAUF -> bilder = verlauf.values.sortedByDescending { it.zeit }.map { it.video.bildUrl }.ifEmpty { s.kontoverlauf().eintraege.orEmpty().filterIsInstance<Video>().map { it.bildUrl } }
            else -> {}
        }
        is Ziel.Suchziel -> {}
    }
    Kachel(z.platzname(playlists), zusatz, bilder.take(FESTE_PLAETZE), z.symbol, modifier, { s.blatt = Blatt.Plaetze }) { s.gehe(z) }
}

/** Vier Bilder als Mosaik, sonst eines, sonst das [symbol]. */
@Composable
private fun Kachel(titel: String, zusatz: String, bilder: List<Any?>, symbol: Symbol, modifier: Modifier = Modifier, lang: (() -> Unit)? = null, klick: () -> Unit) = Column(
    modifier.clip(RoundedCornerShape(16.dp)).combinedClickable(onLongClickLabel = lang?.let { stringResource(R.string.aendern) }, onLongClick = lang, onClick = klick).padding(bottom = 4.dp),
    Arrangement.spacedBy(6.dp),
) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 10).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
        Icon(symbol.bild, null, Modifier.size(40.dp), MaterialTheme.colorScheme.primary)
        if (bilder.size == FESTE_PLAETZE) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            bilder.chunked(2).forEach { zeile ->
                Row(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) { zeile.forEach { AsyncImage(it, null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Crop) } }
            }
        } else bilder.firstOrNull()?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
    Texte(titel, zusatz, Modifier.padding(horizontal = 2.dp), 1)
}

@Composable
private fun Playlistkachel(p: Playlist, s: Steuerung) =
    Kachel(p.titel, p.zusatz.substringBefore(','), listOfNotNull(p.bildUrl), Symbol.MEDIATHEK, Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) { s.gehe(Ziel.Playlistziel(p)) }

@Composable
fun Mediathekblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.mediathek_anpassen), zu) {
    val e = s.einstellungen
    Erklaerung(stringResource(R.string.mediathek_anpassen_text))
    Reihenfolge(Mediathekteil.entries, e.mediathek) { e.mediathek = it }
    Zeile(Symbol.ANHEFTEN, stringResource(R.string.plaetze_belegen)) { s.blatt = Blatt.Plaetze }
}

/** Erst den Platz, dann das Ziel wählen, wie bei der Menüleiste. */
@Composable
fun Platzblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.mediathek_plaetze), zu) {
    val e = s.einstellungen
    val playlists = s.allePlaylists()
    var platz by remember { mutableStateOf<Int?>(null) }
    val p = platz
    if (p == null) {
        Erklaerung(stringResource(R.string.plaetze_text))
        e.plaetze.forEachIndexed { i, z ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Zeile(z.symbol, z.platzname(playlists)) { platz = i } }
                IconButton({ e.plaetze -= z }) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.entfernen, z.platzname(playlists))) }
            }
        }
        if (e.plaetze.size < FESTE_PLAETZE) Zeile(Symbol.PLUS, stringResource(R.string.platz_neu)) { platz = e.plaetze.size }
        TextButton({ e.plaetze = PLAETZE_AB_WERK }, Modifier.padding(horizontal = 12.dp)) { Text(stringResource(R.string.zuruecksetzen)) }
    } else {
        val wahl = listOf(Seite.OFFLINE, Seite.VERLAUF, Seite.ABOS).map { Ziel.Fest(it) } + e.angeheftet.filterIsInstance<Ziel.Suchziel>() +
            playlists.map { Ziel.Playlistziel(it.copy(zusatz = "", bildUrl = null)) } + s.eigeneKanaele().map { Ziel.Kanalziel(it.copy(zusatz = "", neu = false)) }
        wahl.forEach { z -> key(z) { Zeile(z.symbol, z.platzname(playlists), if (e.plaetze.any { it.gleich(z) }) "✓" else "") { e.plaetze = e.plaetze.platziert(p, z); platz = null } } }
    }
}

/** Sucht in Playlists, Offline, Kanälen und Verlauf zugleich. */
@Composable
private fun Eigensuche(frage: String, s: Steuerung, zu: () -> Unit, setzen: (String) -> Unit) {
    BackHandler(onBack = zu)
    val fokus = remember { FocusRequester() }
    // Zurück von einem Treffer soll die Tastatur nicht wieder aufgehen
    LaunchedEffect(Unit) { if (frage.isEmpty()) fokus.requestFocus() }
    val lokal by s.verlauf.alle.collectAsStateWithLifecycle()
    val gespeichert by s.offline.videos.collectAsStateWithLifecycle()
    val stand = s.eigenePlaylists()
    val fern = s.kontoverlauf()
    val geladen = fern.eintraege?.size ?: 0
    val sucht = frage.isNotBlank() && s.angemeldet == true && !fern.fehler && (fern.eintraege == null || fern.weiter != null && geladen < VERLAUF_TIEFE)
    LaunchedEffect(sucht, fern.laedt, geladen) { if (sucht && !fern.laedt) if (fern.eintraege == null) fern.neu() else fern.mehr() }
    LaunchedEffect(s.angemeldet) { if (stand.eintraege == null) stand.neu(); s.aboKanaeleLaden() }
    val verlauf = lokal.values.sortedByDescending { it.zeit }.map { it.video } + fern.eintraege.orEmpty().filterIsInstance<Video>()
    val treffer = eigenes(frage, s.allePlaylists(), gespeichert.values.map { it.video }, s.eigeneKanaele(), verlauf)
    var ganz by rememberSaveable(frage) { mutableStateOf<Fundort?>(null) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(zu) { Symbolbild(Symbol.ZURUECK, stringResource(R.string.zurueck)) }
        Suchfeld(frage, stringResource(R.string.mediathek_durchsuchen), Modifier.focusRequester(fokus), setzen)
    }
    if (frage.isBlank()) return Hinweis(stringResource(R.string.mediathek_suche_text), modifier = Modifier.fillMaxWidth().padding(32.dp))
    LazyColumn(Modifier.fillMaxSize()) {
        treffer.forEach { (ort, l) ->
            item(key = ort.name) { Abschnittstitel(stringResource(ort.text)) { if (l.size > 4 && ganz != ort) TextButton({ ganz = ort }) { Text(stringResource(R.string.alle_zahl, l.size)) } } }
            items(if (ganz == ort) l else l.take(4), key = { "$ort${it.id}" }) { x ->
                when (x) { is Video -> Videokarte(x, s, zeile = true); is Kanal -> Kanalzeile(x, s); is Playlist -> Playlistzeile(x, s) }
            }
        }
        val gestoert = s.angemeldet == true && (fern.fehler || stand.fehler)
        if (gestoert) item(key = "gestoert") {
            Hinweis(stringResource(R.string.mediathek_gestoert), stringResource(R.string.erneut), Modifier.fillMaxWidth().padding(16.dp)) {
                if (stand.fehler) stand.neu()
                if (fern.fehler) if (fern.eintraege == null) fern.neu() else fern.mehr()
            }
        } else if (sucht || treffer.isEmpty()) item(key = "stand") {
            Text(stringResource(if (sucht) R.string.verlauf_laeuft else R.string.keine_treffer), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item(key = "youtube") { Zeile(Symbol.SUCHE, stringResource(R.string.auf_youtube, frage.trim())) { s.gehe(Ziel.Suchziel(frage.trim())) } }
    }
}
