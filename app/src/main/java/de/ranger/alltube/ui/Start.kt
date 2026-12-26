package de.ranger.alltube.ui

import java.time.LocalDate
import de.ranger.alltube.daten.tipp
import de.ranger.alltube.daten.Tipp
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ranger.alltube.R
import de.ranger.alltube.daten.Ansicht
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.daten.Startknopf
import de.ranger.alltube.daten.Startthema
import de.ranger.alltube.daten.alsSucheTauglich
import de.ranger.alltube.daten.imAbofeed
import de.ranger.alltube.daten.startknoepfe
import de.ranger.alltube.daten.zeigt
import de.ranger.alltube.quelle.Eintrag
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Video

/** Weicht beim Scrollen nach oben und kommt beim Zurückscrollen sofort wieder. */
private class Weichkopf : NestedScrollConnection {
    var hoehe = 0
    var weg by mutableFloatStateOf(0f)
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val vorher = weg
        weg = (weg - available.y).coerceIn(0f, hoehe.toFloat())
        return Offset(0f, vorher - weg)
    }
}

@Composable
fun Start(s: Steuerung) {
    if (s.angemeldet == null) return Laedt()
    val e = s.einstellungen
    val knoepfe = startknoepfe(e.themen, s.themen.map { it.titel }, e.youtubeAus, s.angemeldet == true, e.lieblinge.isNotEmpty())
    val k = knoepfe.firstOrNull { it.schluessel == s.startwahl } ?: knoepfe.first()
    val stand = s.startliste(k)
    // Erst wenn die Liste da ist: Die Quelle arbeitet nacheinander, die Themen hielten sie sonst auf
    LaunchedEffect(stand.eintraege != null, s.themenVeraltet, e.themen) { if (stand.eintraege != null && Startthema.Youtube in e.themen) s.themenLaden() }
    if (k.thema is Startthema.Gruppe) LaunchedEffect(s.angemeldet) { s.aboKanaeleLaden() }
    // Für den Ring genügt der Abo-Feed; jeden Kanal abzufragen, hielte die Startseite auf
    val lieblinge = if (e.lieblinge.isEmpty()) null else if (s.angemeldet == true) s.abovideos() else s.lieblingsvideos()
    LaunchedEffect(lieblinge) { if (lieblinge?.eintraege == null) lieblinge?.neu() }
    val kopf = remember { Weichkopf() }
    Column(Modifier.fillMaxSize().nestedScroll(kopf)) {
        if (e.lieblinge.isNotEmpty()) Box(Modifier.clipToBounds().layout { m, c ->
            val p = m.measure(c)
            kopf.hoehe = p.height
            layout(p.width, (p.height - kopf.weg.toInt()).coerceAtLeast(0)) { p.place(0, -kopf.weg.toInt()) }
        }) { Lieblingsleiste(lieblinge?.eintraege.orEmpty().filterIsInstance<Video>(), s) }
        val zeile = rememberLazyListState()
        LaunchedEffect(k.schluessel) {
            val sicht = zeile.layoutInfo
            if (sicht.visibleItemsInfo.none { it.key == k.schluessel && it.offset >= 0 && it.offset + it.size <= sicht.viewportEndOffset }) zeile.animateScrollToItem(knoepfe.indexOf(k))
        }
        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            LazyRow(Modifier.weight(1f), zeile, contentPadding = PaddingValues(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                items(knoepfe, key = { it.schluessel }) { Themenknopf(it, it == k, s) }
                item(key = "neu") { IconButton({ s.blatt = Blatt.Thema() }) { Symbolbild(Symbol.PLUS, stringResource(R.string.thema_neu)) } }
                item(key = "anpassen") { IconButton({ s.blatt = Blatt.Themen }) { Symbolbild(Symbol.STIFT, stringResource(R.string.themen_anpassen)) } }
            }
            Lupe(s)
        }
        val update by s.updates.stand.collectAsStateWithLifecycle()
        val nur: (Eintrag) -> Boolean = when (val t = k.thema) { is Startthema.Eigen -> { x -> x is Video }; is Startthema.Gruppe -> t::zeigt; else -> { _ -> true } }
        val gruppe = k.thema is Startthema.Gruppe
        Eintragsliste(stand, s, nur = nur, vonSelbst = if (gruppe) 600 else 100, wenig = stringResource(if (gruppe) R.string.abos_durchsucht else R.string.wenig_treffer, stand.eintraege?.size ?: 0), ohneNetz = { OhneNetz(s) { stand.neu() } }) {
            update?.let { u ->
                item(key = "update", span = volleBreite) {
                    Hinweiskarte(stringResource(R.string.update_titel, u.update.version), u.prozent?.let { stringResource(R.string.prozent, it) } ?: if (u.fehler) stringResource(R.string.update_fehler) else u.update.hinweise, stringResource(R.string.update_laden)) { s.updates.laden() }
                }
            }
            if (s.angemeldet == false) item(key = "konto", span = volleBreite) { Hinweiskarte(stringResource(R.string.konto_aus), stringResource(R.string.hilfe_konto), stringResource(R.string.anmelden)) { s.gehe(Seite.KONTO) } }
            if (k == knoepfe.first()) {
                item(key = "weitersehen", span = volleBreite) { Weitersehen(s) }
                if (s.angemeldet == true && update == null) item(key = "tipp", span = volleBreite) { Tippkarte(s) }
            }
        }
    }
}

