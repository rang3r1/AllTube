package de.ranger.alltube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import de.ranger.alltube.R
import de.ranger.alltube.daten.Ansicht
import de.ranger.alltube.daten.Ziel
import de.ranger.alltube.offline.Ladestand
import de.ranger.alltube.quelle.Eintrag
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Playlist
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.CancellationException

/** Schwarz halbdurchsichtig mit Weiß darauf bleibt auf jedem Vorschaubild lesbar. */
@Composable
fun Bildmarke(modifier: Modifier = Modifier, farbe: Color = Color.Black.copy(alpha = .75f), inhalt: @Composable () -> Unit) =
    Box(modifier.padding(6.dp).background(farbe, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp)) { inhalt() }

@Composable
private fun Bildtext(text: String) = Text(text, color = Color.White, style = MaterialTheme.typography.labelSmall)

@Composable
fun Vorschau(video: Video, s: Steuerung, modifier: Modifier = Modifier) {
    val gespeichert by s.offline.videos.collectAsStateWithLifecycle()
    val verlauf by s.verlauf.alle.collectAsStateWithLifecycle()
    val o = gespeichert[video.id]
    Box(modifier.aspectRatio(16f / 9).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        AsyncImage(remember(video.id, o?.stand) { s.offline.vorschau(video.id) ?: video.bildUrl }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        when (o?.stand) {
            Ladestand.FERTIG -> Bildmarke(Modifier.align(Alignment.BottomStart), MaterialTheme.colorScheme.primary) {
                Icon(Symbol.HAKEN.bild, stringResource(R.string.offline_gespeichert), Modifier.size(14.dp), MaterialTheme.colorScheme.onPrimary)
            }
            Ladestand.LAEDT -> Bildmarke(Modifier.align(Alignment.BottomStart)) { Bildtext(stringResource(R.string.prozent, (o.anteil * 100).toInt())) }
            else -> {}
        }
        when {
            video.live -> Bildmarke(Modifier.align(Alignment.BottomEnd), Color(0xFFC4001A)) { Bildtext(stringResource(R.string.live)) }
            video.geplant -> Bildmarke(Modifier.align(Alignment.BottomEnd)) { Bildtext(stringResource(R.string.geplant)) }
            video.short -> Bildmarke(Modifier.align(Alignment.BottomEnd)) { Bildtext(stringResource(R.string.kurzvideo)) }
            video.dauerMs > 0 -> Bildmarke(Modifier.align(Alignment.BottomEnd)) { Bildtext(dauer(video.dauerMs)) }
        }
        val gesehen = verlauf[video.id]?.prozent ?: video.gesehen
        if (gesehen > 2) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = .4f))) {
            Box(Modifier.fillMaxWidth(gesehen / 100f).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        }
    }
}

/** Auf Wunsch der sachliche Titel aus DeArrow statt des reißerischen. */
@Composable
fun titel(video: Video, s: Steuerung): String {
    if (!s.einstellungen.sachtitel) return video.titel
    return produceState(video.titel, video.id) {
        try { s.quelle.sachtitel(video.id)?.takeIf { it.isNotBlank() }?.let { value = it } } catch (e: CancellationException) { throw e } catch (_: Exception) {}
    }.value
}

