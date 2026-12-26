package de.ranger.alltube.daten

import de.ranger.alltube.quelle.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate

class StatistikTest {
    @get:Rule val ordner = TemporaryFolder()
    /** Ein Samstag. */
    private val heute = LocalDate.of(2026, 12, 26)
    private val min = 60_000L
    private fun v(id: String, kanal: String? = "K1") = Video(id, "T$id", kanal = kanal, kanalId = kanal?.let { "UC$it" })
    private fun s(vorTagen: Long, v: Video, minuten: Long, gespart: Long = 0, spruenge: Int = 0) = Sehstueck(heute.minusDays(vorTagen).toEpochDay(), v, minuten * min, gespart, spruenge)

    @Test fun zeitraeumeSchliessenHeuteEin() {
        val alle = listOf(s(0, v("a"), 1), s(6, v("b"), 2), s(7, v("c"), 4), s(29, v("d"), 8), s(30, v("e"), 16), s(364, v("f"), 32), s(366, v("g"), 64))
        assertEquals(listOf(3L, 15L, 63L, 127L), Spanne.entries.map { statistik(alle, it, heute).ms / min })
        assertEquals(listOf(2, 4, 6, 7), Spanne.entries.map { statistik(alle, it, heute).videos })
    }

    @Test fun kanaeleUndVideosNachSehzeit() {
        val st = statistik(listOf(s(0, v("a"), 10), s(1, v("b", "K2"), 25), s(1, v("a"), 10), s(2, v("c"), 9)), Spanne.WOCHE, heute)
        assertEquals(listOf("K1" to 29L, "K2" to 25L), st.kanaele.map { it.kanal.name to it.ms / min })
        assertEquals(listOf(2, 1), st.kanaele.map { it.videos })
        assertEquals(listOf("b" to 25L, "a" to 20L, "c" to 9L), st.laengste.map { it.video.id to it.ms / min })
    }

    @Test fun wochentageBeginnenMontags() =
        assertEquals(listOf(0L, 0L, 0L, 0L, 3L, 7L, 0L), statistik(listOf(s(0, v("a"), 5), s(7, v("a"), 2), s(1, v("a"), 3)), Spanne.MONAT, heute).wochentage.map { it / min })

    @Test fun kurzAngetipptesZaehltNichtAlsVideo() {
        val kurz = Sehstueck(heute.toEpochDay(), v("x"), 4_000)
        val st = statistik(listOf(kurz, s(0, v("a"), 1)), Spanne.WOCHE, heute)
        assertEquals(1, st.videos); assertEquals(64_000, st.ms); assertEquals(listOf("a"), st.laengste.map { it.video.id })
    }

    @Test fun ohneKanalFehltNurDerKanal() {
        val st = statistik(listOf(s(1, v("a"), 5), s(0, v("a", null), 5), s(0, v("b", null), 3)), Spanne.WOCHE, heute)
        assertEquals(listOf("K1" to 10L), st.kanaele.map { it.kanal.name to it.ms / min })
        assertEquals(13, st.ms / min)
    }

    @Test fun rueckgaengigZaehltNichtAlsGespart() {
        val st = statistik(listOf(s(0, v("a"), 1, 30_000, 2), s(0, v("a"), 1, -10_000, -1)), Spanne.WOCHE, heute)
        assertEquals(20_000, st.gespartMs); assertEquals(1, st.spruenge)
    }

    @Test fun nichtsGesehenIstLeer() = statistik(emptyList(), Spanne.GESAMT, heute).let { assertEquals(0, it.ms); assertEquals(List(7) { 0L }, it.wochentage) }

    @Test fun speicherFasstJeTagUndVideoZusammen() {
        val d = ordner.root.resolve("s")
        var tag = heute.toEpochDay() - 1
        Sehzeit(d) { tag }.apply { merken(v("a", null), min); merken(v("a"), min, "bild", 5_000, 1); tag++; merken(v("a"), min) }
        val alle = Sehzeit(d) { tag }.alle()
        assertEquals(listOf(2 * min, min), alle.map { it.ms })
        assertEquals("K1", alle[0].video.kanal); assertEquals("bild", alle[0].kanalBild); assertEquals(5_000, alle[0].gespartMs)
        assertEquals(2, d.readLines().count { it.isNotBlank() })
        assertEquals(alle, Sehzeit(d) { tag }.alle())
    }

    @Test fun abgerisseneZeileKostetNurSichSelbst() {
        val d = ordner.root.resolve("s")
        val z = Sehzeit(d) { 1 }
        z.merken(v("a"), min); d.appendText("\n{\"tag\":1,\"vid"); z.merken(v("b"), min)
        assertEquals(listOf("a", "b"), z.alle().map { it.video.id })
        z.leeren()
        assertEquals(emptyList<Sehstueck>(), z.alle())
    }

    @Test fun nichtsGespieltSchreibtNichts() { val d = ordner.root.resolve("s"); Sehzeit(d) { 1 }.merken(v("a"), 0); assertEquals(false, d.exists()) }

    @Test fun ersterTagIstNullFuerGesamt() = assertNull(Spanne.GESAMT.ab(heute))
}
