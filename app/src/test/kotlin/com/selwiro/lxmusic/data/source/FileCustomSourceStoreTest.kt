package com.selwiro.lxmusic.data.source

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileCustomSourceStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var directory: File
    private lateinit var store: FileCustomSourceStore

    @Before
    fun setUp() {
        directory = File(temporaryFolder.root, "custom_sources")
        store = FileCustomSourceStore(directory)
    }

    @Test
    fun importsPersistsActivatesAndRemoves() = runBlocking {
        val script = script("One", "1.0.0")

        val info = store.importScript(script)

        assertEquals("One", info.name)
        assertEquals("1.0.0", info.version)
        assertTrue(File(directory, "${info.id}.js").isFile)
        assertEquals(listOf(info), store.list())
        assertNull(store.getActiveId())
        assertEquals(script, store.getScript(info.id))

        store.setActive(info.id)

        val reopened = FileCustomSourceStore(directory)
        assertEquals(info.id, reopened.getActiveId())
        assertEquals(script, reopened.getScript(info.id))
        assertEquals(listOf(info), reopened.list())

        reopened.remove(info.id)

        assertNull(reopened.getActiveId())
        assertTrue(reopened.list().isEmpty())
        assertNull(reopened.getScript(info.id))
        assertFalse(File(directory, "${info.id}.js").exists())
    }

    @Test
    fun switchingSourceChangesActiveIdAndKeepsBothScripts() = runBlocking {
        val first = store.importScript(script("One"))
        val second = store.importScript(script("Two"))

        store.setActive(first.id)
        store.setActive(second.id)

        assertEquals(second.id, store.getActiveId())
        assertEquals(2, store.list().size)
        assertEquals(script("One"), store.getScript(first.id))
        assertEquals(script("Two"), store.getScript(second.id))
    }

    @Test
    fun rejectsScriptWithoutHeaderAndDoesNotWriteFile() = runBlocking {
        try {
            store.importScript("const invalid = true")
            fail("Expected missing header to be rejected")
        } catch (error: CustomSourceException) {
            assertTrue(error.message.orEmpty().contains("metadata comment header"))
        }

        assertTrue(store.list().isEmpty())
        val scriptFiles = directory.listFiles { file -> file.extension == "js" }.orEmpty()
        assertTrue(scriptFiles.isEmpty())
    }

    @Test
    fun rejectsOversizedScript() = runBlocking {
        val oversized = "/*\n" + "a".repeat(CustomSourceStore.MAX_SCRIPT_BYTES) + "\n*/"

        try {
            store.importScript(oversized)
            fail("Expected oversized script to be rejected")
        } catch (error: CustomSourceException) {
            assertTrue(error.message.orEmpty().contains("too large"))
        }

        assertTrue(store.list().isEmpty())
    }

    @Test
    fun rejectsActivatingUnknownSource() = runBlocking {
        try {
            store.setActive("missing")
            fail("Expected unknown source to be rejected")
        } catch (error: CustomSourceException) {
            assertTrue(error.message.orEmpty().contains("not found"))
        }

        assertNull(store.getActiveId())
    }

    private fun script(name: String, version: String = "1.0.0"): String =
        """
        /**
         * @name $name
         * @version $version
         * @author Tester
         */
        const value = '$name'
        """.trimIndent()
}