/** [zeile]: Bild links statt oben, für dichte Listen. Langes Tippen und die drei Punkte öffnen dasselbe Blatt. */
@Composable
fun Videokarte(video: Video, s: Steuerung, zeile: Boolean = false, raster: Boolean = false, zusatz: String = video.zusatz, liste: Listenstand? = null, playlist: Playlist? = null, klick: () -> Unit = { s.spielen(video) }) {
    val auf = { s.blatt = Blatt.Aktionen(video, liste, playlist) }
    val m = Modifier.fillMaxWidth().combinedClickable(onLongClickLabel = stringResource(R.string.aktionen), onLongClick = auf, onClick = klick)
    val punkte = @Composable { IconButton(auf) { Symbolbild(Symbol.MENU, stringResource(R.string.aktionen_zu, video.titel), Modifier.size(20.dp)) } }
    if (zeile) Row(m.padding(start = 12.dp, top = 6.dp, bottom = 6.dp), Arrangement.spacedBy(12.dp)) {
        Vorschau(video, s, Modifier.width(160.dp))
        Texte(titel(video, s), zusatz, Modifier.weight(1f), 3)
        punkte()
    } else if (raster) Column(m.padding(start = 8.dp, end = 8.dp, bottom = 12.dp), Arrangement.spacedBy(6.dp)) {
        // Ohne drei Punkte, dafür reicht der Platz nicht; langes Tippen öffnet dasselbe
        Vorschau(video, s, Modifier.fillMaxWidth())
        Texte(titel(video, s), zusatz, Modifier, 2)
    } else Column(m.padding(bottom = 12.dp)) {
        Vorschau(video, s, Modifier.padding(horizontal = 12.dp).fillMaxWidth())
        Row(Modifier.padding(start = 12.dp, top = 8.dp)) { Texte(titel(video, s), zusatz, Modifier.weight(1f), 2); punkte() }
    }
}

