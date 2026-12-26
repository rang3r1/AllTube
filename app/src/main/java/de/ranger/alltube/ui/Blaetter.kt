package de.ranger.alltube.ui

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ranger.alltube.R
import de.ranger.alltube.daten.Knopf
import de.ranger.alltube.daten.Qualitaet
import de.ranger.alltube.daten.STANDARD
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.daten.Ziel
import de.ranger.alltube.daten.mehrSeiten
import de.ranger.alltube.daten.mit
import de.ranger.alltube.daten.suchworteAus
import de.ranger.alltube.fernseher.Tv
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Playlistwahl
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.linkAus
import de.ranger.alltube.sprache.tonspuren
import de.ranger.alltube.wiedergabe.SCHLAF_AM_ENDE
import kotlinx.coroutines.CancellationException

/** Zeigt das offene Blatt. */
@Composable
fun Blaetter(s: Steuerung) {
    val zu = { s.blatt = null }
    when (val b = s.blatt) {
        null -> {}
        is Blatt.Aktionen -> Aktionsblatt(b, s, zu)
        is Blatt.Speichern -> OfflineBlatt(b.video, s, zu)
        is Blatt.Merken -> Merkblatt(b.video, s, zu)
        Blatt.Mehr -> Mehrblatt(s, zu)
        Blatt.Menue -> Menueblatt(s, zu)
        Blatt.Themen -> Themenblatt(s, zu)
        is Blatt.Thema -> Themaneu(b, s, zu)
        is Blatt.Gruppe -> Gruppenblatt(b, s, zu)
        is Blatt.Kanalinfo -> Kanalinfo(b, s, zu)
        is Blatt.Zuthema -> Zuthema(b.kanal, s, zu)
        Blatt.Knoepfe -> Rahmen(stringResource(R.string.knoepfe_anpassen), zu) { Reihenfolge(Knopf.entries, s.einstellungen.knoepfe) { s.einstellungen.knoepfe = it } }
        Blatt.Mediathek -> Mediathekblatt(s, zu)
        Blatt.Plaetze -> Platzblatt(s, zu)
        is Blatt.Mehrknoepfe -> Rahmen(stringResource(R.string.mehr), zu) {
            knopfreihe(s.einstellungen.knoepfe, b.video.live).second.forEach { k -> Zeile(k.symbol, stringResource(k.text), if (k == Knopf.TEMPO) tempoText(s.einstellungen.tempo) else "") { zu(); s.druecken(k, b.video) } }
            Zeile(Symbol.STIFT, stringResource(R.string.knoepfe_anpassen)) { s.blatt = Blatt.Knoepfe }
        }
        Blatt.Fernseher -> Fernsehblatt(s, zu)
        Blatt.Tempo -> Tempoblatt(s, zu)
        Blatt.Qualitaet -> Qualitaetsblatt(s, zu)
        Blatt.Sprache -> Sprachblatt(s, zu)
        Blatt.Timer -> Timerblatt(s, zu)
        Blatt.Schlange -> Schlangenblatt(s, zu)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Rahmen(titel: String, zu: () -> Unit, inhalt: @Composable ColumnScope.() -> Unit) = ModalBottomSheet(zu) {
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
        Text(titel, Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        inhalt()
    }
}

@Composable
fun Erklaerung(text: String) = Text(text, Modifier.padding(horizontal = 24.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

/** Vorschau und alles, was mit einem Video geht, ohne es zu starten. */
@Composable
private fun Aktionsblatt(b: Blatt.Aktionen, s: Steuerung, zu: () -> Unit) = Rahmen(b.video.titel, zu) {
    val v = b.video
    val offline by s.offline.videos.collectAsStateWithLifecycle()
    val d by produceState<Details?>(null, v.id) { value = try { s.quelle.details(v.id) } catch (e: CancellationException) { throw e } catch (e: Exception) { null } }
    Vorschau(v, s, Modifier.padding(horizontal = 24.dp).fillMaxWidth())
    Erklaerung(listOfNotNull(d?.kanal, d?.aufrufe, d?.datum, d?.likes?.let { stringResource(R.string.mag_ich, it) }).joinToString("  ").ifEmpty { v.zusatz })
    d?.beschreibung?.let { Text(it, Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis) }
    fun tun(a: () -> Unit): () -> Unit = { zu(); a() }
    Zeile(Symbol.SPIELEN, stringResource(R.string.abspielen), klick = tun { s.spielen(v) })
    Zeile(Symbol.VOR, stringResource(R.string.als_naechstes_spielen), klick = tun { s.spieler.einreihen(v, true) })
    Zeile(Symbol.MERKEN, stringResource(R.string.einreihen), klick = tun { s.spieler.einreihen(v, false) })
    if (!v.live && !v.geplant) Zeile(Symbol.OFFLINE, stringResource(if (v.id in offline) R.string.offline_verwalten else R.string.offline_speichern)) { s.blatt = Blatt.Speichern(v) }
    Zeile(Symbol.SPAETER, stringResource(R.string.spaeter), klick = tun { s.spaeter(v) })
    Zeile(Symbol.PLUS, stringResource(R.string.in_playlist)) { s.mitKonto { s.blatt = Blatt.Merken(v) } }
    b.playlist?.let { p -> Zeile(Symbol.LOESCHEN, stringResource(R.string.aus_playlist), klick = tun { s.mitKonto { s.tun(danach = { b.liste?.ohne(v.id) }) { s.quelle.inPlaylist(p.id, v.id, false) } } }) }
    Zeile(Symbol.TEILEN, stringResource(R.string.teilen), klick = tun { s.teilen(v) })
    Zeile(Symbol.MAG, stringResource(R.string.mehr_davon)) { s.blatt = Blatt.Thema(vorlage = suchworteAus(v.titel)) }
    if (v.keinInteresse != null) Zeile(Symbol.MAG_NICHT, stringResource(R.string.kein_interesse), klick = tun { s.keinInteresse(v, b.liste) })
    val kanal = (v.kanalId ?: d?.kanalId)?.let { Kanal(it, v.kanal ?: d?.kanal.orEmpty(), d?.kanalBild) }
    if (kanal != null) {
        Zeile(Symbol.KONTO, stringResource(R.string.zum_kanal, kanal.name), klick = tun { s.kanal(kanal) })
        val an = s.einstellungen.istLiebling(kanal.id)
        Zeile(if (an) Symbol.STERN else Symbol.STERN_LEER, stringResource(if (an) R.string.liebling_entfernen else R.string.liebling_machen, kanal.name), klick = tun { s.liebling(kanal) })
        Zeile(Symbol.VERBERGEN, stringResource(R.string.kanal_ausblenden), klick = tun { s.kanalAusblenden(v.copy(kanal = kanal.name, kanalId = kanal.id)) })
    }
}

/** Uhrzeiten sind hier Sendezeiten, keine Sprungmarken. */
@Composable
private fun Kanalinfo(b: Blatt.Kanalinfo, s: Steuerung, zu: () -> Unit) = Rahmen(b.name, zu) {
    val a = b.angaben
    val browser = LocalUriHandler.current
    Erklaerung(listOfNotNull(a.handle, a.abos, a.videos, a.aufrufe, a.beitritt, a.land).joinToString("\n"))
    a.beschreibung?.let { Text(verlinkt(it, s, zeiten = false), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium) }
    if (a.links.isNotEmpty()) Text(stringResource(R.string.kanal_links), Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp), style = MaterialTheme.typography.titleSmall)
    a.links.forEach { l ->
        // Ohne Browser wirft openUri
        fun auf() { zu(); linkAus(l.url)?.let { s.oeffnen(it) } ?: runCatching { browser.openUri(l.url) }.onFailure { s.hinweis(R.string.link_unbekannt) } }
        Column(Modifier.fillMaxWidth().clickable { auf() }.heightIn(min = 52.dp).padding(horizontal = 24.dp, vertical = 6.dp), Arrangement.Center) {
            Text(l.titel, color = MaterialTheme.colorScheme.primary)
            if (l.adresse != l.titel) Text(l.adresse, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Merkblatt(v: Video, s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.in_playlist), zu) {
    var runde by remember { mutableIntStateOf(0) }
    var neu by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf(false) }
    val listen by produceState<List<Playlistwahl>?>(null, v.id, runde) { try { value = s.quelle.playlistwahl(v.id); fehler = false } catch (e: CancellationException) { throw e } catch (e: Exception) { fehler = true } }
    val geaendert = remember(listen) { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    when {
        fehler -> Zeile(Symbol.ERNEUT, stringResource(R.string.liste_fehler)) { runde++ }
        listen == null -> Laedt(Modifier.fillMaxWidth().padding(24.dp))
        else -> listen!!.forEach { p ->
            val drin = geaendert[p.id] ?: p.drin
            fun setzen() { geaendert[p.id] = !drin; s.tun { try { s.quelle.inPlaylist(p.id, v.id, !drin); s.playlistVeraltet(p.id) } catch (e: Exception) { geaendert[p.id] = drin; throw e } } }
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) { Checkbox(drin, { setzen() }); Text(p.titel, Modifier.weight(1f)) }
        }
    }
    Zeile(Symbol.PLUS, stringResource(R.string.playlist_neu)) { neu = true }
    if (neu) Texteingabe(stringResource(R.string.playlist_neu), "", { neu = false }) { n -> s.tun(R.string.gemerkt, { runde++ }) { s.quelle.playlistAnlegen(n, v.id) } }
}

@Composable
private fun Mehrblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.mehr), zu) {
    val e = s.einstellungen
    (e.angeheftet - e.leiste.toSet()).forEach { z ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Zeile(z.symbol, z.name) { s.gehe(z) } }
            IconButton({ e.loesen(z) }) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.loesen)) }
        }
    }
    mehrSeiten(e.leiste).forEach { Zeile(it.icon, stringResource(it.titel)) { s.gehe(it) } }
    Zeile(Symbol.STIFT, stringResource(R.string.menue_anpassen)) { s.blatt = Blatt.Menue }
}

