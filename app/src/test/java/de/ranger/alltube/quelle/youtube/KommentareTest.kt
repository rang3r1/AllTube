package de.ranger.alltube.quelle.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Gekürzte echte Antworten vom 27.12.2026, Namen und Texte ersetzt. */
class KommentareTest {
    private fun inhalt(id: String, text: String, schluessel: String?, antworten: String?) = """{"commentRenderer":{"commentId":"$id","authorText":{"simpleText":"@wer"},
        "contentText":{"runs":[{"text":"$text"}]},"publishedTimeText":{"simpleText":"vor 7 Jahren"},"voteCount":{"simpleText":"3336"}""" +
        schluessel?.let { ""","detailViewEndpoint":{"showEngagementPanelEndpoint":{"engagementPanel":{"engagementPanelSectionListRenderer":{"content":{"sectionListRenderer":{"contents":[
            {"itemSectionRenderer":{"continuations":[{"reloadContinuationData":{"continuation":"$it"}}]}}]}}}}}}""" }.orEmpty() +
        antworten?.let { ""","repliesCount":{"accessibility":{"accessibilityData":{"label":"$it Antworten"}},"simpleText":"$it"}""" }.orEmpty() + "}}"
    private fun faden(id: String, text: String, antworten: String? = null) = """{"commentThreadRenderer":{"comment":${inhalt(id, text, "k$id", antworten)}}}"""
    private fun seite(vararg eintraege: String) = kommentareAus(Kommentarantwort.aus(
        """{"continuationContents":{"itemSectionContinuation":{"contents":[${eintraege.joinToString()}],"continuations":[{"nextContinuationData":{"continuation":"weiter"}}]}}}""",
    ))

    @Test fun kommentarOhneAntwortenBleibt() {
        val k = seite(faden("a", "Mit", "8"), faden("b", "Ohne"))
        assertEquals(listOf("Mit", "Ohne"), k.liste.map { it.text })
        assertEquals("ka", k.liste[0].antworten)
        assertEquals("8\u00a0Antworten", k.liste[0].antwortZahl)
        assertNull("kein Knopf, der ins Leere führt", k.liste[1].antworten)
        assertEquals("weiter", k.weiter)
    }

    /** YouTube stellt den Antworten den Kommentar voran, zu dem sie gehören. */
    @Test fun antwortenKommenOhneIhrenElternkommentar() {
        val k = seite(inhalt("a", "Eltern", null, "2"), faden("a.1", "Eins"), faden("a.2", "Zwei"))
        assertEquals(listOf("a.1" to "Eins", "a.2" to "Zwei"), k.liste.map { it.id to it.text })
    }
}
