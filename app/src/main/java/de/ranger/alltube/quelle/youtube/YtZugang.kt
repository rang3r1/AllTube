package de.ranger.alltube.quelle.youtube

import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.mediaserviceinterfaces.data.NotificationState
import com.liskovsoft.mediaserviceinterfaces.oauth.Account
import com.liskovsoft.youtubeapi.auth.V2.AuthService
import com.liskovsoft.youtubeapi.common.helpers.PostDataHelper
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.service.internal.YouTubeAccountManager
import de.ranger.alltube.daten.themenname
import de.ranger.alltube.quelle.Abschnitt
import de.ranger.alltube.quelle.Abschnittsart
import de.ranger.alltube.quelle.Art
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Bewertung
import de.ranger.alltube.quelle.Chatzeile
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Eintrag
import de.ranger.alltube.quelle.Glocke
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Kanalangaben
import de.ranger.alltube.quelle.Kanalsortierung
import de.ranger.alltube.quelle.Kapitel
import de.ranger.alltube.quelle.Kommentar
import de.ranger.alltube.quelle.Kommentare
import de.ranger.alltube.quelle.Konto
import de.ranger.alltube.quelle.Liste
import de.ranger.alltube.quelle.Playlist
import de.ranger.alltube.quelle.Playlistwahl
import de.ranger.alltube.quelle.Reiter
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.alsParams
import de.ranger.alltube.quelle.nachAlter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLDecoder
import java.util.Base64

/**
 * Einziger Weg zu MediaServiceCore. Dessen Singletons sind nicht threadsicher, deshalb laufen alle Aufrufe nacheinander auf IO.
 * Unter dem Mutex nur kurze Aufrufe; das Warten auf den Gerätecode, der Chat und fremde Dienste laufen daneben.
 */
object YtZugang : Videoquelle {
    private val mutex = Mutex()
    private val waechter by lazy { HttpWaechter().einhaengen() }
    private val anmeldung get() = YouTubeSignInService.instance()
    private val dienste get() = YouTubeServiceManager.instance()

    internal suspend fun <T> aufruf(block: () -> T): T = withContext(Dispatchers.IO) { mutex.withLock { waechter.fehler = null; block() } }
    /** Mit aufgefrischter Anmeldung; ohne sie liefert YouTube leere Listen statt eines Fehlers. */
    private suspend fun <T> imKonto(block: () -> T): T = aufruf { konten0(); anmeldung.checkAuth(); block() }
    private suspend fun <T> daneben(block: () -> T): T = withContext(Dispatchers.IO) { waechter; block() }
    /** Lehnt YouTube ab, erfährt es der Aufrufer. */
    private suspend fun aktion(block: () -> Unit) = imKonto { block(); abgelehnt() }
    private fun abgelehnt() { waechter.fehler?.let { throw IOException(it) } }
    /** Leer nach einem Fehler heißt gestört, nicht „nichts da“. Bei Abos zählt jeder Fehler: MediaServiceCore springt dort mit einer alten Kopie ein. */
    private fun <T> List<T>.oderFehler() = also { if (it.isEmpty()) abgelehnt() }
    private fun Liste.oderFehler() = also { it.eintraege.oderFehler() }

    override suspend fun laden(client: String, id: String): Antwort? = aufruf { YtBruecke.laden(client, id) }

    // Listen

    /** Offene Gruppen reihum: jede Ladung führt eine fort. */
    private class Weiter(val gruppen: List<MediaGroup>)

    private fun liste(gruppen: List<MediaGroup?>?): Liste {
        val g = gruppen.orEmpty().filterNotNull()
        return Liste(g.flatMap { it.mediaItems.orEmpty() }.mapNotNull { it?.eintrag() }.distinctBy { it.id }, g.filter { it.nextPageKey != null }.ifEmpty { null }?.let(::Weiter))
    }

