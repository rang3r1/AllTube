package de.ranger.alltube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** SmartTube-Updates bleiben nur konfliktfrei, solange deren Typen nicht aus der Quelle entweichen. */
class GrenzeTest {
    @Test fun mediaServiceCoreBleibtInDerQuelle() {
        val dateien = File("src/main/java").walk().filter { it.extension in setOf("kt", "java") }.toList()
        assertTrue(dateien.isNotEmpty())
        val fremd = dateien.filter { "com.liskovsoft" in it.readText() }
            .map { it.invariantSeparatorsPath.substringAfter("alltube/") }
            .filterNot { it.startsWith("quelle/youtube/") || it == "AllTubeApp.kt" }
        assertEquals(emptyList<String>(), fremd)
    }
}
