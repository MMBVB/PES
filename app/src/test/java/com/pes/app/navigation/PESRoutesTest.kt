package com.pes.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PESRoutesTest {
    @Test
    fun destinationsAreUniqueAndComplete() {
        assertEquals(7, PESRoutes.all.size)
        assertTrue(PESRoutes.all.contains(PESRoutes.HOME))
        assertTrue(PESRoutes.all.contains(PESRoutes.SETTINGS))
        assertTrue(PESRoutes.all.contains(PESRoutes.CHAT))
        assertTrue(PESRoutes.all.contains(PESRoutes.LIFE))
        assertTrue(PESRoutes.all.contains(PESRoutes.PROGRESS))
        assertTrue(PESRoutes.all.contains(PESRoutes.PROFILE))
        assertTrue(PESRoutes.all.contains(PESRoutes.MEMORY))
    }
}
