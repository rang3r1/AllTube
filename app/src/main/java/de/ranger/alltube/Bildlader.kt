package de.ranger.alltube

import android.content.Context
import coil3.ImageLoader
import coil3.intercept.Interceptor
import coil3.network.HttpException
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.ErrorResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import kotlinx.coroutines.delay

/** Coil versucht ein gescheitertes Bild nie erneut; nach einer kurzen Netzstörung bliebe es leer, bis die Liste neu entsteht. */
fun bildlader(context: Context) = ImageLoader.Builder(context).components {
    add(Interceptor { kette -> wiederholt({ it is ErrorResult && lohntErneut(it.throwable) }) { kette.proceed() } })
    // Ktor wartet sonst 100 s auf eine tote Verbindung
    add(KtorNetworkFetcherFactory(HttpClient(Android) { engine { connectTimeout = 10_000; socketTimeout = 10_000 } }))
}.build()

/** Was es nicht gibt, gibt es auch gleich nicht. 504 meldet Coil selbst, wenn das Netz fehlt. */
fun lohntErneut(e: Throwable) = e !is HttpException || e.response.code >= 500

/** Bis zu sechs weitere Versuche in rund einer Minute; scrollt das Bild weg, bricht Coil ab. */
suspend fun <T> wiederholt(gescheitert: (T) -> Boolean, versuch: suspend () -> T): T {
    var pause = 1_000L
    repeat(6) {
        val r = versuch()
        if (!gescheitert(r)) return r
        delay(pause)
        pause *= 2
    }
    return versuch()
}