/** Erst den Platz, dann das Ziel wählen. */
@Composable
private fun Menueblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.menue_anpassen), zu) {
    val e = s.einstellungen
    var platz by remember { mutableStateOf<Int?>(null) }
    val p = platz
    if (p == null) {
        Erklaerung(stringResource(R.string.platz_tippen))
        e.leiste.forEachIndexed { i, z -> Zeile(z.symbol, z.name, "${i + 1}") { platz = i } }
        TextButton({ e.leiste = STANDARD }, Modifier.padding(horizontal = 12.dp)) { Text(stringResource(R.string.zuruecksetzen)) }
    } else (Seite.entries.filter { it.waehlbar }.map { Ziel.Fest(it) } + e.angeheftet).forEach { z ->
        Zeile(z.symbol, z.name, if (z == e.leiste[p]) "✓" else "") { e.leiste = e.leiste.mit(p, z); platz = null }
    }
}

/** An- und abwählen, mit den Pfeilen sortieren. */
@Composable
fun <T : Enum<T>> Reihenfolge(alle: List<T>, an: List<T>, setzen: (List<T>) -> Unit) = (an + (alle - an.toSet())).forEach { w ->
    key(w) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val da = w in an
            Checkbox(da, { if (!da) setzen(an + w) else if (an.size > 1) setzen(an - w) })
            Text(stringResource(w.text), Modifier.weight(1f))
            val i = an.indexOf(w)
            if (i > 0) IconButton({ setzen(an.toMutableList().apply { add(i - 1, removeAt(i)) }) }) { Symbolbild(Symbol.HOCH, stringResource(R.string.nach_oben)) }
        }
    }
}

