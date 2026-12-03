package com.metrolist.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRankingTest {
    private data class Item(val title: String, val artist: String = "")

    private fun rank(query: String, vararg items: Item) =
        SearchRanking.promoteHits(query, items.toList(), { it.title }, { it.artist }).map { it.title }

    @Test
    fun `hit needs every query word in title plus artist`() {
        assertTrue(SearchRanking.isHit("晴天 周杰伦", "晴天", "周杰倫"))
        assertTrue("word order does not matter", SearchRanking.isHit("周杰伦 晴天", "晴天", "周杰倫"))
        assertTrue("script and punctuation do not matter", SearchRanking.isHit("外挂满天飞", "E隻烏龜【RIVALS外掛滿天飛】音樂", "E隻烏龜"))
        assertTrue("words may sit inside a spaceless title", SearchRanking.isHit("rivals雨爱 外挂版", "【rivals雨愛-外掛版】🔥", "冰火"))
        assertTrue("case does not matter", SearchRanking.isHit("BOHEMIAN rhapsody", "Bohemian Rhapsody", "Queen"))
        assertFalse(SearchRanking.isHit("rivals国民健康操", "2025國民健康操", "潮州土狗"))
        assertFalse(SearchRanking.isHit("晴天 周杰伦", "晴天", "孙燕姿"))
        assertFalse("blank query never hits", SearchRanking.isHit(" 【】 ", "Anything", "Anyone"))
    }

    @Test
    fun `hits move to the front and both groups keep their order`() {
        val ranked = rank(
            "rivals国民健康操",
            Item("2025國民健康操", "潮州土狗"),
            Item("第一國民健康操", "環球合唱團"),
            Item("RIVALS國民健康操 嗆爆那些可惡的外掛", "岩漿 Blaze"),
            Item("公教人員健康操", "環球合唱團"),
            Item("RIVALS國民健康操 嗆爆那些可惡的外掛", "夜緣"),
        )
        assertEquals(
            listOf(
                "RIVALS國民健康操 嗆爆那些可惡的外掛",
                "RIVALS國民健康操 嗆爆那些可惡的外掛",
                "2025國民健康操",
                "第一國民健康操",
                "公教人員健康操",
            ),
            ranked,
        )
    }

    @Test
    fun `order is unchanged when nothing or everything hits`() {
        val items = arrayOf(Item("b", "x"), Item("a", "y"), Item("c", "z"))
        assertEquals(listOf("b", "a", "c"), rank("nothing matches", *items))
        assertEquals(listOf("b", "a", "c"), rank("", *items))
        assertEquals(listOf("晴天", "晴天 (Live)"), rank("晴天", Item("晴天", "周杰倫"), Item("晴天 (Live)", "周杰倫")))
    }
}
