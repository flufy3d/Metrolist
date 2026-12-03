package com.metrolist.innertube.pages

import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_UGC
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Parses www.youtube.com (WEB client) search responses, which carry
 * `videoRenderer` items instead of YouTube Music's list items.
 *
 * The main site changes its layout more often than YouTube Music, so this
 * looks for `videoRenderer` objects anywhere in the tree rather than at a
 * fixed path, skips any item missing a field it needs, and reports a format
 * change instead of throwing.
 */
object WebSearchPage {
    sealed interface Result {
        data class Videos(val items: List<SongItem>) : Result

        /** The response parsed but holds nothing this parser recognises. */
        data class UnknownFormat(val reason: String) : Result
    }

    private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

    fun parse(root: JsonElement): Result {
        val renderers = mutableListOf<JsonObject>()
        var noResultsNotice = false
        walk(root) { key, value ->
            when (key) {
                "videoRenderer" -> (value as? JsonObject)?.let(renderers::add)
                // YouTube's "No results found" card: an honest empty result.
                "backgroundPromoRenderer" -> noResultsNotice = true
            }
        }
        val items = renderers.mapNotNull(::toSongItem).distinctBy { it.id }
        return when {
            items.isNotEmpty() -> Result.Videos(items)
            renderers.isNotEmpty() -> Result.UnknownFormat("${renderers.size} videoRenderer items, none parseable")
            noResultsNotice -> Result.Videos(emptyList())
            else -> Result.UnknownFormat("no videoRenderer or no-results notice in response")
        }
    }

    private fun toSongItem(renderer: JsonObject): SongItem? {
        val videoId = renderer.string("videoId")?.takeIf { VIDEO_ID.matches(it) } ?: return null
        val title = renderer.text("title")?.takeIf { it.isNotBlank() } ?: return null
        // Live streams and upcoming premieres have no length; they aren't songs.
        val duration = renderer.text("lengthText")?.let(::parseDuration) ?: return null
        val owner = listOf("ownerText", "longBylineText", "shortBylineText")
            .firstNotNullOfOrNull { renderer[it] as? JsonObject }
        val ownerRun = (owner?.get("runs") as? JsonArray)?.firstOrNull() as? JsonObject
        val ownerName = ownerRun?.string("text")
        val ownerId = ((ownerRun?.get("navigationEndpoint") as? JsonObject)
            ?.get("browseEndpoint") as? JsonObject)?.string("browseId")
        val thumbnails = ((renderer["thumbnail"] as? JsonObject)?.get("thumbnails") as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.string("url") }
        val thumbnail = thumbnails?.lastOrNull() ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        return SongItem(
            id = videoId,
            title = title,
            artists = listOfNotNull(ownerName?.let { Artist(name = it, id = ownerId) }),
            duration = duration,
            musicVideoType = MUSIC_VIDEO_TYPE_UGC,
            thumbnail = thumbnail,
            endpoint = WatchEndpoint(videoId = videoId),
        )
    }

    /** "2:35" or "1:02:03" to seconds; null for anything else. */
    internal fun parseDuration(text: String): Int? {
        val parts = text.trim().split(':')
        if (parts.size !in 2..3) return null
        var seconds = 0
        for (part in parts) {
            val value = part.toIntOrNull() ?: return null
            if (value < 0) return null
            seconds = seconds * 60 + value
        }
        return seconds
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    /** A text field in either `{simpleText}` or `{runs: [{text}]}` form. */
    private fun JsonObject.text(key: String): String? {
        val node = this[key] as? JsonObject ?: return null
        node.string("simpleText")?.let { return it }
        val runs = node["runs"] as? JsonArray ?: return null
        return runs.mapNotNull { (it as? JsonObject)?.string("text") }.joinToString("").ifEmpty { null }
    }

    private fun walk(element: JsonElement, visit: (String, JsonElement) -> Unit) {
        when (element) {
            is JsonObject -> element.forEach { (key, value) ->
                visit(key, value)
                walk(value, visit)
            }
            is JsonArray -> element.forEach { walk(it, visit) }
            else -> Unit
        }
    }
}
