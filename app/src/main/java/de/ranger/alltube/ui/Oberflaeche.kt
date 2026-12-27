package de.ranger.alltube.ui

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ranger.alltube.R
import de.ranger.alltube.daten.Seite
import de.ranger.alltube.daten.Ziel
import de.ranger.alltube.quelle.Bereich

val Ziel.symbol get() = when (this) {
    is Ziel.Fest -> seite.icon
    is Ziel.Kanalziel -> Symbol.KONTO
    is Ziel.Playlistziel -> Symbol.MEDIATHEK
    is Ziel.Suchziel -> Symbol.SUCHE
}
val Ziel.name @Composable get() = when (this) {
    is Ziel.Fest -> stringResource(seite.titel)
    is Ziel.Kanalziel -> kanal.name
    is Ziel.Playlistziel -> playlist.titel
    is Ziel.Suchziel -> text
}

/** [kleinesFenster]: Bild-in-Bild zeigt nur das Video. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AllTubeOberflaeche(s: Steuerung, kleinesFenster: Boolean, klein: () -> Unit) {
    s.activity = LocalActivity.current
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    s.meldungenErlauben = { if (Build.VERSION.SDK_INT >= 33) erlaubnis.launch(Manifest.permission.POST_NOTIFICATIONS) }
    val w by s.spieler.stand.collectAsStateWithLifecycle()
    val tv by s.fernseher.stand.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { s.kontoPruefen(); s.updates.pruefen() }
    val tvFehler by s.fernseher.fehler.collectAsStateWithLifecycle()
    LaunchedEffect(tvFehler) { if (tvFehler) { s.hinweis(R.string.tv_getrennt); s.fernseher.fehlerGezeigt() } }
    LaunchedEffect(tv == null) { if (tv == null) s.spieler.detailsPassend() }
    BildschirmAn(s.spieler.player)
    val fokus = LocalFocusManager.current
    LaunchedEffect(s.gross) { if (s.gross) fokus.clearFocus() }
    if (kleinesFenster) return Box(Modifier.fillMaxSize()) { Bildflaeche(s.spieler.player, Modifier.fillMaxSize()); Untertitelzeile(s, Modifier.align(Alignment.BottomCenter)) }

    val k = LocalConfiguration.current
    val breit = k.screenWidthDp >= 840
    val videoDa = w != null || tv != null
    // Auf dem Handy heißt quer Vollbild; Tablets haben Platz für die ganze Seite und brauchen den Knopf
    val vollbild = videoDa && s.gross && tv == null && k.orientation == Configuration.ORIENTATION_LANDSCAPE && (k.smallestScreenWidthDp < 600 || s.imVollbild)
    Systemleisten(verbergen = vollbild, dunkel = videoDa && s.gross || dunkel(s.einstellungen))
    BackHandler(s.stapel.size > 1 || s.ziel != s.einstellungen.leiste.first()) { s.zurueck() }

    Box(Modifier.fillMaxSize()) {
        Scaffold(bottomBar = {
            Column {
                if (videoDa && !s.gross) MiniPlayer(w, tv, s)
                if (!breit) ShortNavigationBar(Modifier.langesTippen { s.blatt = Blatt.Menue }) {
                    s.einstellungen.leiste.forEach { z -> ShortNavigationBarItem(s.stapel.first() == z, { s.wechseln(z) }, { Symbolbild(z.symbol, null) }, { Beschriftung(z.name) }) }
                    ShortNavigationBarItem(s.stapel.first() !in s.einstellungen.leiste, { s.blatt = Blatt.Mehr }, { Symbolbild(Symbol.MEHR, null) }, { Beschriftung(stringResource(R.string.mehr)) })
                }
            }
        }) { rand ->
            Row(Modifier.fillMaxSize().padding(bottom = rand.calculateBottomPadding())) {
                if (breit) NavigationRail(Modifier.langesTippen { s.blatt = Blatt.Menue }) {
                    s.einstellungen.leiste.forEach { z -> NavigationRailItem(s.stapel.first() == z, { s.wechseln(z) }, { Symbolbild(z.symbol, null) }, label = { Beschriftung(z.name) }) }
                    NavigationRailItem(false, { s.blatt = Blatt.Mehr }, { Symbolbild(Symbol.MEHR, null) }, label = { Beschriftung(stringResource(R.string.mehr)) })
                }
                val halter = rememberSaveableStateHolder()
                val offen = s.stapel.mapIndexed { i, z -> "$i $z" }
                val gemerkt = remember { mutableSetOf<String>() }
                // Verlassenes vergisst Scrollstelle und Filter und beginnt beim nächsten Mal oben; nur die Wurzeln der Leiste behalten ihren Stand
                LaunchedEffect(offen) {
                    gemerkt.filter { it !in offen && !it.startsWith("0 ") }.forEach { halter.removeState(it); gemerkt -= it }
                    gemerkt += offen
                }
                Column(Modifier.weight(1f).statusBarsPadding()) { halter.SaveableStateProvider(offen.last()) { Inhalt(s.ziel, s) } }
            }
        }
        AnimatedVisibility(videoDa && s.gross, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            BackHandler { if (vollbild || s.imVollbild) s.vollbild(false) else s.gross = false }
            Videoseite(w, tv, s, vollbild, breit, klein)
        }
    }
    Blaetter(s)
    Begruessung(s)
}

@Composable
private fun Beschriftung(text: String) = Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)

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

/** Überschrift einer Seite; mit Pfeil, sobald man dorthin gegangen ist statt über die Leiste. */
@Composable
fun Kopfzeile(text: String, s: Steuerung, aktionen: @Composable () -> Unit = {}) = Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    if (s.stapel.size > 1) IconButton({ s.zurueck() }) { Symbolbild(Symbol.ZURUECK, stringResource(R.string.zurueck)) }
    Text(text, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    aktionen()
}

@Composable
private fun Inhalt(ziel: Ziel, s: Steuerung) {
    when (ziel) {
        is Ziel.Kanalziel -> Kanalseite(ziel, s)
        is Ziel.Playlistziel -> Playlistseite(ziel, s)
        is Ziel.Suchziel -> Suche(s, ziel)
        is Ziel.Fest -> {
            if (ziel.seite !in setOf(Seite.START, Seite.SUCHE, Seite.ABOS, Seite.VERLAUF, Seite.MEDIATHEK, Seite.STATISTIK)) Kopfzeile(stringResource(ziel.seite.titel), s)
            when (ziel.seite) {
                Seite.START -> Start(s)
                Seite.ABOS -> Abos(s)
                Seite.SUCHE -> Suche(s, null)
                Seite.OFFLINE -> OfflineSeite(s)
                Seite.MEDIATHEK -> Mediathek(s)
                Seite.VERLAUF -> Verlaufseite(s)
                Seite.STATISTIK -> Statistikseite(s)
                Seite.LIVE -> Bereichsliste(Bereich.LIVE, s)
                Seite.GAMING -> Bereichsliste(Bereich.GAMING, s)
                Seite.NACHRICHTEN -> Bereichsliste(Bereich.NACHRICHTEN, s)
                Seite.SPORT -> Bereichsliste(Bereich.SPORT, s)
                Seite.KONTO -> Kontoseite(s)
                Seite.EINSTELLUNGEN -> Einstellungsseite(s)
                Seite.HILFE -> Hilfe(s)
                Seite.GESTEN -> Gestenuebung(s)
                Seite.DIAGNOSE -> Diagnose(s)
            }
        }
    }
}