private fun Steuerung.startliste(k: Startknopf): Listenstand = when (val t = k.thema) {
    is Startthema.Fest -> bereich(t.bereich)
    is Startthema.Eigen -> liste("thema:${t.text}:${t.filter}") { quelle.suche(t.text, t.filter) }
    is Startthema.Gruppe -> if (t.imAbofeed(angemeldet == true, aboKanaele)) abovideos() else liste("gruppe:${t.kanaele.map { it.id }}") { quelle.neuesVon(t.kanaele) }
    Startthema.Lieblinge -> lieblingsvideos()
    Startthema.Youtube -> themenliste(k.youtube.orEmpty())
}

@Composable
fun Startthema.anzeige(): String = when (this) {
    is Startthema.Fest -> stringResource(bereich.text)
    is Startthema.Benannt -> name
    Startthema.Lieblinge -> stringResource(R.string.lieblinge)
    Startthema.Youtube -> stringResource(R.string.themen_youtube)
}

/** Aussehen eines FilterChip, aber mit Menü bei langem Tippen, das der nicht kann. */
@Composable
private fun Themenknopf(k: Startknopf, an: Boolean, s: Steuerung) {
    var menue by remember { mutableStateOf(false) }
    val e = s.einstellungen
    val farben = MaterialTheme.colorScheme
    val form = RoundedCornerShape(8.dp)
    Box {
        Surface(
            Modifier.clip(form).combinedClickable(onLongClickLabel = stringResource(R.string.aktionen), onLongClick = { menue = true }) { s.startwahl = k.schluessel }.semantics { selected = an },
            form, if (an) farben.secondaryContainer else Color.Transparent, if (an) farben.onSecondaryContainer else farben.onSurfaceVariant, border = if (an) null else BorderStroke(1.dp, farben.outlineVariant),
        ) {
            Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp), Alignment.Center) { Text(k.youtube ?: k.thema.anzeige(), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
        }
        DropdownMenu(menue, { menue = false }) {
            @Composable fun Punkt(text: Int, tun: () -> Unit) = DropdownMenuItem({ Text(stringResource(text)) }, { menue = false; tun() })
            val t = k.thema
            val yt = k.youtube
            if (t is Startthema.Benannt) Punkt(R.string.bearbeiten) { s.bearbeiten(t) }
            if (yt != null) {
                if (alsSucheTauglich(yt)) Punkt(R.string.thema_behalten) { s.themaAnlegen(Startthema.Eigen(yt, yt)) }
                Punkt(R.string.ausblenden) { e.youtubeThema(yt, false); s.hinweis(R.string.thema_ausgeblendet) }
            } else if (t in e.themen) Punkt(R.string.von_start_entfernen) { e.themen -= t }
            Punkt(R.string.themen_anpassen) { s.blatt = Blatt.Themen }
        }
    }
}

@Composable
fun Lupe(s: Steuerung) = IconButton({ s.gehe(Seite.SUCHE) }) { Symbolbild(Symbol.SUCHE, stringResource(R.string.suche)) }

/** Ein Tipp schaltet reihum weiter. */
@Composable
fun Ansichtsknopf(s: Steuerung) {
    val e = s.einstellungen
    val name = stringResource(e.ansicht.text)
    IconButton({ e.ansicht = Ansicht.entries[(e.ansicht.ordinal + 1) % Ansicht.entries.size] }, Modifier.semantics { stateDescription = name }) {
        Symbolbild(when (e.ansicht) { Ansicht.LISTE -> Symbol.LISTE; Ansicht.RASTER -> Symbol.RASTER; Ansicht.GROSS -> Symbol.GROSS }, stringResource(R.string.ansicht))
    }
}

