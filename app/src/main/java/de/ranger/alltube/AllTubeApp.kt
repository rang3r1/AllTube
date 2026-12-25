package de.ranger.alltube

import android.app.Application
import android.content.Context
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import de.ranger.alltube.offline.Offline
import de.ranger.alltube.offline.OfflineDienst
import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.youtube.YtZugang
import de.ranger.alltube.ui.Einstellungen
import de.ranger.alltube.wiedergabe.Spieler
import de.ranger.alltube.wiedergabe.Wegwahl
import kotlinx.coroutines.MainScope
import java.io.File

class AllTubeApp : Application() {
    /** Für Aufträge, die das Schließen der Oberfläche überleben. */
    val scope = MainScope()
    val quelle: Videoquelle = YtZugang
    val wegwahl by lazy { Wegwahl(quelle) }
    val offline by lazy {
        Offline(File(filesDir, "offline").apply { mkdirs() }, { wegwahl.finden(it, nurDirekt = true).antwort }, { OfflineDienst.starten(this) })
    }
    val spieler by lazy { Spieler(this, wegwahl, offline) }
    val einstellungen by lazy { Einstellungen(getSharedPreferences("einstellungen", Context.MODE_PRIVATE)) }

    override fun onCreate() {
        super.onCreate()
        // MediaServiceCore liest Konto und Einstellungen über diesen Singleton
        GlobalPreferences.instance(this)
    }
}
