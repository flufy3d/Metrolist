package com.metrolist.music.utils

/**
 * Simplified/traditional Chinese character equivalence, so a search matches a
 * title whichever script the title or the query is written in (voice input
 * comes back simplified, while many YouTube titles are traditional).
 *
 * The groups come from OpenCC; see scripts/build_chinese_variants.py.
 */
object ChineseVariants {
    /** Each character mapped to its whole group, canonical simplified form first. */
    private val groups: Map<Char, String> by lazy { load() }

    private fun load(): Map<Char, String> {
        val stream = ChineseVariants::class.java.getResourceAsStream("chinese_variants.txt")
            ?: return emptyMap()
        val map = HashMap<Char, String>(8192)
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filter { it.isNotEmpty() && !it.startsWith("#") }
                .forEach { group -> group.forEach { map[it] = group } }
        }
        return map
    }

    /** Folds every Chinese character to its canonical simplified form. */
    fun toCanonical(text: String): String {
        if (text.none { it in groups }) return text
        val out = StringBuilder(text.length)
        text.forEach { c -> out.append(groups[c]?.first() ?: c) }
        return out.toString()
    }

    /**
     * A SQLite GLOB pattern matching [query] anywhere in a `LOWER()`ed column.
     * Each Chinese character accepts any of its variants, and GLOB
     * metacharacters in the query match literally.
     *
     * SQLite's LOWER() only folds ASCII, so only ASCII is lower-cased here;
     * that keeps the match as case-insensitive as the LIKE it replaces.
     */
    fun containsGlob(query: String): String {
        val out = StringBuilder(query.length + 2).append('*')
        query.forEach { c ->
            val group = groups[c]
            when {
                group != null -> out.append('[').append(group).append(']')
                c == '*' || c == '?' || c == '[' -> out.append('[').append(c).append(']')
                c in 'A'..'Z' -> out.append(c + ('a' - 'A'))
                else -> out.append(c)
            }
        }
        return out.append('*').toString()
    }
}