/** Ein Ring heißt: Das neueste Video ist weder gesehen noch wurde der Kanal seitdem angetippt. */
@Composable
private fun Lieblingsleiste(neueste: List<Video>, s: Steuerung) {
    val e = s.einstellungen
    val verlauf by s.verlauf.alle.collectAsStateWithLifecycle()
    LaunchedEffect(s.angemeldet) { s.aboKanaeleLaden() }
    fun neues(k: Kanal) = neueste.firstOrNull { it.kanalId == k.id && !it.geplant }?.takeIf { (verlauf[it.id]?.prozent ?: it.gesehen) == 0 && it.id !in e.angeschaut }
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp)) {
        items(e.lieblinge.sortedByDescending { neues(it) != null }, key = { it.id }) { l ->
            val k = (s.aboKanaele?.firstOrNull { it.id == l.id } ?: l).copy(neu = false)
            val neu = neues(l)
            val beschreibung = if (neu != null) stringResource(R.string.neues_video) else ""
            Column(
                Modifier.width(76.dp).clip(RoundedCornerShape(12.dp)).clickable { neu?.let { e.angeschaut = (e.angeschaut + it.id).takeLast(200) }; s.kanal(k) }.semantics { stateDescription = beschreibung }.padding(4.dp),
                Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.border(3.dp, if (neu != null) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape).padding(5.dp)) { Kanalbild(k, 48.dp) }
                Text(k.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Tippkarte(s: Steuerung) {
    val e = s.einstellungen
    val verlauf by s.verlauf.alle.collectAsStateWithLifecycle()
    val heute = LocalDate.now().toEpochDay().toInt()
    val t = tipp(e, verlauf.values, heute) ?: return
    val (titel, text, ja) = when (t) {
        is Tipp.Liebling -> Triple(stringResource(R.string.tipp_liebling, t.kanal.name), R.string.tipp_liebling_text, R.string.tipp_liebling_ja)
        Tipp.Gesten -> Triple(stringResource(R.string.tipp_gesten), R.string.gesten_text, R.string.ausprobieren)
        Tipp.Thema -> Triple(stringResource(R.string.tipp_thema), R.string.tipp_thema_text, R.string.thema_neu)
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), Arrangement.spacedBy(6.dp)) {
            Text(titel, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    e.tippErledigt(t.art, heute)
                    when (t) { is Tipp.Liebling -> s.liebling(t.kanal); Tipp.Gesten -> s.gehe(Seite.GESTEN); Tipp.Thema -> s.blatt = Blatt.Thema() }
                }) { Text(stringResource(ja)) }
                TextButton({ e.tippErledigt(t.art, heute) }) { Text(stringResource(R.string.nein_danke)) }
            }
        }
    }
}

/** Zuletzt angefangenes Video als schmale Zeile; Wischen räumt es weg. */
@Composable
private fun Weitersehen(s: Steuerung) {
    val verlauf by s.verlauf.alle.collectAsStateWithLifecycle()
    val spielt by s.spieler.stand.collectAsStateWithLifecycle()
    val g = verlauf.values.maxByOrNull { it.zeit }?.takeIf { s.verlauf.stelle(it.video.id) > 0 && it.video.id != s.einstellungen.weggewischt && it.video.id != spielt?.video?.id } ?: return
    val weg = { s.einstellungen.weggewischt = g.video.id }
    val wegText = stringResource(R.string.wegraeumen)
    val form = RoundedCornerShape(12.dp)
    key(g.video.id) {
        SwipeToDismissBox(rememberSwipeToDismissBoxState(), {}, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp), onDismiss = { weg() }) {
            Row(
                Modifier.fillMaxWidth().clip(form).background(MaterialTheme.colorScheme.surfaceVariant).clickable { s.spielen(g.video) }.semantics { customActions = listOf(CustomAccessibilityAction(wegText) { weg(); true }) }.padding(8.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                Vorschau(g.video, s, Modifier.width(96.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.weitersehen_noch, ((g.video.dauerMs - g.positionMs) / 60_000).toInt().coerceAtLeast(1)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(titel(g.video, s), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Symbolbild(Symbol.SPIELEN, null)
            }
        }
    }
}