@Composable
internal fun Texte(titel: String, zusatz: String, modifier: Modifier, zeilen: Int) = Column(modifier, Arrangement.spacedBy(3.dp)) {
    Text(titel, style = MaterialTheme.typography.titleSmall, maxLines = zeilen, overflow = TextOverflow.Ellipsis)
    if (zusatz.isNotEmpty()) Text(zusatz, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Kanalbild(k: Kanal, groesse: Dp) = Box {
    AsyncImage(k.bildUrl, null, Modifier.size(groesse).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop)
    if (k.neu) Box(Modifier.align(Alignment.BottomEnd).size(groesse / 4).background(MaterialTheme.colorScheme.background, CircleShape).padding(2.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
}

/** Kanal mit Stern für die Lieblinge. */
@Composable
fun Kanalzeile(k: Kanal, s: Steuerung) = Row(
    Modifier.fillMaxWidth().clickable { s.kanal(k) }.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
) {
    Kanalbild(k, 52.dp)
    Texte(k.name, k.zusatz, Modifier.weight(1f), 1)
    Stern(k, s)
}

@Composable
fun Stern(k: Kanal, s: Steuerung) {
    val an = s.einstellungen.istLiebling(k.id)
    IconButton({ s.liebling(k) }) {
        Icon((if (an) Symbol.STERN else Symbol.STERN_LEER).bild, stringResource(if (an) R.string.liebling_entfernen else R.string.liebling_machen, k.name), tint = if (an) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Playlistzeile(p: Playlist, s: Steuerung) = Row(Modifier.fillMaxWidth().clickable { s.gehe(Ziel.Playlistziel(p)) }.padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Box(Modifier.width(120.dp).aspectRatio(16f / 9).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        AsyncImage(p.bildUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Bildmarke(Modifier.align(Alignment.BottomEnd)) { Icon(Symbol.MEDIATHEK.bild, null, Modifier.size(14.dp), Color.White) }
    }
    Texte(p.titel, p.zusatz, Modifier.weight(1f), 2)
}

val volleBreite: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/**
 * Liste mit Nachladen beim Scrollen und Ziehen zum Auffrischen; auf breiten Bildschirmen mehrere Spalten.
 * Bei wenigen Treffern lädt sie [vonSelbst] Einträge allein nach, je Tipp auf „Mehr laden“ noch einmal so viele. [zeile] erzwingt die Liste, sonst gilt die Ansicht aus den Einstellungen. [alles] zeigt auch, was die Einstellungen sonst ausblenden, etwa im Verlauf. [kopf] scrollt mit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Eintragsliste(
    stand: Listenstand, s: Steuerung, leer: String = stringResource(R.string.liste_leer), zeile: Boolean = false, alles: Boolean = false, playlist: Playlist? = null, vonSelbst: Int = 100, wenig: String = stringResource(R.string.wenig_treffer),
    nur: (Eintrag) -> Boolean = { true }, ohneNetz: @Composable () -> Unit = { Hinweis(stringResource(R.string.liste_fehler), stringResource(R.string.erneut)) { stand.neu() } },
    klick: ((Video, List<Video>) -> Unit)? = null, kopf: LazyGridScope.() -> Unit = {},
) {
    LaunchedEffect(stand) { if (stand.eintraege == null) stand.neu() }
    val roh = stand.eintraege
    var grenze by remember(stand, vonSelbst) { mutableIntStateOf(vonSelbst) }
    val ansicht = if (zeile) Ansicht.LISTE else s.einstellungen.ansicht
    if (roh == null) return if (stand.fehler) ohneNetz() else Laedt()
    val da = roh.filter { (alles || s.sichtbar(it)) && nur(it) }
    PullToRefreshBox(stand.laedt && stand.weiter == null, { stand.neu() }, Modifier.fillMaxSize()) {
        LazyVerticalGrid(GridCells.Adaptive(when (ansicht) { Ansicht.LISTE -> 360.dp; Ansicht.RASTER -> 170.dp; Ansicht.GROSS -> 320.dp }), Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp, horizontal = if (ansicht == Ansicht.RASTER) 4.dp else 0.dp)) {
            // Die Liste hält an ihrem obersten Eintrag fest; ohne diesen Anker schöbe sich ein später geladener Kopf nach oben aus dem Bild
            item(key = "oben", span = volleBreite) { Spacer(Modifier.height(1.dp)) }
            kopf()
            items(da, key = { it.id }, contentType = { it::class }, span = { if (it is Video) GridItemSpan(1) else GridItemSpan(maxLineSpan) }) { e ->
                when (e) {
                    is Video -> Videokarte(e, s, ansicht == Ansicht.LISTE, ansicht == Ansicht.RASTER, liste = stand, playlist = playlist) { klick?.invoke(e, da.filterIsInstance<Video>()) ?: s.spielen(e) }
                    is Kanal -> Kanalzeile(e, s)
                    is Playlist -> Playlistzeile(e, s)
                }
            }
            if (stand.weiter != null) item(key = "weiter", span = volleBreite) {
                // Verwirft ein Filter fast alles, stünde dieser Eintrag immer im Bild und lüde endlos weiter
                val vonHand = roh.size > grenze && da.size < 6
                LaunchedEffect(stand.weiter, vonHand) { if (!vonHand) stand.mehr() }
                if (vonHand && !stand.laedt) Hinweis(wenig, stringResource(R.string.mehr_laden), Modifier.fillMaxWidth().padding(16.dp)) { grenze = roh.size + vonSelbst }
                else if (stand.fehler) Hinweis(stringResource(R.string.liste_fehler), stringResource(R.string.erneut), Modifier.fillMaxWidth().padding(16.dp)) { stand.mehr() } else Laedt(Modifier.fillMaxWidth().heightIn(min = 72.dp))
            } else if (da.isEmpty()) item(key = "leer", span = volleBreite) { Hinweis(leer, modifier = Modifier.fillMaxWidth().padding(32.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Laedt(modifier: Modifier = Modifier.fillMaxSize()) = Box(modifier, Alignment.Center) { LoadingIndicator(Modifier.size(56.dp)) }

/** Leere oder gescheiterte Seite: was ist, und was man tun kann. */
@Composable
fun Hinweis(text: String, knopf: String? = null, modifier: Modifier = Modifier.fillMaxSize().padding(32.dp), aktion: () -> Unit = {}) =
    Column(modifier, Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (knopf != null) Button(aktion) { Text(knopf) }
    }

@Composable
fun Abschnittstitel(text: String, modifier: Modifier = Modifier, aktion: @Composable () -> Unit = {}) =
    Row(modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        aktion()
    }
