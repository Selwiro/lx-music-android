package com.selwiro.lxmusic.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TopLevelDestinationTest {
    @Test
    fun exposesFourUniqueTopLevelRoutes() {
        val entries = TopLevelDestination.entries

        assertEquals(4, entries.size)
        assertEquals(entries.size, entries.map { it.route }.toSet().size)
        assertTrue(entries.all { it.route.isNotBlank() })
    }
}
