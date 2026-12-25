package de.ranger.alltube.wiedergabe

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import de.ranger.alltube.AllTubeApp
import de.ranger.alltube.MainActivity

/** Hält die Wiedergabe im Hintergrund am Leben und bringt sie auf Sperrbildschirm, Kopfhörer und in die Benachrichtigung. */
@OptIn(UnstableApi::class)
class WiedergabeDienst : MediaSessionService() {
    private var sitzung: MediaSession? = null
    private val spieler get() = (application as AllTubeApp).spieler

    override fun onCreate() {
        super.onCreate()
        val auf = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        sitzung = MediaSession.Builder(this, spieler.sitzung).setSessionActivity(auf).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = sitzung

    /** Aus der App-Übersicht gewischt heißt: fertig. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        spieler.schliessen()
        stopSelf()
    }

    // Der Player gehört der App, nicht dem Dienst
    override fun onDestroy() {
        sitzung?.release()
        sitzung = null
        super.onDestroy()
    }
}
