package de.ranger.alltube.nachweis

import de.ranger.alltube.wiedergabe.sabr

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.test.platform.app.InstrumentationRegistry
import de.ranger.alltube.quelle.youtube.YtZugang
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** N3: SABR je Client, mit dem PoToken aus MediaServiceCore. Auswahl wie bei DirektMessung; -e ohnetoken 1 lässt das Token weg. */
@OptIn(UnstableApi::class)
class SabrMessung {
    @Test fun messen() = runBlocking {
        val arg = InstrumentationRegistry.getArguments()
        val clients = arg.getString("clients", "TV,WEB,VISIONOS").split(",")
        val arten = arg.getString("videos")?.split(",") ?: VIDEOS.keys
        val ohneToken = arg.getString("ohnetoken") != null
        val bandbreite = DefaultBandwidthMeter.Builder(InstrumentationRegistry.getInstrumentation().targetContext).build()
        for (client in clients) for (art in arten) {
            val weg = "SABR-$client" + if (ohneToken) "-ohne" else ""
            val a = YtZugang.laden(client, VIDEOS.getValue(art))?.let { if (ohneToken) it.copy(poToken = null) else it }
            val quelle = a?.let { sabr(it, de.ranger.alltube.wiedergabe.Auswahl(arg.getString("hoehe", "720").toInt()), DefaultHttpDataSource.Factory().setUserAgent(it.userAgent), bandbreite) }
            if (quelle == null) Log.i("AllTube", "MESSUNG|$art|$weg|ABGELEHNT||||${a?.status ?: "keine Antwort"}")
            else Messlauf().messen(art, weg, a.formate.maxOf { it.hoehe }, quelle)
        }
    }
}
