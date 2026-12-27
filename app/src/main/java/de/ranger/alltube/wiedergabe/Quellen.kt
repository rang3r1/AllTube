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
import de.ranger.alltube.sprache.Tonart
import de.ranger.alltube.sprache.Tonspur
import de.ranger.alltube.sprache.tonspur
import java.io.File

/** [auto]: Der Player wählt laufend selbst, höchstens [maxHoehe]. [ton] null heißt Originalspur. */
data class Auswahl(val maxHoehe: Int, val auto: Boolean = false, val ton: Tonspur? = null)

/** Höhe, die eine Verbindung mit Reserve schafft. */
internal fun hoeheFuer(bitProSekunde: Long) = when {
    bitProSekunde > 25_000_000 -> 2160
    bitProSekunde > 12_000_000 -> 1440
    bitProSekunde > 5_000_000 -> 1080
    bitProSekunde > 2_500_000 -> 720
    bitProSekunde > 1_200_000 -> 480
    else -> 360
}

/** Bestes Bild bis [maxHoehe], gemessen an der kurzen Seite: Höhe vor Codec (VP9 vor AVC, AV1 zuletzt, weil viele Geräte es nur in Software können). */
fun List<Formatangabe>.bestesBild(maxHoehe: Int): Formatangabe? = filter { it.mime.startsWith("video/") && it.kurzeSeite in 1..maxHoehe }
    .maxWithOrNull(compareBy<Formatangabe>({ it.kurzeSeite }, { codecRang(it.mime) }, { it.bitrate }))

private fun codecRang(mime: String) = when { "vp9" in mime || "vp09" in mime -> 2; "avc1" in mime -> 1; else -> 0 }

/** Alle Höhen in einem Codec, damit der Player ohne Pause umschalten kann. */
fun List<Formatangabe>.bilder(maxHoehe: Int): List<Formatangabe> {
    val bestes = bestesBild(maxHoehe) ?: return emptyList()
    return filter { it.kurzeSeite in 200..bestes.kurzeSeite && codecRang(it.mime) == codecRang(bestes.mime) && it.mime.substringBefore(';') == bestes.mime.substringBefore(';') }
        .groupBy { it.kurzeSeite }.values.map { g -> g.maxBy { it.bitrate } }.sortedBy { it.kurzeSeite }.ifEmpty { listOf(bestes) }
}

/** Bester Ton der [spur], ohne sie der Originalspur; Opus vor AAC, ohne Dynamikkompression. */
fun List<Formatangabe>.besterTon(spur: Tonspur? = null): Formatangabe? =
    filter { it.ton && if (spur?.id != null) it.tonspurId == spur.id else !it.synchronisiert && it.tonspur().art == Tonart.ORIGINAL }
    .maxWithOrNull(compareBy<Formatangabe>({ !it.drc }, { "opus" in it.mime }, { it.bitrate }))

/**
 * Bild und Ton als DASH aus den direkten URLs; null, wenn der Client keine liefert. Bewusst nicht als zwei ganze Dateien:
 * Offene Anfragen über die ganze Datei lässt YouTube minutenlang stehen (gemessen am 25.12.2026), DASH fragt je Segment.
 */
@OptIn(UnstableApi::class)
fun direkt(a: Antwort, w: Auswahl, http: DataSource.Factory, item: MediaItem = MediaItem.EMPTY): MediaSource? {
    val brauchbar = a.formate.filter { it.url != null && it.init != null && it.index != null }
    val bilder = (if (w.auto) brauchbar.bilder(w.maxHoehe) else listOfNotNull(brauchbar.bestesBild(w.maxHoehe))).ifEmpty { return null }
    val ton = brauchbar.besterTon(w.ton) ?: return null
    val manifest = DashManifestParser().parse(Uri.EMPTY, mpd(a.dauerMs, bilder + ton).byteInputStream())
    return DashMediaSource.Factory(http).createMediaSource(manifest, item)
}

internal fun mpd(dauerMs: Long, formate: List<Formatangabe>): String = buildString {
    append("""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" type="static" profiles="urn:mpeg:dash:profile:isoff-on-demand:2011" """)
    append("""mediaPresentationDuration="PT${dauerMs / 1000}S" minBufferTime="PT1.5S"><Period>""")
    for ((mime, gruppe) in formate.groupBy { it.mime.substringBefore(';') }) {
        append("""<AdaptationSet mimeType="$mime">""")
        for (f in gruppe) {
            val codecs = f.mime.substringAfter("codecs=\"", "").substringBefore('"')
            append("""<Representation id="${f.itag}" bandwidth="${f.bitrate}" codecs="$codecs" """)
            if (!f.ton) append("""width="${f.breite}" height="${f.hoehe}" frameRate="${f.fps}"""").append(' ')
            append("""><BaseURL>${f.url!!.replace("&", "&amp;")}</BaseURL><SegmentBase indexRange="${f.index}"><Initialization range="${f.init}"/>""")
            append("</SegmentBase></Representation>")
        }
        append("</AdaptationSet>")
    }
    append("</Period></MPD>")
}

/** Bild und Ton über SABR; null, wenn der Client keine SABR-Sitzung anbietet. */
@OptIn(UnstableApi::class)
fun sabr(a: Antwort, w: Auswahl, http: DataSource.Factory, bandbreite: BandwidthMeter, item: MediaItem = MediaItem.EMPTY): MediaSource? {
    if (a.sabrUrl == null || a.sabrKonfig == null) return null
    // shortcut: SABR schaltet nicht während des Spielens um, die Höhe richtet sich nach der Bandbreite beim Start
    val hoehe = if (w.auto) minOf(w.maxHoehe, hoeheFuer(bandbreite.bitrateEstimate)) else w.maxHoehe
    val bild = a.formate.bestesBild(hoehe) ?: a.formate.filter { !it.ton }.minByOrNull { it.hoehe } ?: return null
    val ton = a.formate.besterTon(w.ton) ?: return null
    val spuren = listOf(bild, ton).map { SabrStreamInfo.Track(it.alsMedia3(), it.lmt, it.xtags, it.tonspurId, it.drc) }
    val info = SabrStreamInfo(a.videoId, a.dauerMs * 1000, a.sabrUrl, a.sabrKonfig, a.clientName, a.clientVersion, a.osName, a.osVersion, spuren, a.poToken)
    return SabrMediaSource(info, http, bandbreite, item.mediaMetadata)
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
fun lokal(context: Context, bild: File?, ton: File, item: MediaItem = MediaItem.EMPTY): MediaSource {
    val f = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))
    val quellen = listOfNotNull(bild, ton).map { f.createMediaSource(item.buildUpon().setUri(Uri.fromFile(it)).build()) }
    return quellen.singleOrNull() ?: MergingMediaSource(*quellen.toTypedArray())
}

@OptIn(UnstableApi::class)
fun Fund.quelle(w: Auswahl, bandbreite: BandwidthMeter, item: MediaItem = MediaItem.EMPTY): MediaSource? {
    val http = DefaultHttpDataSource.Factory().setUserAgent(antwort.userAgent)
    return when {
        antwort.live -> antwort.hlsUrl?.let { HlsMediaSource.Factory(http).createMediaSource(item.buildUpon().setUri(it).build()) }
        weg.sabr -> sabr(antwort, w, http, bandbreite, item)
        else -> direkt(antwort, w, http, item)
    }
}
