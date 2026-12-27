package de.ranger.alltube.quelle.youtube

import de.ranger.alltube.quelle.Kanalangaben
import de.ranger.alltube.quelle.Kanallink
import com.liskovsoft.youtubeapi.common.helpers.PostDataHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

/** Fragt YouTube wie ein Browser und ohne Konto; die Fernseh-Antwort von MediaServiceCore nennt nichts über den Kanal. */
internal fun browse(koerper: String): JSONObject = frage("browse", koerper) ?: throw IOException("HTTP 404")

/** Zu „@name“. Nicht über MediaServiceCore: Das findet manche Handles nicht. */
internal fun kanalanfrage(handle: String): String =
    PostDataHelper.createQueryWeb("\"url\":\"https://www.youtube.com/${URLEncoder.encode(handle, "UTF-8").replace("%40", "@")}\"")
internal fun kanalIdAus(anfrage: String): String? = (finde(frage("navigation/resolve_url", anfrage), "browseId") as? String)?.takeIf { it.startsWith("UC") }

/** Null bei 404. */
private fun frage(pfad: String, koerper: String): JSONObject? {
    val c = (URL("https://www.youtube.com/youtubei/v1/$pfad?prettyPrint=false").openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000; readTimeout = 15_000; doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("User-Agent", "Mozilla/5.0")
    }
    try {
        c.outputStream.use { it.write(koerper.toByteArray()) }
        if (c.responseCode == 404) return null
        return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
    } finally { c.disconnect() }
}

/** Erster Wert mit diesem Namen, egal wie tief; YouTube verschiebt die Ebenen darüber öfter als die Namen. */
private fun finde(o: Any?, name: String): Any? = when (o) {
    is JSONObject -> o.opt(name) ?: o.keys().asSequence().firstNotNullOfOrNull { finde(o.opt(it), name) }
    is JSONArray -> (0 until o.length()).firstNotNullOfOrNull { finde(o.opt(it), name) }
    else -> null
}

private fun JSONObject.text(name: String) = when (val w = opt(name)) { is JSONObject -> w.optString("content"); is String -> w; else -> "" }.trim().ifEmpty { null }

/** Schlüssel für die zweite Anfrage. Nur aus dem Kopf: weiter unten führen gleichnamige Schlüssel zu anderen Listen. */
internal fun infoSchluessel(seite: JSONObject): String? = finde(finde(seite.opt("header"), "showEngagementPanelEndpoint"), "token") as? String

/** [info] ist die Antwort auf [infoSchluessel]; ohne sie bleiben Handle und Beschreibung. */
internal fun kanalangaben(seite: JSONObject, info: JSONObject?): Kanalangaben? {
    val kopf = finde(seite.opt("metadata"), "channelMetadataRenderer") as? JSONObject
    val i = finde(info, "aboutChannelViewModel") as? JSONObject
    if (kopf == null && i == null) return null
    val links = i?.optJSONArray("links")
    return Kanalangaben(
        (i?.text("canonicalChannelUrl") ?: kopf?.text("vanityChannelUrl"))?.substringAfterLast('/')?.takeIf { it.startsWith("@") }?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) },
        i?.text("description") ?: kopf?.text("description"),
        (0 until (links?.length() ?: 0)).mapNotNull { (finde(links!!.opt(it), "channelExternalLinkViewModel") as? JSONObject)?.let(::kanallink) },
        i?.text("subscriberCountText"), i?.text("videoCountText"), i?.text("viewCountText"), i?.text("joinedDateText"), i?.text("country"),
    )
}

/** YouTube schickt über eine Weiterleitung mit Zählung; das eigentliche Ziel steht in q. */
private fun kanallink(l: JSONObject): Kanallink? {
    val adresse = l.text("link") ?: return null
    val roh = (finde(l.opt("link"), "urlEndpoint") as? JSONObject)?.optString("url").orEmpty()
    val ziel = if ("/redirect?" in roh) Regex("[?&]q=([^&]+)").find(roh)?.let { runCatching { URLDecoder.decode(it.groupValues[1], "UTF-8") }.getOrNull() } else roh
    return Kanallink(l.text("title") ?: adresse, adresse, ziel?.takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: "https://$adresse")
}
