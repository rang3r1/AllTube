package de.ranger.alltube.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ranger.alltube.R
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.daten.Ziel
import de.ranger.alltube.daten.wert
import de.ranger.alltube.offline.Ladestand
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Eintrag
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Kanalsortierung
import de.ranger.alltube.quelle.Liste
import de.ranger.alltube.quelle.Reiter
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.CancellationException

/** Waagerechte Auswahl; langes Tippen gibt es dafür nicht, Anpassen steht am Ende. */
@Composable
fun <T> Chipreihe(werte: List<T>, aktiv: T?, name: @Composable (T) -> String, ende: (@Composable () -> Unit)? = null, wahl: (T) -> Unit) =
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        items(werte) { FilterChip(it == aktiv, { wahl(it) }, { Text(name(it)) }) }
        if (ende != null) item { ende() }
    }

private fun Steuerung.bereich(b: Bereich) = liste(b.name) { quelle.bereich(b) }
private fun Steuerung.lieblingsvideos() = liste("lieblinge") {
    // Mit Konto sind Lieblinge abonniert, der Abo-Feed ist dann der schnellere Weg
    val ausAbos = if (quelle.angemeldet()) quelle.abos().videos.filter { einstellungen.istLiebling(it.kanalId) } else emptyList()
    if (ausAbos.isNotEmpty()) Liste(ausAbos) else quelle.neuesVon(einstellungen.lieblinge.map { it.id })
}

@Composable
fun Bereichsliste(b: Bereich, s: Steuerung) = Eintragsliste(s.bereich(b), s, ohneNetz = { OhneNetz(s) { s.bereich(b).neu() } })

/** Ohne Verbindung hilft nur, was schon auf dem Handy liegt. */
@Composable
private fun OhneNetz(s: Steuerung, erneut: () -> Unit) {
    val alle by s.offline.videos.collectAsStateWithLifecycle()
    val da = alle.values.filter { it.stand == Ladestand.FERTIG }.sortedByDescending { it.hinzu }
    if (s.netz() || da.isEmpty()) return Hinweis(stringResource(if (s.netz()) R.string.liste_fehler else R.string.kein_netz_leer), stringResource(R.string.erneut), aktion = erneut)
    LazyColumn(Modifier.fillMaxSize()) {
        item { Abschnittstitel(stringResource(R.string.kein_netz)) { TextButton(erneut) { Text(stringResource(R.string.erneut)) } } }
        items(da, key = { it.video.id }) { Videokarte(it.video, s, zeile = true, zusatz = it.standText()) }
    }
}

@Composable
fun Start(s: Steuerung) {
    val chips = s.einstellungen.chips.filter { it != Bereich.FUER_DICH || s.angemeldet != false }.ifEmpty { listOf(Bereich.NACHRICHTEN) }
    var gewaehlt by rememberSaveable { mutableStateOf<String?>(null) }
    val b = wert<Bereich>(gewaehlt)?.takeIf { it in chips } ?: chips.first()
    val update by s.updates.stand.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Chipreihe(chips, b, { stringResource(it.text) }, { IconButton({ s.blatt = Blatt.Chips }) { Symbolbild(Symbol.STIFT, stringResource(R.string.chips_anpassen)) } }) { gewaehlt = it.name }
    }
    if (s.angemeldet == null) return Laedt()
    val lieblinge = if (s.einstellungen.lieblinge.isEmpty()) null else s.lieblingsvideos()
    LaunchedEffect(lieblinge) { if (lieblinge?.eintraege == null) lieblinge?.neu() }
    val neu = lieblinge?.eintraege.orEmpty().filterIsInstance<Video>().filter { s.gesehen(it) == 0 && !it.geplant }.take(10)
    Eintragsliste(s.bereich(b), s, ohneNetz = { OhneNetz(s) { s.bereich(b).neu() } }) {
        update?.let { u ->
            item(key = "update", span = volleBreite) {
                Hinweiskarte(stringResource(R.string.update_titel, u.update.version), u.prozent?.let { stringResource(R.string.prozent, it) } ?: if (u.fehler) stringResource(R.string.update_fehler) else u.update.hinweise, stringResource(R.string.update_laden)) { s.updates.laden() }
            }
        }
        if (s.angemeldet == false) item(key = "konto", span = volleBreite) { Hinweiskarte(stringResource(R.string.konto_aus), stringResource(R.string.hilfe_konto), stringResource(R.string.anmelden)) { s.gehe(Seite.KONTO) } }
        if (neu.isNotEmpty() && b == chips.first()) item(key = "lieblinge", span = volleBreite) {
            Column(Modifier.padding(bottom = 12.dp)) {
                Abschnittstitel(stringResource(R.string.neues_lieblinge)) { TextButton({ s.gehe(Seite.ABOS) }) { Text(stringResource(R.string.alle)) } }
                Videoreihe(neu, s)
            }
        }
    }
}

