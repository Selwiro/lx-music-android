package com.selwiro.lxmusic.data.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomSourceScriptParserTest {
    @Test
    fun parsesLegacyHeaderMetadata() {
        val metadata = CustomSourceScriptParser.parse(
            """
            /**
             * @name Test Source
             * @description A test custom source
             * @version 1.2.3
             * @author Tester
             * @homepage https://example.com/source
             */
            const value = 1
            """.trimIndent(),
        )

        assertEquals("Test Source", metadata.name)
        assertEquals("A test custom source", metadata.description)
        assertEquals("1.2.3", metadata.version)
        assertEquals("Tester", metadata.author)
        assertEquals("https://example.com/source", metadata.homepage)
    }

    @Test
    fun truncatesOversizedMetadata() {
        val longName = "n".repeat(30)
        val longDescription = "d".repeat(50)

        val metadata = CustomSourceScriptParser.parse(
            """
            /**
             * @name $longName
             * @description $longDescription
             */
            """.trimIndent(),
        )

        assertEquals("n".repeat(24) + "...", metadata.name)
        assertEquals("d".repeat(36) + "...", metadata.description)
    }

    @Test
    fun ignoresUnknownFields() {
        val metadata = CustomSourceScriptParser.parse(
            """
            /**
             * @name Known
             * @unknown something
             */
            """.trimIndent(),
        )

        assertEquals("Known", metadata.name)
        assertTrue(metadata.version.isEmpty())
    }

    @Test
    fun rejectsScriptWithoutHeaderComment() {
        assertThrows(CustomSourceException::class.java) {
            CustomSourceScriptParser.parse("const value = 1")
        }
    }
}
