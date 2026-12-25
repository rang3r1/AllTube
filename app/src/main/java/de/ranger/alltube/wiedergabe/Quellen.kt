package de.ranger.alltube.wiedergabe

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.BandwidthMeter
import com.newtube.sabr.SabrMediaSource
import com.newtube.sabr.SabrStreamInfo
import de.ranger.alltube.quelle.youtube.Antwort
import de.ranger.alltube.quelle.youtube.Formatangabe
import java.io.File

/** Bestes Bild bis [maxHoehe]: Höhe vor Codec (VP9 vor AVC, AV1 zuletzt, weil viele Geräte es nur in Software können). */
fun List<Formatangabe>.bestesBild(maxHoehe: Int): Formatangabe? = filter { it.mime.startsWith("video/") && it.hoehe in 1..maxHoehe }
    .maxWithOrNull(compareBy<Formatangabe>({ it.hoehe }, { codecRang(it.mime) }, { it.bitrate }))

private fun codecRang(mime: String) = when { "vp9" in mime || "vp09" in mime -> 2; "avc1" in mime -> 1; else -> 0 }

/** Bester Ton der Originalspur, Opus vor AAC, ohne Dynamikkompression. */
fun List<Formatangabe>.besterTon(): Formatangabe? = filter { it.ton && !it.synchronisiert }
    .maxWithOrNull(compareBy<Formatangabe>({ !it.drc }, { "opus" in it.mime }, { it.bitrate }))

/**
 * Bild und Ton als DASH aus den direkten URLs; null, wenn der Client keine liefert. Bewusst nicht als zwei ganze Dateien:
 * Offene Anfragen über die ganze Datei lässt YouTube minutenlang stehen (gemessen am 25.12.2026), DASH fragt je Segment.
 */
@OptIn(UnstableApi::class)
fun direkt(a: Antwort, maxHoehe: Int, http: DataSource.Factory): MediaSource? {
    val brauchbar = a.formate.filter { it.url != null && it.init != null && it.index != null }
    val bild = brauchbar.bestesBild(maxHoehe) ?: return null
    val ton = brauchbar.besterTon() ?: return null
    val manifest = DashManifestParser().parse(Uri.EMPTY, mpd(a.dauerMs, listOf(bild, ton)).byteInputStream())
    return DashMediaSource.Factory(http).createMediaSource(manifest)
}

internal fun mpd(dauerMs: Long, formate: List<Formatangabe>): String = buildString {
    append("""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" type="static" profiles="urn:mpeg:dash:profile:isoff-on-demand:2011" """)
    append("""mediaPresentationDuration="PT${dauerMs / 1000}S" minBufferTime="PT1.5S"><Period>""")
    for (f in formate) {
        val codecs = f.mime.substringAfter("codecs=\"", "").substringBefore('"')
        append("""<AdaptationSet mimeType="${f.mime.substringBefore(';')}"><Representation id="${f.itag}" bandwidth="${f.bitrate}" codecs="$codecs" """)
        if (!f.ton) append("""width="${f.breite}" height="${f.hoehe}" frameRate="${f.fps}"""").append(' ')
        append("""><BaseURL>${f.url!!.replace("&", "&amp;")}</BaseURL><SegmentBase indexRange="${f.index}"><Initialization range="${f.init}"/>""")
        append("</SegmentBase></Representation></AdaptationSet>")
    }
    append("</Period></MPD>")
}

/** Bild und Ton über SABR; null, wenn der Client keine SABR-Sitzung anbietet. */
@OptIn(UnstableApi::class)
fun sabr(a: Antwort, maxHoehe: Int, http: DataSource.Factory, bandbreite: BandwidthMeter): MediaSource? {
    if (a.sabrUrl == null || a.sabrKonfig == null) return null
    val bild = a.formate.bestesBild(maxHoehe) ?: return null
    val ton = a.formate.besterTon() ?: return null
    val spuren = listOf(bild, ton).map { SabrStreamInfo.Track(it.alsMedia3(), it.lmt, it.xtags, it.tonspurId, it.drc) }
    val info = SabrStreamInfo(a.videoId, a.dauerMs * 1000, a.sabrUrl, a.sabrKonfig, a.clientName, a.clientVersion, a.osName, a.osVersion, spuren, a.poToken)
    return SabrMediaSource(info, http, bandbreite)
}

@OptIn(UnstableApi::class)
private fun Formatangabe.alsMedia3(): Format {
    val codecs = mime.substringAfter("codecs=\"", "").substringBefore('"')
    return Format.Builder().setId(itag.toString()).setContainerMimeType(mime.substringBefore(';'))
        .setSampleMimeType(MimeTypes.getMediaMimeType(codecs)).setCodecs(codecs).setAverageBitrate(bitrate).setLanguage(sprache)
        .apply { if (!ton) setWidth(breite).setHeight(hoehe).setFrameRate(fps.toFloat()) }.build()
}

/** Gespeicherte Dateien; [bild] fehlt bei nur Ton. */
@OptIn(UnstableApi::class)
fun lokal(context: Context, bild: File?, ton: File): MediaSource {
    val f = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))
    val quellen = listOfNotNull(bild, ton).map { f.createMediaSource(MediaItem.fromUri(Uri.fromFile(it))) }
    return quellen.singleOrNull() ?: MergingMediaSource(*quellen.toTypedArray())
}

@OptIn(UnstableApi::class)
fun Fund.quelle(maxHoehe: Int, bandbreite: BandwidthMeter): MediaSource? {
    val http = DefaultHttpDataSource.Factory().setUserAgent(antwort.userAgent)
    return when {
        antwort.live -> antwort.hlsUrl?.let { HlsMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(it)) }
        weg.sabr -> sabr(antwort, maxHoehe, http, bandbreite)
        else -> direkt(antwort, maxHoehe, http)
    }
}