@Composable
private fun Videoreihe(videos: List<Video>, s: Steuerung) = LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    items(videos, key = { it.id }) { v ->
        Column(Modifier.width(200.dp).clickable { s.spielen(v) }) {
            Vorschau(v, s, Modifier.fillMaxWidth())
            Text(titel(v, s), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            v.kanal?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
fun Hinweiskarte(titel: String, text: String, knopf: String, aktion: () -> Unit) = Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Text(titel, style = MaterialTheme.typography.titleMedium)
        if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis)
        Button(aktion) { Text(knopf) }
    }
}

private enum class Abofilter(val text: Int) { ALLE(R.string.alle), LIEBLINGE(R.string.lieblinge), HEUTE(R.string.heute), UNGESEHEN(R.string.ungesehen), LIVE(R.string.live) }
// shortcut: YouTube nennt das Alter nur als Text; erkannt werden die beiden Sprachen der App
private val HEUTIG = Regex("sekunde|minute|stunde|second|hour", RegexOption.IGNORE_CASE)

@Composable
fun Abos(s: Steuerung) {
    var f by rememberSaveable { mutableStateOf(Abofilter.ALLE) }
    val lieblinge = s.einstellungen.lieblinge
    LaunchedEffect(s.angemeldet) { s.aboKanaeleLaden() }
    Kopfzeile(stringResource(R.string.abos_titel), s)
    if (s.angemeldet == null) return Laedt()
    if (s.angemeldet == false && lieblinge.isEmpty()) return Hinweis(stringResource(R.string.abos_leer), stringResource(R.string.anmelden)) { s.gehe(Seite.KONTO) }
    val abos = s.aboKanaele.orEmpty()
    val kanaele = lieblinge.map { l -> abos.firstOrNull { it.id == l.id } ?: l } + abos.filter { a -> lieblinge.none { it.id == a.id } }.sortedByDescending { it.neu }
    var alleKanaele by rememberSaveable { mutableStateOf(false) }
    if (alleKanaele) return LazyColumn(Modifier.fillMaxSize()) {
        item { Abschnittstitel(stringResource(R.string.alle_kanaele)) { TextButton({ alleKanaele = false }) { Text(stringResource(R.string.fertig)) } } }
        items(kanaele, key = { it.id }) { Kanalzeile(it, s) }
    }
    val nurLieblinge = f == Abofilter.LIEBLINGE || s.angemeldet == false
    val stand = if (nurLieblinge) s.lieblingsvideos() else s.liste("abos") { s.quelle.abos() }
    val filter: (Eintrag) -> Boolean = { e ->
        e !is Video || when (f) {
            Abofilter.ALLE, Abofilter.LIEBLINGE -> true
            Abofilter.HEUTE -> e.live || HEUTIG.containsMatchIn(e.zusatz)
            Abofilter.UNGESEHEN -> s.gesehen(e) == 0 && !e.geplant
            Abofilter.LIVE -> e.live
        }
    }
    Eintragsliste(stand, s, stringResource(if (nurLieblinge && lieblinge.isEmpty()) R.string.lieblinge_leer else R.string.abos_nichts), nur = filter) {
        item(key = "kanaele", span = volleBreite) {
            LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) {
                items(kanaele.take(30), key = { it.id }) { k ->
                    Column(Modifier.width(76.dp).clickable { s.kanal(k) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Kanalbild(k, 56.dp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (s.einstellungen.istLiebling(k.id)) Text("★", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(k.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                }
                item { TextButton({ alleKanaele = true }, Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.alle)) } }
            }
        }
        item(key = "filter", span = volleBreite) { Chipreihe(Abofilter.entries, f, { stringResource(it.text) }) { f = it } }
    }
}

@Composable
fun Mediathek(s: Steuerung) {
    val verlauf by s.verlauf.alle.collectAsStateWithLifecycle()
    val offline by s.offline.videos.collectAsStateWithLifecycle()
    val angefangen = verlauf.values.filter { it.prozent < 95 }.sortedByDescending { it.zeit }.take(12).map { it.video }
    val playlists = s.liste("playlists") { Liste(if (s.quelle.angemeldet()) s.quelle.playlists() else emptyList()) }
    var neu by remember { mutableStateOf(false) }
    Kopfzeile(stringResource(R.string.mediathek), s) { IconButton({ s.gehe(Seite.EINSTELLUNGEN) }) { Symbolbild(Symbol.EINSTELLUNGEN, stringResource(R.string.einstellungen)) } }
    Eintragsliste(playlists, s, stringResource(if (s.angemeldet == true) R.string.liste_leer else R.string.mediathek_konto), ohneNetz = { OhneNetz(s) { playlists.neu() } }) {
        if (angefangen.isNotEmpty()) item(key = "weiter-sehen", span = volleBreite) {
            Column(Modifier.padding(bottom = 12.dp)) {
                Abschnittstitel(stringResource(R.string.weitersehen)) { TextButton({ s.gehe(Seite.VERLAUF) }) { Text(stringResource(R.string.verlauf)) } }
                Videoreihe(angefangen, s)
            }
        }
        item(key = "offline", span = volleBreite) { Zeile(Symbol.OFFLINE, stringResource(R.string.offline), "${offline.size}") { s.gehe(Seite.OFFLINE) } }
        item(key = "verlauf", span = volleBreite) { Zeile(Symbol.VERLAUF, stringResource(R.string.verlauf)) { s.gehe(Seite.VERLAUF) } }
        items(s.einstellungen.angeheftet.size, key = { "a$it" }, span = { volleBreite(this) }) { i -> s.einstellungen.angeheftet[i].let { z -> Zeile(z.symbol, z.name) { s.gehe(z) } } }
        item(key = "playlists", span = volleBreite) { Abschnittstitel(stringResource(R.string.playlists)) { if (s.angemeldet == true) IconButton({ neu = true }) { Symbolbild(Symbol.PLUS, stringResource(R.string.playlist_neu)) } } }
    }
    if (neu) Texteingabe(stringResource(R.string.playlist_neu), "", { neu = false }) { n -> s.tun(danach = playlists::neu) { s.quelle.playlistAnlegen(n, null) } }
}

/** Kleiner Dialog für einen Namen; leer lässt sich nicht bestätigen. */
@Composable
fun Texteingabe(titel: String, anfang: String, zu: () -> Unit, fertig: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(anfang) }
    AlertDialog(zu, { TextButton({ zu(); fertig(text.trim()) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.fertig)) } }, dismissButton = { TextButton(zu) { Text(stringResource(R.string.abbrechen)) } },
        title = { Text(titel) }, text = { OutlinedTextField(text, { text = it }, singleLine = true, label = { Text(stringResource(R.string.name)) }) })
}

