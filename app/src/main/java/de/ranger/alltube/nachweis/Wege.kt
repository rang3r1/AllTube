package de.ranger.alltube.nachweis

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.source.MediaSource
import de.ranger.alltube.quelle.youtube.Antwort
import de.ranger.alltube.quelle.youtube.Formatangabe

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