@Composable
private fun Fernsehblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.fernseher), zu) {
    val w by s.spieler.stand.collectAsStateWithLifecycle()
    val bekannte by s.fernseher.bekannte.collectAsStateWithLifecycle()
    var runde by remember { mutableIntStateOf(0) }
    val gefunden by produceState<List<Tv>?>(null, runde) { value = null; value = s.fernseher.suchen() }
    var code by remember { mutableStateOf("") }
    var laeuft by remember { mutableStateOf(false) }
    var falsch by remember { mutableStateOf(false) }
    val video = w?.video
    fun auf(tv: Tv) { if (video != null) s.aufFernseher(tv, video) }
    if (video == null) Erklaerung(stringResource(R.string.tv_erst_video))
    gefunden?.forEach { Zeile(Symbol.FERNSEHER, it.name, aktiv = video != null) { auf(it) } }
    bekannte.filter { b -> gefunden.orEmpty().none { it.name == b.name } }.forEach { b ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Zeile(Symbol.FERNSEHER, b.name, aktiv = video != null) { auf(b) } }
            IconButton({ s.fernseher.vergessen(b) }) { Symbolbild(Symbol.LOESCHEN, stringResource(R.string.tv_vergessen, b.name)) }
        }
    }
    if (gefunden == null) Erklaerung(stringResource(R.string.tv_sucht)) else Zeile(Symbol.ERNEUT, stringResource(R.string.tv_erneut)) { runde++ }
    Erklaerung(stringResource(R.string.tv_code_text))
    LaunchedEffect(laeuft) {
        if (!laeuft) return@LaunchedEffect
        falsch = false
        try { val tv = s.fernseher.koppeln(code); code = ""; auf(tv) } catch (e: CancellationException) { throw e } catch (e: Exception) { falsch = true }
        laeuft = false
    }
    Row(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        OutlinedTextField(code, { code = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.tv_code)) }, isError = falsch, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            supportingText = { if (falsch) Text(stringResource(R.string.tv_code_falsch)) })
        Button({ laeuft = true }, enabled = !laeuft && code.count(Char::isDigit) >= 12) { Text(stringResource(R.string.verbinden)) }
    }
}

