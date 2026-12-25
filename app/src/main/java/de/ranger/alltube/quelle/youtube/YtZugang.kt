package de.ranger.alltube.quelle.youtube

import com.liskovsoft.mediaserviceinterfaces.oauth.Account
import com.liskovsoft.youtubeapi.auth.V2.AuthService
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.service.internal.YouTubeAccountManager
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import de.ranger.alltube.quelle.Art
import de.ranger.alltube.quelle.Bereich
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Kapitel
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Video
import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.alsParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Einziger Weg zu MediaServiceCore. Dessen Singletons sind nicht threadsicher, deshalb laufen alle Aufrufe nacheinander auf IO.
 * Unter dem Mutex nur kurze Aufrufe; das Warten auf den Gerätecode läuft daneben.
 */
object YtZugang : Videoquelle {
    private val mutex = Mutex()
    private val anmeldung get() = YouTubeSignInService.instance()

    internal suspend fun <T> aufruf(block: () -> T): T = withContext(Dispatchers.IO) { mutex.withLock { block() } }

    /** Einträge in Start, Musik, Gaming, Nachrichten und Live. Start ist ohne Konto bei YouTube leer. */
    suspend fun bereiche(): List<Int> = aufruf { YtBruecke.bereiche().toList() }

    override suspend fun laden(client: String, id: String): Antwort? = aufruf { YtBruecke.laden(client, id) }

    /** [params] aus Suchfilter.alsParams. */
    suspend fun suche(text: String, params: String?): List<Treffer> = aufruf {
        YtBruecke.suche(text, params).treffer()
    }

    override suspend fun suche(text: String, filter: Suchfilter) = suche(text, filter.alsParams()).videos()

    override suspend fun bereich(b: Bereich) = aufruf { YtBruecke.bereich(b).treffer().videos() }

    override suspend fun details(id: String): Details? = aufruf {
        val m = YtBruecke.details(id) ?: return@aufruf null
        fun String?.oderNull() = this?.trim()?.ifEmpty { null }
        Details(
            m.title.oderNull(), m.author.oderNull(), m.authorImageUrl.oderNull(), m.subscriberCount.oderNull(), m.viewCount.oderNull(),
            m.publishedDate.oderNull(), m.likeCount.oderNull(), m.description.oderNull(),
            m.chapters.orEmpty().filterNotNull().map { Kapitel(it.title.orEmpty(), it.startTimeMs) },
            m.suggestions.orEmpty().treffer().videos().filter { it.id != id },
        )
    }

    private fun List<MediaGroup?>.treffer() = flatMap { it?.mediaItems.orEmpty() }.filterNotNull().map { m ->
        // m.type ist bei Suchtreffern nicht gesetzt, die Kennungen sind es
        val art = when {
            m.videoId != null -> Art.VIDEO
            m.channelId?.startsWith("UC") == true -> Art.KANAL
            else -> Art.PLAYLIST
        }
        Treffer(m.videoId, art, m.title.orEmpty(), maxOf(0, m.durationMs), m.secondTitle?.toString().orEmpty(), m.isLive, m.cardImageUrl)
    }

    private fun List<Treffer>.videos() = filter { it.videoId != null }.distinctBy { it.videoId }.map {
        Video(it.videoId!!, it.titel, it.zusatz, it.dauerMs, it.bildUrl ?: "https://i.ytimg.com/vi/${it.videoId}/mqdefault.jpg", it.live)
    }

    override suspend fun angemeldet() = istAngemeldet()

    suspend fun istAngemeldet(): Boolean = aufruf { konten(); anmeldung.isSigned }

    // MediaServiceCore liest gespeicherte Konten erst verzögert ein; ohne dieses Einlesen wirkt der Start abgemeldet
    private fun konten(): List<Account> {
        val verwalter = YouTubeAccountManager.instance(anmeldung)
        if (verwalter.accounts.isNullOrEmpty()) verwalter.init()
        return verwalter.accounts.orEmpty()
    }

    /** Erst Adresse und Gerätecode, nach der Freigabe „ok“. */
    fun anmelden(): Flow<String> = flow {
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
