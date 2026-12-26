package de.ranger.alltube.quelle.youtube

import de.ranger.alltube.quelle.Kanalangaben
import de.ranger.alltube.quelle.Kanallink
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Gekürzte echte Antworten vom 26.12.2026. */
class KanalabrufTest {
    private fun panel(token: String) = """{"showEngagementPanelEndpoint":{"engagementPanel":{"x":[{"continuationCommand":{"token":"$token"}}]}}}"""
    private val seite = JSONObject(
        """{"contents":${panel("falsch")},"header":{"pageHeaderRenderer":{"a":[${panel("richtig")}]}},
        "metadata":{"channelMetadataRenderer":{"description":"Kurz","vanityChannelUrl":"http://www.youtube.com/@kurzgesagt"}}}""",
    )
    private fun info(inhalt: String) = JSONObject("""{"onResponseReceivedEndpoints":[{"aboutChannelRenderer":{"metadata":{"aboutChannelViewModel":{$inhalt}}}}]}""")
    private fun link(titel: String, adresse: String, url: String) =
        """{"channelExternalLinkViewModel":{"title":{"content":"$titel"},"link":{"content":"$adresse","commandRuns":[{"onTap":{"innertubeCommand":{"urlEndpoint":{"url":"$url"}}}}]}}}"""

    @Test fun schluesselKommtAusDemKopf() {
        assertEquals("richtig", infoSchluessel(seite))
        assertNull(infoSchluessel(JSONObject("""{"contents":${panel("falsch")}}""")))
    }

    @Test fun allesDa() {
        val i = info(
            """"description":"Lang","canonicalChannelUrl":"http://www.youtube.com/@kurzgesagt","subscriberCountText":"25,9 Mio. Abonnenten","videoCountText":"407 Videos",
            "viewCountText":"4 Aufrufe","joinedDateText":{"content":"Am 09.07.2013 beigetreten"},"country":"Deutschland","links":[
            ${link("Shop", "shop.kgs.link/cool", "https://www.youtube.com/redirect?event=c&q=https%3A%2F%2Fshop.kgs.link%2Fcool%3Fa%3D1")},
            ${link("Zweitkanal", "youtube.com/@zwei", "https://www.youtube.com/@zwei")},
            ${link("Fremd", "boese.de", "https://www.youtube.com/redirect?q=intent%3A%2F%2Fx")}]""",
        )
        val links = listOf(
            Kanallink("Shop", "shop.kgs.link/cool", "https://shop.kgs.link/cool?a=1"), Kanallink("Zweitkanal", "youtube.com/@zwei", "https://www.youtube.com/@zwei"),
            Kanallink("Fremd", "boese.de", "https://boese.de"),
        )
        assertEquals(Kanalangaben("@kurzgesagt", "Lang", links, "25,9 Mio. Abonnenten", "407 Videos", "4 Aufrufe", "Am 09.07.2013 beigetreten", "Deutschland"), kanalangaben(seite, i))
    }

    @Test fun ohneZweiteAntwortBleibtDerKopf() = assertEquals(Kanalangaben("@kurzgesagt", "Kurz"), kanalangaben(seite, null))

    @Test fun kleinerKanalOhneHandleUndText() {
        val i = info(""""canonicalChannelUrl":"http://www.youtube.com/channel/UC7YTH8hWiIyiEqi2kIf54QA","subscriberCountText":"6 Abonnenten"""")
        assertEquals(Kanalangaben(null, null, abos = "6 Abonnenten"), kanalangaben(JSONObject("{}"), i))
        assertNull(kanalangaben(JSONObject("{}"), null))
    }
}