@Composable
private fun Tempoblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.tempo), zu) {
    val t = s.einstellungen.tempo
    Text(tempoText(t), Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.headlineMedium)
    Slider(t.toFloat(), { s.spieler.tempo((it / 5).toInt() * 5) }, Modifier.padding(horizontal = 24.dp), valueRange = 25f..300f)
    Chipreihe(listOf(75, 100, 125, 150, 175, 200), t, { tempoText(it) }) { s.spieler.tempo(it) }
}

@Composable
private fun Qualitaetsblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.qualitaet), zu) {
    val w by s.spieler.stand.collectAsStateWithLifecycle()
    val a = w?.antwort
    if (a == null) Erklaerung(stringResource(if (w?.vomHandy == true) R.string.vom_handy else R.string.qualitaet_spaeter))
    else {
        // Hochkant zählt die kurze Seite
        val hoch = a.formate.filter { !it.ton }.maxOfOrNull { minOf(it.hoehe, it.breite.takeIf { b -> b > 0 } ?: it.hoehe) } ?: 0
        val spielt = s.spieler.player.videoFormat?.height?.let { "${it}p" }.orEmpty()
        Qualitaet.entries.filter { it == Qualitaet.AUTO || it.hoehe <= hoch || hoch == 0 }.forEach { q ->
            Zeile(if (w?.qualitaet == q) Symbol.HAKEN else Symbol.LIVE, q.anzeige, if (q == Qualitaet.AUTO) spielt else "") { zu(); s.spieler.qualitaet(q) }
        }
    }
    Zeile(Symbol.TEMPO, stringResource(R.string.tempo), tempoText(s.einstellungen.tempo)) { s.blatt = Blatt.Tempo }
    Zeile(Symbol.SPRACHE, stringResource(R.string.sprache)) { s.blatt = Blatt.Sprache }
    Zeile(Symbol.TIMER, stringResource(R.string.timer)) { s.blatt = Blatt.Timer }
}