    override suspend fun weiter(l: Liste): Liste {
        val w = l.weiter as? Weiter ?: return Liste(emptyList())
        return aufruf {
            val neu = dienste.contentService.continueGroup(w.gruppen.first())
            if (neu == null) abgelehnt()
            val rest = w.gruppen.drop(1) + listOfNotNull(neu?.takeIf { it.nextPageKey != null })
            Liste(neu?.mediaItems.orEmpty().mapNotNull { it?.eintrag() }, rest.ifEmpty { null }?.let(::Weiter))
        }
    }

    override suspend fun bereich(b: Bereich) = imKonto { liste(YtBruecke.bereich(b)).oderFehler() }
    // Die erste Reihe ist „Empfohlen“ und steckt schon in „Für dich“
    override suspend fun themen() = imKonto {
        YtBruecke.startreihen().oderFehler().drop(1).filter { !it.title.isNullOrBlank() }.map { Reiter(themenname(it.title), liste(listOf(it))) }.filter { it.liste.videos.isNotEmpty() }.distinctBy { it.titel }
    }
    override suspend fun suche(text: String, filter: Suchfilter) = suche(text, filter.alsParams())
    suspend fun suche(text: String, params: String?): Liste = aufruf { liste(YtBruecke.suche(text, params)).oderFehler() }
    override suspend fun suchvorschlaege(text: String): List<String> = daneben { dienste.contentService.getSearchTags(text).orEmpty().filterNotNull() }
    override suspend fun abos() = imKonto { liste(listOf(dienste.contentService.subscriptions)).also { abgelehnt() } }
    /**
     * Nicht über YouTubes RSS-Feed: Der antwortet meist mit 503 (ADR 0004). Ein einzelner Kanal lädt weiter nach, mehrere enden bei 15 Videos je Kanal.
     * shortcut: zwei Abrufe je Kanal nacheinander, bei sehr vielen Lieblingen ohne Konto langsam.
     */
    override suspend fun neuesVon(kanaele: List<Kanal>): Liste {
        kanaele.singleOrNull()?.let { k -> return kanalVideos(k.id, Kanalsortierung.NEUESTE).let { Liste(nachAlter(listOf(k to it.videos)), it.weiter) } }
        val je = kanaele.map { k ->
            try {
                Result.success(k to kanalVideos(k.id, Kanalsortierung.NEUESTE).videos.take(15))
            } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
        }
        // Ein gestörter Kanal nimmt den anderen nichts weg
        if (je.isNotEmpty() && je.all { it.isFailure }) je.first().getOrThrow()
        return Liste(nachAlter(je.mapNotNull { it.getOrNull() }))
    }
    override suspend fun verlauf() = imKonto { liste(listOf(dienste.contentService.history)).oderFehler() }
    override suspend fun playlist(id: String) = imKonto { liste(YtBruecke.kanal("VL$id")).oderFehler() }
    override suspend fun kanalsuche(id: String, text: String) = aufruf { liste(listOf(dienste.contentService.getChannelSearch(id, jsonText(text)))).oderFehler() }

    override suspend fun playlists(): List<Playlist> = imKonto {
        var g: MediaGroup? = YtBruecke.playlists()
        val alle = mutableListOf<Playlist>()
        // shortcut: höchstens fünf Ladungen, reicht für rund 150 Playlists
        repeat(5) {
            alle += g?.mediaItems.orEmpty().mapNotNull { it?.eintrag() as? Playlist }
            g = g?.takeIf { it.nextPageKey != null }?.let { dienste.contentService.continueGroup(it) }
        }
        alle.distinctBy { it.id }.oderFehler()
    }

    override suspend fun kanaele(): List<Kanal> = imKonto {
        dienste.contentService.subscribedChannelsByNewContent?.mediaItems.orEmpty().filterNotNull().mapNotNull { m ->
            YtBruecke.kanalId(m)?.let { Kanal(it, m.title.orEmpty(), m.cardImageUrl, neu = m.hasNewContent()) }
        }.distinctBy { it.id }.also { abgelehnt() }
    }

