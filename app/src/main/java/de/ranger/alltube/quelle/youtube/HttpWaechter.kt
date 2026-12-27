package de.ranger.alltube.quelle.youtube

import com.liskovsoft.sharedutils.okhttp.OkHttpManager
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** MediaServiceCore macht aus HTTP-Fehlern `null`. Hier steht, ob YouTubes letzte Antwort einer war. */
internal class HttpWaechter : Interceptor {
    @Volatile var fehler: IOException? = null

    override fun intercept(chain: Interceptor.Chain): Response {
        val anfrage = chain.request()
        // Fremde Dienste laufen gleichzeitig
        if (!anfrage.url().encodedPath().startsWith("/youtubei/v1/")) return chain.proceed(anfrage)
        try {
            return chain.proceed(anfrage).also { fehler = if (it.isSuccessful) null else IOException("HTTP ${it.code()}") }
        } catch (e: IOException) { fehler = e; throw e }
    }

    /** Vor dem ersten Abruf: MediaServiceCore leitet seinen Client einmalig von diesem ab. Das Feld ist privat, das Submodul bleibt unverändert. */
    fun einhaengen() = apply {
        val m = OkHttpManager.instance()
        OkHttpManager::class.java.getDeclaredField("mClient").apply { isAccessible = true }.set(m, m.client.newBuilder().addInterceptor(this).build())
    }
}
