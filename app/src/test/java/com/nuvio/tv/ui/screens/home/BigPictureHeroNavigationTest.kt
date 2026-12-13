package com.nuvio.tv.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BigPictureHeroNavigationTest {
    @Test
    fun `left moves to the previous hero but does not wrap before the first`() {
        assertEquals(2, bigPictureHeroIndexAfterStep(currentIndex = 3, itemCount = 5, step = -1))
        assertEquals(0, bigPictureHeroIndexAfterStep(currentIndex = 1, itemCount = 5, step = -1))
        assertNull(bigPictureHeroIndexAfterStep(currentIndex = 0, itemCount = 5, step = -1))
    }

    @Test
    fun `right wraps from the last hero like desktop`() {
        assertEquals(0, bigPictureHeroIndexAfterStep(currentIndex = 4, itemCount = 5, step = 1))
    }

    @Test
    fun `does not cycle when there is only one hero`() {
        assertNull(bigPictureHeroIndexAfterStep(currentIndex = 0, itemCount = 1, step = 1))
    }
}
