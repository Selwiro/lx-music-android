package com.selwiro.lxmusic.data.source

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CustomSourceRepositoryTest {
    @Test
    fun importsPersistsAndLoadsActiveLegacyScript() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "custom-source-test-${UUID.randomUUID()}")
        val store = FileCustomSourceStore(directory)
        val repository = CustomSourceRepository(
            store = store,
            context = context,
        )
        try {
            val info = repository.importScript(SCRIPT)
            assertEquals("Repository Test Source", info.name)
            assertEquals("1.0.0", info.version)
            assertEquals("Tester", info.author)

            val state = repository.setActive(info.id)
            assertNull(state.errorMessage)
            assertNotNull(state.capabilities)
            val capabilities = state.capabilities!!.sources.getValue("kw")
            assertEquals("music", capabilities.type)
            assertEquals(listOf("musicUrl"), capabilities.actions)
            assertEquals(listOf("128k"), capabilities.qualities)
            assertEquals(info.id, repository.getActiveId())
            assertEquals(SCRIPT, store.getScript(info.id))

            val reopened = CustomSourceRepository(
                store = FileCustomSourceStore(directory),
                context = context,
            )
            val reopenedState = reopened.activeState()
            assertNull(reopenedState.errorMessage)
            assertNotNull(reopenedState.capabilities)
            assertEquals(info.id, reopenedState.info?.id)
            assertEquals(listOf("musicUrl"), reopenedState.capabilities!!.sources.getValue("kw").actions)

            reopened.remove(info.id)
            repository.remove(info.id)
            assertNull(reopened.getActiveId())
        } finally {
            directory.deleteRecursively()
        }
    }

    companion object {
        private val SCRIPT = """
            /**
             * @name Repository Test Source
             * @version 1.0.0
             * @author Tester
             * @description Unit-test source for the native runtime
             */
            const { EVENT_NAMES, send } = globalThis.lx
            send(EVENT_NAMES.inited, {
              status: true,
              sources: {
                kw: {
                  type: 'music',
                  actions: ['musicUrl'],
                  qualitys: ['128k'],
                },
              },
            })
        """.trimIndent()
    }
}
