package com.selwiro.lxmusic.core.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {
    @Test
    fun mergesTimedTranslationAndRomanization() {
        val lyrics = LrcParser.parse(
            primary = """
                [ti:Song]
                [offset:100]
                [00:01.00][00:03.50]Hello
                [00:05.123]World
            """.trimIndent(),
            translation = """
                [00:01.00]你好
                [00:03.50]你好
                [00:05.123]世界
            """.trimIndent(),
            romanization = """
                [00:01.00]ni hao
                [00:03.50]ni hao
                [00:05.123]shi jie
            """.trimIndent(),
        )

        assertEquals(3, lyrics.lines.size)
        assertTrue(lyrics.hasTimedLines)
        assertTrue(lyrics.hasTranslation)
        assertTrue(lyrics.hasRomanization)
        val first = lyrics.lines[0]
        assertEquals(1_100L, first.timeMs)
        assertEquals("Hello", first.text)
        assertEquals("你好", first.translation)
        assertEquals("ni hao", first.romanization)
        assertEquals(3_600L, lyrics.lines[1].timeMs)
        assertEquals("World", lyrics.lines[2].text)
        assertEquals(5_223L, lyrics.lines[2].timeMs)
        assertEquals("世界", lyrics.lines[2].translation)
        assertEquals("shi jie", lyrics.lines[2].romanization)
    }

    @Test
    fun parsesStaticLyricsAndMergesTranslationByIndex() {
        val lyrics = LrcParser.parse(
            primary = """
                [ti:Song]
                [ar:Artist]
                First line
                Second line
            """.trimIndent(),
            translation = """
                [ti:Translated]
                第一行
                第二行
            """.trimIndent(),
        )

        assertEquals(2, lyrics.lines.size)
        assertFalse(lyrics.hasTimedLines)
        assertTrue(lyrics.hasTranslation)
        assertNull(lyrics.lines[0].timeMs)
        assertEquals("First line", lyrics.lines[0].text)
        assertEquals("第一行", lyrics.lines[0].translation)
        assertEquals("Second line", lyrics.lines[1].text)
        assertEquals("第二行", lyrics.lines[1].translation)
    }

    @Test
    fun parsesFractionalPrecision() {
        val lyrics = LrcParser.parse(
            "[00:01.5]Half\n[00:02.05]Hundredths\n[00:03.005]Millis",
        )

        assertEquals(
            listOf(1_500L, 2_050L, 3_005L),
            lyrics.lines.map { it.timeMs },
        )
    }

    @Test
    fun metadataOnlyOrBlankLyricsAreEmpty() {
        assertTrue(LrcParser.parse("[ti:Song]\n[ar:Artist]\n[al:Album]").lines.isEmpty())
        assertTrue(LrcParser.parse(" \n ").lines.isEmpty())
        assertTrue(LrcParser.parse(null).lines.isEmpty())
    }
}