    override suspend fun kanal(id: String): List<Reiter> = aufruf {
        YtBruecke.kanal(id).oderFehler().filterNotNull().filter { !it.isEmpty }.map { Reiter(it.title.orEmpty(), liste(listOf(it))) }.filter { it.liste.eintraege.isNotEmpty() }
    }

    override suspend fun kanalVon(handle: String): String? = aufruf { kanalanfrage(handle) }.let { daneben { kanalIdAus(it) } }

    override suspend fun kanalangaben(id: String): Kanalangaben? {
        suspend fun frage(teil: String) = aufruf { PostDataHelper.createQueryWeb(teil) }.let { daneben { browse(it) } }
        val seite = frage("\"browseId\":\"${jsonText(id)}\"")
        val info = infoSchluessel(seite)?.let { try { frage("\"continuation\":\"${jsonText(it)}\"") } catch (e: CancellationException) { throw e } catch (e: Exception) { null } }
        return kanalangaben(seite, info)
    }

    override suspend fun kanalVideos(id: String, sortierung: Kanalsortierung): Liste {
        // YouTube nennt die Sortierungen nur übersetzt; die Reihenfolge neueste, beliebt, älteste ist fest
        val sortiert = aufruf { YtBruecke.sortierungen(id).getOrNull(sortierung.ordinal)?.let { liste(listOf(dienste.contentService.continueGroup(it))).oderFehler() } }
        // Kanäle mit wenigen Videos haben keine Sortierung
        return sortiert ?: kanal(id).firstOrNull { r -> r.liste.videos.any { !it.short } }?.liste ?: Liste(emptyList())
    }

    private fun MediaItem.eintrag(): Eintrag? {
        val unterzeile = secondTitle?.toString().orEmpty()
        videoId?.let { v ->
            val bild = cardImageUrl ?: "https://i.ytimg.com/vi/$v/mqdefault.jpg"
            return Video(
                v, title.orEmpty(), unterzeile, maxOf(0, durationMs), bild, isLive, kanalname(author, unterzeile), channelId?.takeIf { it.startsWith("UC") },
                percentWatched.coerceIn(0, 100), isShorts, isUpcoming, feedbackToken,
            )
        }
        channelId?.takeIf { it.startsWith("UC") }?.let { return Kanal(it, title.orEmpty(), cardImageUrl, unterzeile, hasNewContent()) }
        val p = playlistId ?: channelId?.takeIf { it.startsWith("VL") }?.removePrefix("VL")
        return p?.let { Playlist(it, title.orEmpty(), cardImageUrl, listOf(badgeText.orEmpty(), unterzeile).filter(String::isNotEmpty).joinToString(", ")) }
    }

    // Videoseite

    override suspend fun details(id: String): Details? = imKonto {
        val m = YtBruecke.details(id) ?: return@imKonto null
        fun String?.oderNull() = this?.trim()?.ifEmpty { null }
        Details(
            m.title.oderNull(), m.author.oderNull(), m.channelId.oderNull(), m.authorImageUrl.oderNull(), m.subscriberCount.oderNull(), m.viewCount.oderNull(),
            m.publishedDate.oderNull(), m.likeCount.oderNull(), m.description.oderNull(),
            m.chapters.orEmpty().filterNotNull().map { Kapitel(it.title.orEmpty(), it.startTimeMs, it.cardImageUrl.oderNull()) },
            liste(m.suggestions).videos.filter { it.id != id }, m.isSubscribed,
            when (m.likeStatus) { MediaItemMetadata.LIKE_STATUS_LIKE -> Bewertung.MAG; MediaItemMetadata.LIKE_STATUS_DISLIKE -> Bewertung.MAG_NICHT; else -> Bewertung.KEINE },
            m.commentsKey.oderNull(), m.liveChatKey.oderNull(), m.notificationStates.orEmpty().filterNotNull().map { Glocke(it.title.orEmpty(), it.isSelected, it) }, id,
        )
    }

