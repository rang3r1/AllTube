package de.ranger.alltube.quelle

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoTest {
    private val d = Details("Titel", "Kanal", "UC1", null, null, null, null, null, null, emptyList(), emptyList())

    @Test fun `Details fuellen nur Luecken`() {
        assertEquals(Video("a", "Titel", kanal = "Kanal", kanalId = "UC1"), Video("a", "").ergaenzt(d, "Original"))
        assertEquals(Video("a", "Schon da", kanal = "K", kanalId = "UC2"), Video("a", "Schon da", kanal = "K", kanalId = "UC2").ergaenzt(d))
        assertEquals("Original", Video("a", "").ergaenzt(null, "Original").titel)
    }
}
