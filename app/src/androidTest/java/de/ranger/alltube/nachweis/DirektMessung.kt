package de.ranger.alltube.nachweis

import de.ranger.alltube.wiedergabe.direkt

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.test.platform.app.InstrumentationRegistry
import de.ranger.alltube.quelle.youtube.YtZugang
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** N2: direkte URLs je Client. Auswahl mit -e videos kurz,hdr und -e clients VISIONOS. */
@OptIn(UnstableApi::class)
class DirektMessung {
    @Test fun messen() = runBlocking {
        val arg = InstrumentationRegistry.getArguments()
        val clients = arg.getString("clients", "TV_DOWNGRADED,TV_SAMSUNG,VISIONOS").split(",")
        val arten = arg.getString("videos")?.split(",") ?: VIDEOS.keys
        for (client in clients) for (art in arten) {
            val a = YtZugang.laden(client, VIDEOS.getValue(art))
            val quelle = a?.let { direkt(it, de.ranger.alltube.wiedergabe.Auswahl(arg.getString("hoehe", "720").toInt()), DefaultHttpDataSource.Factory().setUserAgent(it.userAgent)) }
            if (quelle == null) Log.i("AllTube", "MESSUNG|$art|$client|ABGELEHNT||||${a?.status ?: "keine Antwort"}")
            else Messlauf().messen(art, client, a.formate.maxOf { it.hoehe }, quelle)
        }
    }
}
