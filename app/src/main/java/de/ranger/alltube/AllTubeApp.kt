package de.ranger.alltube

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import de.ranger.alltube.daten.Einstellungen
import de.ranger.alltube.daten.Sehzeit
import de.ranger.alltube.daten.Verlauf
import de.ranger.alltube.fernseher.Fernseher
import de.ranger.alltube.offline.Offline
import de.ranger.alltube.offline.OfflineDienst
import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.youtube.YtZugang
import de.ranger.alltube.sprache.Untertitellader
import de.ranger.alltube.sprache.browserabruf
import de.ranger.alltube.update.Updates
import de.ranger.alltube.wiedergabe.Spieler
import de.ranger.alltube.wiedergabe.Wegwahl
import kotlinx.coroutines.MainScope
import java.io.File

class AllTubeApp : Application(), SingletonImageLoader.Factory {
    /** Für Aufträge, die das Schließen der Oberfläche überleben. */
    val scope = MainScope()
    val quelle: Videoquelle = YtZugang
    val wegwahl by lazy { Wegwahl(quelle) }
    val einstellungen by lazy { Einstellungen(getSharedPreferences("einstellungen", Context.MODE_PRIVATE)) }
    val verlauf by lazy { Verlauf(File(filesDir, "verlauf.json")) }
    val sehzeit by lazy { Sehzeit(File(filesDir, "sehzeit.jsonl")) }
    private val untertitel = Untertitellader(web = { quelle.laden("WEB", it) }) { browserabruf(this, it) }
    val offline by lazy {
        Offline(
            File(filesDir, "offline").apply { mkdirs() }, { wegwahl.finden(it, nurDirekt = true).antwort }, { OfflineDienst.starten(this) },
            sprachwahl = { einstellungen.sprachwahl }, untertitelHolen = untertitel::laden,
            darfLaden = { !einstellungen.offlineNurWlan || !getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered },
        )
    }
    val spieler by lazy { Spieler(this, quelle, wegwahl, offline, einstellungen, verlauf, sehzeit, untertitel) }
    val fernseher by lazy { Fernseher(this, getSharedPreferences("fernseher", Context.MODE_PRIVATE), scope) }
    val updates by lazy { Updates(this, BuildConfig.VERSION_CODE, scope) }

    override fun onCreate() {
        super.onCreate()
        // MediaServiceCore liest Konto und Einstellungen über diesen Singleton
        GlobalPreferences.instance(this)
    }

    override fun newImageLoader(context: PlatformContext) = bildlader(context)
}
