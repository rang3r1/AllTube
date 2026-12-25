package de.ranger.alltube.quelle.youtube

import com.liskovsoft.mediaserviceinterfaces.oauth.Account
import com.liskovsoft.youtubeapi.auth.V2.AuthService
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.service.internal.YouTubeAccountManager
import de.ranger.alltube.quelle.Art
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
object YtZugang {
    private val mutex = Mutex()
    private val anmeldung get() = YouTubeSignInService.instance()

    internal suspend fun <T> aufruf(block: () -> T): T = withContext(Dispatchers.IO) { mutex.withLock { block() } }

    /** Einträge in Start, Musik, Gaming, Nachrichten und Live. Start ist ohne Konto bei YouTube leer. */
    suspend fun bereiche(): List<Int> = aufruf { YtBruecke.bereiche().toList() }

    /** [client] ist der Name eines Clients in MediaServiceCore; null, wenn YouTube nicht antwortet. */
    suspend fun laden(client: String, videoId: String): Antwort? = aufruf { YtBruecke.laden(client, videoId) }

    /** [params] aus Suchfilter.alsParams. */
    suspend fun suche(text: String, params: String?): List<Treffer> = aufruf {
        YtBruecke.suche(text, params).flatMap { it.mediaItems.orEmpty() }.filterNotNull().map { m ->
            // m.type ist bei Suchtreffern nicht gesetzt, die Kennungen sind es
            val art = when {
                m.videoId != null -> Art.VIDEO
                m.channelId?.startsWith("UC") == true -> Art.KANAL
                else -> Art.PLAYLIST
            }
            Treffer(m.videoId, art, m.title.orEmpty(), maxOf(0, m.durationMs), m.secondTitle?.toString().orEmpty(), m.isLive)
        }
    }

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
        repeat(200) {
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