/** Tonspuren und Untertitel, wie YouTube sie für dieses Video anbietet. */
@Composable
private fun Sprachblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.sprache), zu) {
    val w by s.spieler.stand.collectAsStateWithLifecycle()
    val u by s.spieler.untertitel.collectAsStateWithLifecycle()
    val a = w?.antwort
    if (a == null) Erklaerung(stringResource(if (w?.vomHandy == true) R.string.vom_handy else R.string.qualitaet_spaeter))
    else {
        val spuren = a.tonspuren()
        if (spuren.size > 1) {
            Abschnittstitel(stringResource(R.string.ton), Modifier.padding(start = 12.dp))
            val jetzt = w?.ton ?: spuren.first()
            spuren.forEach { t -> Zeile(if (t == jetzt) Symbol.HAKEN else Symbol.TON, t.name()) { zu(); s.spieler.ton(t.takeIf { it != spuren.first() }) } }
        }
        Abschnittstitel(stringResource(R.string.untertitel), Modifier.padding(start = 12.dp))
        Zeile(if (u.spur == null) Symbol.HAKEN else Symbol.UNTERTITEL, stringResource(R.string.aus)) { zu(); s.spieler.untertitel(null) }
        var alle by remember { mutableStateOf(false) }
        val (original, uebersetzt) = a.untertitel.partition { !it.uebersetzt }
        val wichtig = uebersetzt.filter { it.sprache in s.einstellungen.nieUebersetzen || it.sprache == s.einstellungen.zielsprache }
        (original + if (alle) uebersetzt else wichtig).forEach { x ->
            val art = if (x.uebersetzt) R.string.von_youtube_uebersetzt else if (x.automatisch) R.string.automatisch_mitgeschrieben else null
            Zeile(if (x == u.spur) Symbol.HAKEN else Symbol.UNTERTITEL, x.name, art?.let { stringResource(it) }.orEmpty()) { zu(); s.spieler.untertitel(x) }
        }
        if (!alle && uebersetzt.size > wichtig.size) TextButton({ alle = true }, Modifier.padding(horizontal = 12.dp)) { Text(stringResource(R.string.weitere_sprachen)) }
        if (a.untertitel.isEmpty()) Erklaerung(stringResource(R.string.keine_untertitel))
    }
    Zeile(Symbol.EINSTELLUNGEN, stringResource(R.string.sprache_einstellen)) { s.gehe(Seite.EINSTELLUNGEN) }
}

@Composable
private fun Timerblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.timer), zu) {
    val an by s.spieler.schlaf.collectAsStateWithLifecycle()
    an?.let { Erklaerung(if (it == SCHLAF_AM_ENDE) stringResource(R.string.timer_ende) else stringResource(R.string.timer_rest, ((it - SystemClock.elapsedRealtime()) / 60_000 + 1).toInt())) }
    if (an != null) Zeile(Symbol.SCHLIESSEN, stringResource(R.string.aus)) { zu(); s.spieler.schlafen(null) }
    listOf(10, 20, 30, 45, 60, 90).forEach { m -> Zeile(Symbol.TIMER, stringResource(R.string.minuten, m)) { zu(); s.spieler.schlafen(m) } }
    Zeile(Symbol.TIMER, stringResource(R.string.timer_ende)) { zu(); s.spieler.schlafen(0) }
}

@Composable
private fun Schlangenblatt(s: Steuerung, zu: () -> Unit) = Rahmen(stringResource(R.string.schlange), zu) {
    val q by s.spieler.schlange.collectAsStateWithLifecycle()
    q.videos.forEachIndexed { i, v ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Zeile(if (i == q.index) Symbol.SPIELEN else Symbol.MERKEN, v.titel, if (v.dauerMs > 0) dauer(v.dauerMs) else "") { zu(); s.spielen(v) } }
            if (i != q.index) IconButton({ s.spieler.ausreihen(v) }) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.entfernen, v.titel)) }
        }
    }
}
