package de.ranger.alltube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import de.ranger.alltube.ui.AllTubeOberflaeche
import de.ranger.alltube.ui.AllTubeThema

class MainActivity : ComponentActivity() {
    private val app get() = application as AllTubeApp

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AllTubeThema { AllTubeOberflaeche(app) } }
    }

    override fun onStart() {
        super.onStart()
        app.offline.fortsetzen()
    }

    // shortcut: ohne Hintergrundwiedergabe hält das Video an, bis M4 die Mediensitzung bringt
    override fun onStop() {
        super.onStop()
        app.spieler.player.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) app.spieler.schliessen()
    }
}
