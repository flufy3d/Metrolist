package com.metrolist.music.playback

import com.metrolist.music.utils.ChineseVariants

/**
 * Brings clear hits to the top of a combined search result list.
 *
 * Results arrive grouped by source (local songs, then YouTube Music songs,
 * videos and main-site videos), so a perfect match from a later source can
 * sit far down the list. A result is a hit when every word of the query
 * appears in its title plus artist, compared without punctuation, spacing,
 * case or simplified/traditional differences.
 */
object SearchRanking {
    private val PUNCTUATION = Regex("[^\\p{L}\\p{N}]+")

    /** Hits first, then the rest; each group keeps its original order. */
    fun <T> promoteHits(
        query: String,
        items: List<T>,
        title: (T) -> String,
        artist: (T) -> String,
    ): List<T> {
        val words = words(query)
        if (words.isEmpty()) return items
        val (hits, rest) = items.partition { isHit(words, title(it), artist(it)) }
        return hits + rest
    }

    internal fun isHit(query: String, title: String, artist: String) = isHit(words(query), title, artist)

    private fun isHit(words: List<String>, title: String, artist: String): Boolean {
        if (words.isEmpty()) return false
        val haystack = compact("$title $artist")
        return words.all { haystack.contains(it) }
    }

    private fun words(text: String): List<String> =
        PUNCTUATION.replace(fold(text), " ").split(' ').filter { it.isNotEmpty() }

    private fun compact(text: String) = PUNCTUATION.replace(fold(text), "")

    private fun fold(text: String) = ChineseVariants.toCanonical(text.lowercase())
}
