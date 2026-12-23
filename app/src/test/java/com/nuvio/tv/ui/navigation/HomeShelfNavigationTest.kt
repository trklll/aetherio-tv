package com.nuvio.tv.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeShelfNavigationTest {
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