@Composable
fun Rueckfrage(titel: String, text: String, ja: String, zu: () -> Unit, aktion: () -> Unit) =
    AlertDialog(zu, { TextButton({ zu(); aktion() }) { Text(ja) } }, dismissButton = { TextButton(zu) { Text(stringResource(R.string.abbrechen)) } }, title = { Text(titel) }, text = { Text(text) })

@Composable
fun Verlaufseite(s: Steuerung) {
    var hier by rememberSaveable { mutableStateOf(false) }
    var leeren by remember { mutableStateOf(false) }
    val lokal by s.verlauf.alle.collectAsStateWithLifecycle()
    val nurHier = hier || s.angemeldet == false
    val fern = s.liste("verlauf") { s.quelle.verlauf() }
    Kopfzeile(stringResource(R.string.verlauf), s) { IconButton({ leeren = true }) { Symbolbild(Symbol.LOESCHEN, stringResource(R.string.verlauf_leeren)) } }
    if (s.angemeldet == true) Chipreihe(listOf(false, true), hier, { stringResource(if (it) R.string.dieses_geraet else R.string.youtube_konto) }) { hier = it }
    if (!s.einstellungen.verlaufFuehren) Text(stringResource(R.string.verlauf_aus), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (nurHier) {
        val da = lokal.values.sortedByDescending { it.zeit }
        if (da.isEmpty()) Hinweis(stringResource(R.string.verlauf_leer)) else LazyColumn(Modifier.fillMaxSize()) { items(da, key = { it.video.id }) { Videokarte(it.video, s, zeile = true) } }
    } else Eintragsliste(fern, s, stringResource(R.string.verlauf_leer), zeile = true, alles = true)
    if (leeren) Rueckfrage(stringResource(R.string.verlauf_leeren), stringResource(if (nurHier) R.string.verlauf_leeren_hier else R.string.verlauf_leeren_konto), stringResource(R.string.verlauf_leeren), { leeren = false }) {
        s.verlauf.leeren()
        if (!nurHier) s.tun(danach = fern::neu) { s.quelle.verlaufLeeren() }
    }
}

@Composable
private fun Anheften(z: Ziel, s: Steuerung) {
    val an = z in s.einstellungen.angeheftet
    IconButton({ if (an) s.einstellungen.loesen(z) else { s.einstellungen.anheften(z); s.hinweis(R.string.angeheftet) } }) {
        androidx.compose.material3.Icon(Symbol.ANHEFTEN.bild, stringResource(if (an) R.string.loesen else R.string.anheften), tint = if (an) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ein Link nennt oft nur den Handle; die Kennung steht erst bei einem Video des Kanals. */
@Composable
fun Kanalseite(z: Ziel.Kanalziel, s: Steuerung) {
    if (!z.kanal.id.startsWith("@")) return Kanalinhalt(z, s)
    var versuch by remember { mutableIntStateOf(0) }
    var fehler by remember { mutableStateOf(false) }
    val k by produceState<Kanal?>(null, z.kanal.id, versuch) {
        fehler = false
        try {
            val d = s.quelle.kanal(z.kanal.id).firstNotNullOfOrNull { it.liste.videos.firstOrNull() }?.let { s.quelle.details(it.id) }
            value = d?.kanalId?.let { Kanal(it, d.kanal.orEmpty(), d.kanalBild) }
        } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        fehler = value == null
    }
    k?.let { return Kanalinhalt(Ziel.Kanalziel(it), s) }
    Kopfzeile(z.kanal.name, s)
    if (fehler) Hinweis(stringResource(R.string.liste_fehler), stringResource(R.string.erneut)) { versuch++ } else Laedt()
}

@Composable
private fun Kanalinhalt(z: Ziel.Kanalziel, s: Steuerung) {
    var reiter by remember(z.kanal.id) { mutableStateOf<List<Reiter>?>(null) }
    var versuch by remember { mutableIntStateOf(0) }
    var fehler by remember { mutableStateOf(false) }
    var platz by rememberSaveable(z.kanal.id) { mutableIntStateOf(0) }
    var sortierung by rememberSaveable(z.kanal.id) { mutableStateOf(Kanalsortierung.NEUESTE) }
    var frage by rememberSaveable(z.kanal.id) { mutableStateOf<String?>(null) }
    var fragt by remember { mutableStateOf(false) }
    val videos = s.liste("kanal:${z.kanal.id}:$sortierung") { s.quelle.kanalVideos(z.kanal.id, sortierung) }
    LaunchedEffect(z.kanal.id, versuch) {
        fehler = false
        try { reiter = s.quelle.kanal(z.kanal.id) } catch (e: CancellationException) { throw e } catch (e: Exception) { fehler = true }
    }
    LaunchedEffect(s.angemeldet) { s.aboKanaeleLaden() }
    // Bild und Abozahl nennt YouTube nicht auf der Kanalseite, wohl aber zu jedem Video des Kanals
    val erstes = videos.eintraege?.firstOrNull { it is Video }?.id
    val angaben by produceState<Details?>(null, z.kanal.id, erstes != null) {
        if (erstes != null && value == null) value = try { s.quelle.details(erstes) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    val abo = s.aboKanaele?.any { it.id == z.kanal.id } ?: (angaben?.abonniert == true)
    val k = Kanal(z.kanal.id, z.kanal.name.ifEmpty { angaben?.kanal.orEmpty() }, z.kanal.bildUrl ?: angaben?.kanalBild)
    Kopfzeile(k.name, s) {
        IconButton({ fragt = true }) { Symbolbild(Symbol.SUCHE, stringResource(R.string.im_kanal_suchen)) }
        Anheften(Ziel.Kanalziel(k.copy(zusatz = "", neu = false)), s)
        IconButton({ s.teilen(k.name, "https://www.youtube.com/channel/${k.id}") }) { Symbolbild(Symbol.TEILEN, stringResource(R.string.teilen)) }
    }
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Kanalbild(k, 64.dp)
        Column(Modifier.weight(1f)) { angaben?.abos?.let { Text(abozahl(it), color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        Stern(k, s)
        Aboknopf(k, abo, s)
    }
    if (fragt) Texteingabe(stringResource(R.string.im_kanal_suchen), frage.orEmpty(), { fragt = false }) { frage = it }
    frage?.let { f ->
        Abschnittstitel(stringResource(R.string.treffer_fuer, f)) { TextButton({ frage = null }) { Text(stringResource(R.string.schliessen)) } }
        return Eintragsliste(s.liste("kanalsuche:${k.id}:$f") { s.quelle.kanalsuche(k.id, f) }, s, stringResource(R.string.keine_treffer), zeile = true, alles = true)
    }
    val videosText = stringResource(R.string.videos)
    if (reiter == null) return if (fehler) Hinweis(stringResource(R.string.liste_fehler), stringResource(R.string.erneut)) { versuch++ } else Laedt()
    val r = reiter.orEmpty().filter { it.titel != videosText && it.titel.isNotBlank() }
    val i = platz.coerceAtMost(r.size)
    Chipreihe((0..r.size).toList(), i, { if (it == 0) videosText else r[it - 1].titel }) { platz = it }
    if (i > 0) return Eintragsliste(s.liste("kanal:${z.kanal.id}:${r[i - 1].titel}") { r[i - 1].liste }, s, zeile = true, alles = true)
    Eintragsliste(videos, s, zeile = true, alles = true) { item(key = "sortierung", span = volleBreite) { Chipreihe(Kanalsortierung.entries, sortierung, { stringResource(it.text) }) { sortierung = it } } }
}

@Composable
fun Playlistseite(z: Ziel.Playlistziel, s: Steuerung) {
    val p = z.playlist
    val stand = s.liste("playlist:${p.id}") { s.quelle.playlist(p.id) }
    val eigene = s.liste("playlists") { Liste(if (s.quelle.angemeldet()) s.quelle.playlists() else emptyList()) }
    // Feste Listen (Später ansehen, Mag ich) lassen sich nicht umbenennen oder löschen
    val meine = p.id.startsWith("PL") && eigene.eintraege.orEmpty().any { it.id == p.id }
    var menue by remember { mutableStateOf(false) }
    var umbenennen by remember { mutableStateOf(false) }
    var loeschen by remember { mutableStateOf(false) }
    Kopfzeile(p.titel.ifEmpty { stringResource(R.string.playlist) }, s) {
        Anheften(Ziel.Playlistziel(p.copy(bildUrl = null, zusatz = "")), s)
        Box {
            IconButton({ menue = true }) { Symbolbild(Symbol.MENU, stringResource(R.string.aktionen)) }
            DropdownMenu(menue, { menue = false }) {
                DropdownMenuItem({ Text(stringResource(R.string.teilen)) }, { menue = false; s.teilen(p.titel, "https://www.youtube.com/playlist?list=${p.id}") })
                DropdownMenuItem({ Text(stringResource(R.string.alles_offline)) }, { menue = false; stand.eintraege.orEmpty().filterIsInstance<Video>().filter { !it.live && !it.geplant && it.id !in s.offline.videos.value }.forEach { s.speichern(it, s.einstellungen.stufe) } })
                if (meine) {
                    DropdownMenuItem({ Text(stringResource(R.string.umbenennen)) }, { menue = false; umbenennen = true })
                    DropdownMenuItem({ Text(stringResource(R.string.loeschen)) }, { menue = false; loeschen = true })
                }
            }
        }
    }
    val videos = stand.eintraege.orEmpty().filterIsInstance<Video>()
    Eintragsliste(stand, s, zeile = true, alles = true, playlist = p, klick = { v, alle -> s.spielen(v, alle) }) {
        if (videos.isNotEmpty()) item(key = "alle", span = volleBreite) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
                Button({ s.spielen(videos.first(), videos) }) { Text(stringResource(R.string.alle_abspielen)) }
                TextButton({ videos.shuffled().let { s.spielen(it.first(), it) } }) { Text(stringResource(R.string.mischen)) }
            }
        }
    }
    val fertig = { eigene.neu(); s.zurueck(); Unit }
    if (umbenennen) Texteingabe(stringResource(R.string.umbenennen), p.titel, { umbenennen = false }) { n -> s.tun(danach = fertig) { s.quelle.playlistUmbenennen(p.id, n) } }
    if (loeschen) Rueckfrage(stringResource(R.string.loeschen), stringResource(R.string.playlist_loeschen_frage, p.titel), stringResource(R.string.loeschen), { loeschen = false }) { s.tun(danach = fertig) { s.quelle.playlistLoeschen(p.id) } }
}
