package de.ranger.alltube.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ranger.alltube.AllTubeApp
import de.ranger.alltube.R
import de.ranger.alltube.offline.Ladestand
import de.ranger.alltube.offline.Stufe
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Zustand und Aktionen, die alle Seiten teilen. */
class Steuerung(private val app: AllTubeApp) {
    val quelle get() = app.quelle
    val wegwahl get() = app.wegwahl
    val offline get() = app.offline
    val spieler get() = app.spieler
    val einstellungen get() = app.einstellungen

    var seite by mutableStateOf(einstellungen.leiste.first())
    /** Videoseite offen; sonst läuft das Video unten klein weiter. */
    var gross by mutableStateOf(false)
    var blatt by mutableStateOf<Video?>(null)
    var mehr by mutableStateOf(false)
    var anpassen by mutableStateOf(false)
    var activity: Activity? = null
    var meldungenErlauben: () -> Unit = {}

    /** Geladene Listen bleiben beim Seitenwechsel stehen. */
    val listen = mutableStateMapOf<Bereich, List<Video>>()
    var suchtext by mutableStateOf("")
    var treffer by mutableStateOf<List<Video>?>(null)

    fun oeffnen(v: Video) { spieler.spielen(v); gross = true }
    fun gehe(s: Seite) { seite = s; gross = false; mehr = false }
    fun offlineBlatt(v: Video) { blatt = v }
    fun speichern(v: Video, stufe: Stufe) {
        meldungenErlauben()
        einstellungen.stufeMerken(stufe)
        // Im Bereich der App: Beenden der Oberfläche darf den Auftrag nicht verschlucken
        app.scope.launch { offline.speichern(v, stufe) }
    }
    fun loeschen(v: Video) { app.scope.launch { offline.loeschen(v.id) } }
    fun teilen(v: Video) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, v.titel).putExtra(Intent.EXTRA_TEXT, "https://youtu.be/${v.id}")
        activity?.startActivity(Intent.createChooser(i, null))
    }
    fun vollbild(an: Boolean) {
        activity?.requestedOrientation = if (an) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    fun netz(): Boolean = app.getSystemService(ConnectivityManager::class.java).activeNetwork != null
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AllTubeOberflaeche(app: AllTubeApp) {
    val s = remember { Steuerung(app) }
    s.activity = LocalActivity.current
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    s.meldungenErlauben = { if (Build.VERSION.SDK_INT >= 33) erlaubnis.launch(Manifest.permission.POST_NOTIFICATIONS) }
    val w by s.spieler.stand.collectAsStateWithLifecycle()
    val quer = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val leiste = s.einstellungen.leiste
    BildschirmAn(s.spieler.player)
    val videoOffen = s.gross && w != null
    Systemleisten(verbergen = quer && videoOffen, dunkel = videoOffen || isSystemInDarkTheme())
    BackHandler(s.seite != leiste.first()) { s.gehe(leiste.first()) }

    Box(Modifier.fillMaxSize()) {
        Scaffold(bottomBar = {
            Column {
                w?.takeIf { !s.gross }?.let { MiniPlayer(it, s) }
                ShortNavigationBar(Modifier.langesTippen { s.anpassen = true }) {
                    leiste.forEach { p -> ShortNavigationBarItem(s.seite == p, { s.gehe(p) }, { Symbolbild(p.icon, null) }, { Beschriftung(p.titel) }) }
                    ShortNavigationBarItem(s.mehr || s.seite !in leiste, { s.mehr = true }, { Symbolbild(Symbol.MEHR, null) }, { Beschriftung(R.string.mehr) })
                }
            }
        }) { rand ->
            val halter = rememberSaveableStateHolder()
            Column(Modifier.fillMaxSize().padding(bottom = rand.calculateBottomPadding()).statusBarsPadding()) {
                halter.SaveableStateProvider(s.seite.name) { Inhalt(s.seite, s) }
            }
        }
        w?.takeIf { s.gross }?.let {
            BackHandler {
                if (s.activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) s.vollbild(false) else s.gross = false
            }
            Videoseite(it, s, quer)
        }
    }
    s.blatt?.let { OfflineBlatt(it, s) { s.blatt = null } }
    if (s.mehr) MehrBlatt(s)
    if (s.anpassen) AnpassenBlatt(s.einstellungen) { s.anpassen = false }
}

@Composable
private fun Beschriftung(titel: Int) = Text(stringResource(titel), maxLines = 1, softWrap = false)

/** Langes Tippen irgendwo auf der Leiste, ohne die Punkte selbst zu stören. */
private fun Modifier.langesTippen(aktion: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation(PointerEventPass.Initial) }
        } catch (e: PointerEventTimeoutCancellationException) {
            aktion()
            // Loslassen schlucken, sonst wechselt zusätzlich die Seite
            do { val ev = awaitPointerEvent(PointerEventPass.Initial); ev.changes.forEach { it.consume() } } while (ev.changes.any { it.pressed })
        }
    }
}

