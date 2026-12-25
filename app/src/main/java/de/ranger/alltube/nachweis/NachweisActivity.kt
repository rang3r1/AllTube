package de.ranger.alltube.nachweis

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import de.ranger.alltube.quelle.youtube.YtZugang
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Nur für M0: Anmeldung per Gerätecode, damit die Messläufe ein Konto haben. */
class NachweisActivity : Activity() {
    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = TextView(this).apply { textSize = 22f; setTextIsSelectable(true) }
        val knopf = Button(this).apply { setText("Anmelden") }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 160, 48, 48)
            addView(text); addView(knopf)
        })
        scope.launch { text.text = if (YtZugang.istAngemeldet()) "Angemeldet" else "Nicht angemeldet" }
        knopf.setOnClickListener {
            scope.launch {
                YtZugang.anmelden().catch { text.text = "Fehler: ${it.message}" }.collect { text.text = if (it == "ok") "Angemeldet" else it }
            }
        }
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
