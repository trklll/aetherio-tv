package com.nuvio.tv.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeShelfNavigationTest {
    @Test
    fun `prefetch prioritizes the travel direction and never repeats a title`() {
        assertEquals(listOf(4, 1, 3, 2), nearbyShelfIndices(0, 5, -1))
        assertEquals(listOf(1, 4, 2, 3), nearbyShelfIndices(0, 5, 1))
        assertEquals(listOf(1), nearbyShelfIndices(0, 2, 1))
        assertEquals(emptyList<Int>(), nearbyShelfIndices(0, 1, 1))
    }

    @Test
    fun `wraps in both directions and keeps the neighbor for a two-title shelf`() {
        assertEquals(3, wrappedShelfIndex(0, -1, 4))
        assertEquals(0, wrappedShelfIndex(3, 1, 4))
        assertEquals(1, wrappedShelfIndex(0, -1, 2))
        assertEquals(1, wrappedShelfIndex(0, 1, 2))
        assertNull(wrappedShelfIndex(0, 1, 1))
        assertNull(wrappedShelfIndex(0, -1, 0))
    }
}