    override suspend fun kommentare(schluessel: String): Kommentare = aufruf {
        kommentareAus(dienste.commentsService.getCommentsObserve(schluessel).blockingFirst())
    }

    override fun chat(schluessel: String): Flow<Chatzeile> = callbackFlow {
        val abo = dienste.liveChatService.openLiveChatObserve(schluessel).subscribe(
            { trySend(Chatzeile(it.id.orEmpty(), it.authorName.orEmpty(), it.message.orEmpty(), it.authorPhoto)) }, { close() }, { close() },
        )
        awaitClose { abo.dispose() }
    }.flowOn(Dispatchers.IO)

    override suspend fun abschnitte(id: String, arten: Set<Abschnittsart>): List<Abschnitt> = daneben {
        if (arten.isEmpty()) return@daneben emptyList()
        dienste.mediaItemService.getSponsorSegments(id, arten.map { it.schluessel }.toSet()).orEmpty().filterNotNull().mapNotNull { s ->
            arten.firstOrNull { it.schluessel == s.category }?.takeIf { s.action == null || s.action == "skip" }?.let { Abschnitt(s.startMs, s.endMs, it) }
        }.filter { it.bisMs > it.vonMs }
    }

    override suspend fun dislikes(id: String): String? = daneben { dienste.mediaItemService.getDislikeDataObserve(id).blockingFirst().dislikeCount }
    override suspend fun sachtitel(id: String): String? = daneben { dienste.mediaItemService.getDeArrowDataObserve(id).blockingFirst().title }
    override suspend fun originaltitel(id: String): String? = daneben { dienste.mediaItemService.getUnlocalizedTitleObserve(id).blockingFirst() }

    // Aktionen im Konto

    override suspend fun bewerten(id: String, b: Bewertung) = aktion { YtBruecke.bewerten(id, b) }
    override suspend fun abonnieren(kanalId: String, an: Boolean) = aktion { YtBruecke.abonnieren(kanalId, an) }
    override suspend fun glocke(g: Glocke) = aktion { dienste.notificationsService.setNotificationState(g.schluessel as NotificationState) }
    override suspend fun position(id: String, sekunden: Float) = imKonto { if (anmeldung.isSigned) dienste.mediaItemService.updateHistoryPosition(id, sekunden) }
    override suspend fun keinInteresse(schluessel: String) = aktion { dienste.mediaItemService.markAsNotInterested(schluessel) }
    override suspend fun verlaufLeeren() = aktion { dienste.contentService.clearHistory() }
    override suspend fun playlistwahl(videoId: String) = imKonto {
        YtBruecke.playlistwahl(videoId).oderFehler().filter { it?.playlistId != null }.map { Playlistwahl(it.playlistId, it.title.orEmpty(), it.isSelected) }
    }
    override suspend fun inPlaylist(playlistId: String, videoId: String, drin: Boolean) = aktion { YtBruecke.inPlaylist(playlistId, videoId, drin) }
    override suspend fun playlistAnlegen(name: String, videoId: String?) = aktion { YtBruecke.playlistAnlegen(jsonText(name), videoId) }
    override suspend fun playlistUmbenennen(id: String, name: String) = aktion { YtBruecke.playlistUmbenennen(id, jsonText(name)) }
    override suspend fun playlistLoeschen(id: String) = aktion { YtBruecke.playlistLoeschen(id) }

    // Konto

    override suspend fun angemeldet() = istAngemeldet()
    suspend fun istAngemeldet(): Boolean = aufruf { konten0(); anmeldung.isSigned }

    // MediaServiceCore liest gespeicherte Konten erst verzögert ein; ohne dieses Einlesen wirkt der Start abgemeldet
    private fun konten0(): List<Account> {
        val verwalter = YouTubeAccountManager.instance(anmeldung)
        if (verwalter.accounts.isNullOrEmpty()) verwalter.init()
        return verwalter.accounts.orEmpty().filterNotNull()
    }