@Composable
private fun Systemleisten(verbergen: Boolean, dunkel: Boolean) {
    val fenster = LocalActivity.current?.window ?: return
    LaunchedEffect(dunkel) { WindowCompat.getInsetsController(fenster, fenster.decorView).isAppearanceLightStatusBars = !dunkel }
    DisposableEffect(verbergen) {
        val c = WindowCompat.getInsetsController(fenster, fenster.decorView)
        if (verbergen) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { c.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@Composable
private fun Inhalt(seite: Seite, s: Steuerung) {
    if (seite != Seite.START && seite != Seite.SUCHE) Text(stringResource(seite.titel), Modifier.padding(horizontal = 12.dp, vertical = 14.dp), style = MaterialTheme.typography.headlineSmall)
    when (seite) {
        Seite.START -> Start(s)
        Seite.SUCHE -> Suche(s)
        Seite.OFFLINE -> OfflineSeite(s)
        Seite.MUSIK -> Bereichsliste(Bereich.MUSIK, s)
        Seite.LIVE -> Bereichsliste(Bereich.LIVE, s)
        Seite.GAMING -> Bereichsliste(Bereich.GAMING, s)
        Seite.NACHRICHTEN -> Bereichsliste(Bereich.NACHRICHTEN, s)
        Seite.KONTO -> Konto(s)
        Seite.HILFE -> Hilfe()
        Seite.DIAGNOSE -> Diagnose(s)
    }
}

private val Bereich.titel get() = when (this) {
    Bereich.FUER_DICH -> R.string.fuer_dich
    Bereich.MUSIK -> R.string.musik
    Bereich.GAMING -> R.string.gaming
    Bereich.LIVE -> R.string.live
    Bereich.NACHRICHTEN -> R.string.nachrichten
}

@Composable
private fun Start(s: Steuerung) {
    var wahl by rememberSaveable { mutableStateOf<Bereich?>(null) }
    var konto by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { konto = s.quelle.angemeldet() }
    val angemeldet = konto ?: return
    val bereiche = if (angemeldet) Bereich.entries else Bereich.entries - Bereich.FUER_DICH
    val aktiv = wahl?.takeIf { it in bereiche } ?: bereiche.first()
    LazyRow(Modifier.padding(vertical = 4.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(bereiche) { b -> FilterChip(b == aktiv, { wahl = b }, { Text(stringResource(b.titel)) }) }
    }
    Bereichsliste(aktiv, s)
}

@Composable
private fun Bereichsliste(b: Bereich, s: Steuerung) {
    var versuch by remember { mutableIntStateOf(0) }
    var fertig by remember(b) { mutableStateOf(false) }
    val liste = s.listen[b]
    LaunchedEffect(b, versuch) {
        if (s.listen[b].isNullOrEmpty() && s.netz()) {
            fertig = false
            val neu = try { s.quelle.bereich(b) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (neu == null) s.listen.remove(b) else s.listen[b] = neu
        }
        fertig = true
    }
    when {
        !liste.isNullOrEmpty() -> Videoliste(liste, s)
        !fertig -> Laedt()
        !s.netz() -> OhneNetz(s) { versuch++ }
        else -> Hinweis(stringResource(if (liste == null) R.string.liste_fehler else R.string.liste_leer), stringResource(R.string.erneut)) { versuch++ }
    }
}

@Composable
private fun OhneNetz(s: Steuerung, erneut: () -> Unit) {
    val alle by s.offline.videos.collectAsStateWithLifecycle()
    val da = alle.values.filter { it.stand == Ladestand.FERTIG }.sortedByDescending { it.hinzu }.map { it.video }
    if (da.isEmpty()) return Hinweis(stringResource(R.string.kein_netz_leer), stringResource(R.string.erneut), erneut)
    Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.kein_netz), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(erneut) { Text(stringResource(R.string.erneut)) }
    }
    Videoliste(da, s)
}

@Composable
private fun Suche(s: Steuerung) {
    val fokus = LocalFocusManager.current
    val tastatur = LocalSoftwareKeyboardController.current
    var gesucht by rememberSaveable { mutableStateOf("") }
    var laeuft by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf(false) }
    var versuch by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(gesucht, versuch) {
        if (gesucht.isEmpty() || s.treffer != null) return@LaunchedEffect
        laeuft = true
        fehler = false
        try { s.treffer = s.quelle.suche(gesucht, Suchfilter()) } catch (e: CancellationException) { throw e } catch (e: Exception) { fehler = true }
        laeuft = false
    }
    val suchen = {
        val t = s.suchtext.trim()
        if (t.isNotEmpty()) { s.treffer = null; gesucht = t; versuch++; fokus.clearFocus(); tastatur?.hide() }
    }
    TextField(
        s.suchtext, { s.suchtext = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), singleLine = true, shape = CircleShape,
        placeholder = { Text(stringResource(R.string.suchen_nach)) }, leadingIcon = { Symbolbild(Symbol.SUCHE, null) },
        trailingIcon = { if (s.suchtext.isNotEmpty()) IconButton({ s.suchtext = "" }) { Symbolbild(Symbol.SCHLIESSEN, stringResource(R.string.leeren)) } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { suchen() }),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    )
    val treffer = s.treffer
    when {
        gesucht.isEmpty() -> Hinweis(stringResource(R.string.suche_leer))
        treffer == null && !fehler || laeuft -> Laedt()
        fehler -> Hinweis(stringResource(R.string.liste_fehler), stringResource(R.string.erneut)) { versuch++ }
        treffer.isNullOrEmpty() -> Hinweis(stringResource(R.string.keine_treffer))
        else -> Videoliste(treffer, s)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MehrBlatt(s: Steuerung) = ModalBottomSheet({ s.mehr = false }) {
    Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
        (Seite.entries - s.einstellungen.leiste.toSet()).forEach { p -> Zeile(p.icon, stringResource(p.titel)) { s.gehe(p) } }
        Zeile(Symbol.MEHR, stringResource(R.string.menue_anpassen)) { s.mehr = false; s.anpassen = true }
    }
}

/** Oben die fünf Plätze, darunter alles Wählbare; ein Tipp setzt es auf den markierten Platz. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnpassenBlatt(e: Einstellungen, zu: () -> Unit) = ModalBottomSheet(zu) {
    var platz by remember { mutableIntStateOf(0) }
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
        Row(Modifier.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.menue_anpassen), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton({ e.leisteSetzen(STANDARD) }) { Text(stringResource(R.string.zuruecksetzen)) }
        }
        Text(stringResource(R.string.platz_tippen), Modifier.padding(horizontal = 24.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        ShortNavigationBar(containerColor = Color.Transparent) {
            e.leiste.forEachIndexed { i, p -> ShortNavigationBarItem(i == platz, { platz = i }, { Symbolbild(p.icon, null) }, { Beschriftung(p.titel) }) }
        }
        Seite.entries.filter { it.waehlbar }.forEach { p ->
            Zeile(p.icon, stringResource(p.titel), if (p in e.leiste) "${e.leiste.indexOf(p) + 1}" else "") { e.leisteSetzen(e.leiste.mit(platz, p)) }
        }
    }
}
