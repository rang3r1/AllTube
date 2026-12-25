package de.ranger.alltube

import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import de.ranger.alltube.daten.BeimVerlassen
import de.ranger.alltube.meldung.NeueVideos
import de.ranger.alltube.ui.AllTubeOberflaeche
import de.ranger.alltube.ui.AllTubeThema
import de.ranger.alltube.ui.Steuerung
import de.ranger.alltube.ui.inGang
import de.ranger.alltube.wiedergabe.WiedergabeDienst

class MainActivity : ComponentActivity() {
    private val app get() = application as AllTubeApp
    private val steuerung by lazy { Steuerung(app) }
    private var verbindung: ListenableFuture<MediaController>? = null
    private var kleinesFenster by mutableStateOf(false)
    private val kannKlein by lazy { packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        NeueVideos.planen(this, app.einstellungen)
        if (savedInstanceState == null) steuerung.oeffnen(intent)
        setContent {
            AllTubeThema(app.einstellungen) {
                val w by app.spieler.stand.collectAsStateWithLifecycle()
                val bild = w != null && w?.fehler == null && steuerung.gross && inGang(app.spieler.player) && app.einstellungen.beimVerlassen == BeimVerlassen.BILD_IN_BILD
                LaunchedEffect(bild) { if (kannKlein && Build.VERSION.SDK_INT >= 31) setPictureInPictureParams(bildparameter().setAutoEnterEnabled(bild).build()) }
                AllTubeOberflaeche(steuerung, kleinesFenster) { klein() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        steuerung.oeffnen(intent)
    }

    override fun onStart() {
        super.onStart()
        app.offline.fortsetzen()
        // Die Verbindung startet den Wiedergabedienst; er bleibt danach von selbst, solange etwas spielt
        verbindung = MediaController.Builder(this, SessionToken(this, ComponentName(this, WiedergabeDienst::class.java))).buildAsync()
    }

    override fun onStop() {
        super.onStop()
        verbindung?.let { MediaController.releaseFuture(it) }
        verbindung = null
        if (app.einstellungen.beimVerlassen == BeimVerlassen.PAUSE && !isChangingConfigurations) app.spieler.player.pause()
    }

    private fun bildparameter() = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9))
    private fun klein() { if (kannKlein) runCatching { enterPictureInPictureMode(bildparameter().build()) } }

    /** Bis Android 11 startet Bild-in-Bild nicht von selbst. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < 31 && steuerung.gross && app.spieler.player.isPlaying && app.einstellungen.beimVerlassen == BeimVerlassen.BILD_IN_BILD) klein()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        kleinesFenster = isInPictureInPictureMode
        // Mit dem Kreuz geschlossen statt vergrößert: Dann soll auch der Ton aufhören
        if (!isInPictureInPictureMode && !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) app.spieler.player.pause()
    }
}
