package de.ranger.alltube.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HilfesucheTest {
    private val alle = listOf("Sprache" to "Untertitel und Ton", "Untertitel für ein Video" to "Im Bild antippen", "Offline" to "Videos speichern")
    private fun suche(frage: String) = hilfetreffer(frage, alle) { it }.map { it.first }

    @Test fun `Treffer im Titel stehen vor Treffern im Text`() = assertEquals(listOf("Untertitel für ein Video", "Sprache"), suche("untertitel"))
    @Test fun `alle Woerter muessen vorkommen`() = assertEquals(listOf("Untertitel für ein Video"), suche(" video  untertitel"))
    @Test fun `ohne Frage kein Treffer`() = assertEquals(emptyList<String>(), suche(" "))
}
