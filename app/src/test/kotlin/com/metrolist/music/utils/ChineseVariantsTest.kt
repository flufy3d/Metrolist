package com.metrolist.music.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class ChineseVariantsTest {
    @Test
    fun `folds traditional characters to simplified`() {
        assertEquals("e只乌龟【rivals外挂满天飞】音乐", ChineseVariants.toCanonical("e隻烏龜【rivals外掛滿天飛】音樂"))
        assertEquals("周杰伦 晴天", ChineseVariants.toCanonical("周杰倫 晴天"))
        assertEquals("already simplified stays", "外挂满天飞", ChineseVariants.toCanonical("外挂满天飞"))
        assertEquals("non-Chinese untouched", "Bohemian Rhapsody", ChineseVariants.toCanonical("Bohemian Rhapsody"))
    }

    @Test
    fun `variants of one character fold to the same form`() {
        assertEquals(ChineseVariants.toCanonical("后"), ChineseVariants.toCanonical("後"))
        assertEquals(ChineseVariants.toCanonical("发"), ChineseVariants.toCanonical("發"))
        assertEquals(ChineseVariants.toCanonical("发"), ChineseVariants.toCanonical("髮"))
    }

    @Test
    fun `glob expands chinese characters into variant classes`() {
        val pattern = ChineseVariants.containsGlob("挂满")
        assertEquals('*', pattern.first())
        assertEquals('*', pattern.last())
        val classes = Regex("\\[([^]]+)]").findAll(pattern).map { it.groupValues[1].toSet() }.toList()
        assertEquals(2, classes.size)
        assertEquals(true, classes[0].containsAll(setOf('挂', '掛')))
        assertEquals(true, classes[1].containsAll(setOf('满', '滿')))
    }

    @Test
    fun `glob lowercases ascii only and escapes metacharacters`() {
        assertEquals("*abc é*", ChineseVariants.containsGlob("ABC é"))
        assertEquals("*Éa*", ChineseVariants.containsGlob("ÉA"))
        assertEquals("*what[?] [[]live] [*]50%*", ChineseVariants.containsGlob("What? [Live] *50%"))
    }
}
