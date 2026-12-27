package de.ranger.alltube.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ranger.alltube.BuildConfig
import de.ranger.alltube.R
import de.ranger.alltube.daten.Ansicht
import de.ranger.alltube.daten.BeimVerlassen
import de.ranger.alltube.daten.Meldewahl
import de.ranger.alltube.daten.Qualitaet
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.daten.Thema
import de.ranger.alltube.meldung.NeueVideos
import de.ranger.alltube.offline.Stufe
import de.ranger.alltube.quelle.Abschnittsart

/** Titel der Einstellung, zu der die Hilfe geführt hat: rollt ins Bild und ist hervorgehoben. */
private val Gesucht = compositionLocalOf<String?> { null }

@Composable
private fun Texte(titel: String, text: String, modifier: Modifier) {
    if (Gesucht.current != titel) return Textpaar(titel, text, modifier)
    val sicht = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { sicht.bringIntoView() }
    Textpaar(titel, text, modifier.bringIntoViewRequester(sicht).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)).padding(8.dp))
}

@Composable
private fun Textpaar(titel: String, text: String, modifier: Modifier) = Column(modifier) {
    Text(titel, style = MaterialTheme.typography.bodyLarge)
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Schalter(titel: String, text: String, an: Boolean, setzen: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().toggleable(an, role = Role.Switch, onValueChange = setzen).heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Texte(titel, text, Modifier.weight(1f))
        Switch(an, null)
    }

@Composable
private fun Eintrag(titel: String, text: String, klick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = klick).heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Texte(titel, text, Modifier.weight(1f)) }

/** Zeile, die einen Dialog mit genau einer oder mehreren Möglichkeiten öffnet. */
@Composable
private fun <T> Auswahl(titel: String, werte: List<T>, an: Collection<T>, name: @Composable (T) -> String, mehrere: Boolean = false, setzen: (T) -> Unit) {
    var offen by remember { mutableStateOf(false) }
    val namen = werte.filter { it in an }.map { name(it) }
    Eintrag(titel, namen.joinToString().ifEmpty { stringResource(R.string.keine) }) { offen = true }
    if (offen) AlertDialog({ offen = false }, { TextButton({ offen = false }) { Text(stringResource(R.string.fertig)) } }, title = { Text(titel) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            werte.forEach { w ->
                val klick = { setzen(w); if (!mehrere) offen = false }
                Row(Modifier.fillMaxWidth().clickable(onClick = klick).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (mehrere) Checkbox(w in an, { klick() }) else RadioButton(w in an, klick)
                    Text(name(w))
                }
            }
        }
    })
}

@Composable
private fun <T : Enum<T>> Wahl(titel: Int, werte: List<T>, an: T, setzen: (T) -> Unit) = Auswahl(stringResource(titel), werte, listOf(an), { stringResource(it.text) }, setzen = setzen)

private fun <T> List<T>.umschalten(w: T) = if (w in this) this - w else this + w

@Composable
fun Einstellungsseite(s: Steuerung) {
    // Nur für diesen Besuch; beim nächsten Öffnen ist nichts mehr hervorgehoben
    val gesucht = remember { s.gesucht }
    LaunchedEffect(Unit) { s.gesucht = null }
    CompositionLocalProvider(Gesucht provides gesucht?.let { stringResource(it) }) { Einstellungsliste(s) }
}

