package de.ranger.alltube.sprache

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException

/** Holt [url] von youtube.com mit Androids Browser-Unterbau statt mit HttpURLConnection. Eine leere eigene Seite, danach wieder weg. */
@SuppressLint("SetJavaScriptEnabled")
suspend fun browserabruf(context: Context, url: String): String = withContext(Dispatchers.Main) {
    val antwort = CompletableDeferred<String>()
    val geladen = CompletableDeferred<Unit>()
    val v = WebView(context)
    try {
        v.settings.javaScriptEnabled = true
        v.addJavascriptInterface(object { @JavascriptInterface fun da(s: String) { antwort.complete(s) } }, "app")
        v.webViewClient = object : WebViewClient() { override fun onPageFinished(view: WebView?, url: String?) { geladen.complete(Unit) } }
        v.loadDataWithBaseURL("https://www.youtube.com/", "<html></html>", "text/html", "utf-8", null)
        withTimeout(20_000) {
            geladen.await()
            v.evaluateJavascript("fetch(${JSONObject.quote(url)}).then(async r=>app.da(r.status+'|'+(await r.text()))).catch(e=>app.da('0 '+e+'|'))", null)
            antwort.await()
        }.also { Log.i("AllTube", "Untertitel über Browser: ${it.substringBefore('|')}, ${it.length} Zeichen") }.let { if (it.startsWith("200|")) it.substring(4) else throw IOException("HTTP ${it.substringBefore('|')}") }
    } finally { v.destroy() }
}
