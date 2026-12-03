package com.metrolist.innertube.pages

import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_UGC
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebSearchPageTest {
    private fun parse(json: String) = WebSearchPage.parse(Json.parseToJsonElement(json))

    private fun video(
        id: String,
        title: String = "Title $id",
        length: String? = "2:35",
    ) = """
        {"videoRenderer": {
          "videoId": "$id",
          "title": {"runs": [{"text": "$title"}]},
          ${length?.let { """"lengthText": {"simpleText": "$it"},""" } ?: ""}
          "ownerText": {"runs": [{"text": "Owner $id",
            "navigationEndpoint": {"browseEndpoint": {"browseId": "UC$id"}}}]},
          "thumbnail": {"thumbnails": [
            {"url": "https://i.ytimg.com/vi/$id/small.jpg", "width": 360},
            {"url": "https://i.ytimg.com/vi/$id/hq720.jpg", "width": 720}]}
        }}
    """

    private fun response(vararg items: String) = """
        {"contents": {"twoColumnSearchResultsRenderer": {"primaryContents": {"sectionListRenderer": {
          "contents": [
            {"itemSectionRenderer": {"contents": [${items.joinToString(",")}]}},
            {"continuationItemRenderer": {}}
          ]}}}}}
    """

    @Test
    fun `parses video renderers into ugc song items`() {
        val result = parse(response(video("EIXe5ZACRqI", title = "E隻烏龜【RIVALS外掛滿天飛】音樂"), video("J4orGSv2NK4", length = "1:02:03")))
        val items = (result as WebSearchPage.Result.Videos).items
        assertEquals(listOf("EIXe5ZACRqI", "J4orGSv2NK4"), items.map { it.id })
        val first = items.first()
        assertEquals("E隻烏龜【RIVALS外掛滿天飛】音樂", first.title)
        assertEquals(listOf(Artist(name = "Owner EIXe5ZACRqI", id = "UCEIXe5ZACRqI")), first.artists)
        assertEquals(155, first.duration)
        assertEquals(MUSIC_VIDEO_TYPE_UGC, first.musicVideoType)
        assertEquals("https://i.ytimg.com/vi/EIXe5ZACRqI/hq720.jpg", first.thumbnail)
        assertEquals("EIXe5ZACRqI", first.endpoint?.videoId)
        assertEquals(3723, items[1].duration)
    }

    @Test
    fun `skips live streams and malformed items but keeps the rest`() {
        val result = parse(
            response(
                video("liveStream1", length = null),
                video("bad"),
                """{"videoRenderer": {"videoId": "noTitle0001", "lengthText": {"simpleText": "3:00"}}}""",
                video("EIXe5ZACRqI"),
                """{"shelfRenderer": {}}""",
            ),
        )
        assertEquals(listOf("EIXe5ZACRqI"), (result as WebSearchPage.Result.Videos).items.map { it.id })
    }

    @Test
    fun `no results notice is an empty result, not a format change`() {
        val result = parse(response("""{"backgroundPromoRenderer": {"title": {"runs": [{"text": "No results found"}]}}}"""))
        assertEquals(WebSearchPage.Result.Videos(emptyList()), result)
    }

    @Test
    fun `unrecognised layout is reported as unknown format`() {
        val lockups = parse(response("""{"lockupViewModel": {"contentId": "EIXe5ZACRqI"}}"""))
        assertTrue(lockups is WebSearchPage.Result.UnknownFormat)

        val renamed = parse(response("""{"videoRenderer": {"id": "EIXe5ZACRqI", "headline": "x"}}"""))
        assertTrue(renamed is WebSearchPage.Result.UnknownFormat)

        assertTrue(parse("{}") is WebSearchPage.Result.UnknownFormat)
        assertTrue(parse("[]") is WebSearchPage.Result.UnknownFormat)
    }

    @Test
    fun `duration parsing`() {
        assertEquals(155, WebSearchPage.parseDuration("2:35"))
        assertEquals(3723, WebSearchPage.parseDuration("1:02:03"))
        assertNull(WebSearchPage.parseDuration("LIVE"))
        assertNull(WebSearchPage.parseDuration("35"))
        assertNull(WebSearchPage.parseDuration("1:2:3:4"))
    }
}