@Composable
private fun Einstellungsliste(s: Steuerung) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
    val e = s.einstellungen
    val context = LocalContext.current
    val update by s.updates.stand.collectAsStateWithLifecycle()

    Abschnittstitel(stringResource(R.string.sprache))
    Schalter(stringResource(R.string.uebersetzen), stringResource(R.string.uebersetzen_text), e.uebersetzen) { e.uebersetzen = it }
    if (e.uebersetzen) {
        Auswahl(stringResource(R.string.nie_uebersetzen), SPRACHEN, e.nieUebersetzen, { sprachname(it) }, mehrere = true) { e.nieUebersetzen = e.nieUebersetzen.umschalten(it) }
        Auswahl(stringResource(R.string.zielsprache), SPRACHEN, listOf(e.zielsprache), { sprachname(it) }) { e.zielsprache = it }
        Schalter(stringResource(R.string.synchron), stringResource(R.string.synchron_text), e.synchron) { e.synchron = it }
    }

    Abschnittstitel(stringResource(R.string.benachrichtigungen))
    Wahl(R.string.neue_videos_melden, Meldewahl.entries, e.meldungen) { s.melden(it) }
    if (e.meldungen != Meldewahl.AUS) Schalter(stringResource(R.string.shorts_melden), "", e.meldeShorts) { e.meldeShorts = it }

    Abschnittstitel(stringResource(R.string.wiedergabe))
    Auswahl(stringResource(R.string.qualitaet_wlan), Qualitaet.entries, listOf(e.qualitaetWlan), { it.anzeige }) { e.qualitaetWlan = it }
    Auswahl(stringResource(R.string.qualitaet_mobil), Qualitaet.entries, listOf(e.qualitaetMobil), { it.anzeige }) { e.qualitaetMobil = it }
    Wahl(R.string.beim_verlassen, BeimVerlassen.entries, e.beimVerlassen) { e.beimVerlassen = it }
    Auswahl(stringResource(R.string.sprungweite), listOf(5, 10, 15, 20, 30), listOf(e.sprung), { "$it s" }) { e.sprung = it }
    Schalter(stringResource(R.string.automatisch), stringResource(R.string.automatisch_text), e.autoplay) { e.autoplay = it }
    Auswahl(stringResource(R.string.sponsorblock), Abschnittsart.entries, e.ueberspringen, { stringResource(it.text) }, mehrere = true) { e.ueberspringen = e.ueberspringen.umschalten(it) }

    Abschnittstitel(stringResource(R.string.listen))
    Wahl(R.string.ansicht, Ansicht.entries, e.ansicht) { e.ansicht = it }
    Schalter(stringResource(R.string.shorts_aus), "", e.shortsAus) { e.shortsAus = it }
    Schalter(stringResource(R.string.gesehen_aus), "", e.gesehenAus) { e.gesehenAus = it }
    Schalter(stringResource(R.string.sachtitel), stringResource(R.string.sachtitel_text), e.sachtitel) { e.sachtitel = it }
    if (e.ausgeblendet.isNotEmpty()) Auswahl(stringResource(R.string.ausgeblendete_kanaele), e.ausgeblendet, e.ausgeblendet, { it.name }, mehrere = true) { e.ausgeblendet -= it }
    Schalter(stringResource(R.string.verlauf_fuehren), stringResource(R.string.verlauf_fuehren_text), e.verlaufFuehren) { e.verlaufFuehren = it }

    Abschnittstitel(stringResource(R.string.offline))
    Wahl(R.string.offline_qualitaet, Stufe.entries, e.stufe) { e.stufe = it }
    Schalter(stringResource(R.string.nur_wlan), "", e.offlineNurWlan) { e.offlineNurWlan = it; if (!it) s.offline.fortsetzen() }

    Abschnittstitel(stringResource(R.string.aussehen))
    Wahl(R.string.thema, Thema.entries, e.thema) { e.thema = it }
    if (Build.VERSION.SDK_INT >= 31) Schalter(stringResource(R.string.systemfarben), stringResource(R.string.systemfarben_text), e.systemfarben) { e.systemfarben = it }
    Eintrag(stringResource(R.string.menue_anpassen), "") { s.blatt = Blatt.Menue }
    Eintrag(stringResource(R.string.themen_anpassen), "") { s.blatt = Blatt.Themen }
    Eintrag(stringResource(R.string.knoepfe_anpassen), "") { s.blatt = Blatt.Knoepfe }
    Eintrag(stringResource(R.string.mediathek_anpassen), "") { s.blatt = Blatt.Mediathek }

    Abschnittstitel(stringResource(R.string.app))
    Eintrag(stringResource(R.string.konto), "") { s.gehe(Seite.KONTO) }
    if (Build.VERSION.SDK_INT >= 31) Eintrag(stringResource(R.string.links), stringResource(R.string.links_text)) {
        runCatching { context.startActivity(Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:${context.packageName}"))) }
    }
    val sichern = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) s.tun(R.string.gesichert) { context.contentResolver.openOutputStream(u, "wt")!!.use { it.write(e.sichern().toByteArray()) } }
    }
    val laden = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) s.tun(R.string.wiederhergestellt) { check(e.wiederherstellen(context.contentResolver.openInputStream(u)!!.use { it.readBytes().decodeToString() })); NeueVideos.planen(context, e) }
    }
    Eintrag(stringResource(R.string.sichern), stringResource(R.string.sichern_text)) { sichern.launch("alltube.json") }
    Eintrag(stringResource(R.string.wiederherstellen), "") { laden.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
    val u = update
    if (u != null) Eintrag(stringResource(R.string.update_titel, u.update.version), u.prozent?.let { stringResource(R.string.prozent, it) } ?: stringResource(if (u.fehler) R.string.update_fehler else R.string.update_laden)) { s.updates.laden() }
    else Eintrag(stringResource(R.string.version, BuildConfig.VERSION_NAME), stringResource(R.string.update_suchen)) { s.tun { check(s.updates.pruefen()); if (s.updates.stand.value == null) s.hinweis(R.string.update_keins) } }
}