    override suspend fun konten() = aufruf { konten0().map { Konto(it.id, it.name ?: it.email.orEmpty(), it.avatarImageUrl, it.isSelected) } }
    override suspend fun kontoWaehlen(id: Int) = aufruf { konten0().firstOrNull { it.id == id }?.let { anmeldung.selectAccount(it) } ?: Unit }
    override suspend fun kontoEntfernen(id: Int) = aufruf { konten0().firstOrNull { it.id == id }?.let { anmeldung.removeAccount(it) } ?: Unit }

    override fun anmelden(): Flow<String> = flow {
        val auth = AuthService.instance()
        val code = auth.userCode ?: throw IOException("Kein Gerätecode")
        emit("${code.verificationUrl} ${code.userCode}")
        repeat(600) {
            delay(3_000)
            // Ein einzelner Netzfehler darf den Code nicht verwerfen
            val refresh = runCatching { auth.getAccessToken(code.deviceCode)?.refreshToken }.getOrNull() ?: return@repeat
            // Privat in MediaServiceCore, das Submodul bleibt unverändert
            aufruf {
                YouTubeAccountManager::class.java.getDeclaredMethod("persistRefreshToken", String::class.java)
                    .apply { isAccessible = true }.invoke(YouTubeAccountManager.instance(anmeldung), refresh)
            }
            emit("ok")
            return@flow
        }
        throw IOException("Gerätecode nicht freigegeben")
    }.flowOn(Dispatchers.IO)
}

/**
 * MediaServiceCore nennt als Autor je nach Liste „Kanal • @handle“, ein Abzeichen wie „4K“ oder die ganze Unterzeile. Diese lautet
 * „Kanal • Aufrufe • Alter“, auf Kanalseiten ohne Kanal. Lieber kein Name als ein falscher: Die Videoseite trägt ihn nach.
 */
internal fun kanalname(autor: String?, unterzeile: String): String? =
    (if (autor != null && " • @" in autor) autor.substringBefore(" • @") else unterzeile.split(" • ").takeIf { it.size > 2 }?.first())?.trim()?.ifEmpty { null }

/** isEmpty heißt in MediaServiceCore „ohne Antworten“, nicht „ohne Inhalt“. Ohne ID kommt nur der Elternkommentar, der seinen Antworten voransteht. */
internal fun kommentareAus(g: CommentGroup) = Kommentare(g.comments.orEmpty().filterNotNull().filter { it.id != null }.map {
    Kommentar(it.id.orEmpty(), it.message.orEmpty(), it.authorName.orEmpty(), it.authorPhoto, it.publishedDate.orEmpty(), it.likeCount.orEmpty(), it.nestedCommentsKey.takeIf { _ -> !it.isEmpty }, it.replyCount.orEmpty())
}, g.nextCommentsKey)

/**
 * Kanal-ID eines Abo-Tabs. Meist ist die browseId schon „UC…“; bei vielen Abos zeigt sie aber auf „FEsubscriptions“, und die
 * Kanal-ID steckt base64-kodiert in den params.
 */
internal fun kanalId(browseId: String?, params: String?): String? {
    if (browseId?.startsWith("UC") == true) return browseId
    val roh = params?.let { runCatching { Base64.getUrlDecoder().decode(URLDecoder.decode(it, "UTF-8").trimEnd('=')) }.getOrNull() }
    return roh?.let { KANAL_ID.find(String(it, Charsets.ISO_8859_1))?.value }
}

private val KANAL_ID = Regex("UC[A-Za-z0-9_-]{22}")

/** MediaServiceCore setzt Playlist-Namen roh in den JSON-Körper; ein Anführungszeichen im Namen würde ihn sonst zerbrechen. */
internal fun jsonText(s: String): String = buildString {
    s.forEach { c ->
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
}
