package com.nuvio.tv.ui.screens.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class DetailShelfFramingTest {
    @Test
    fun `production panel scrolls even if its focused card is already visible`() {
        assertEquals(0f, detailScrollDistanceToFit(950f, 60f, 1080f), 0f)
        assertEquals(30f, detailScrollDistanceToFit(930f, 180f, 1080f), 0f)
    }

    @Test
    fun `related shelf reveals its clipped heading when moving up`() {
        assertEquals(-42f, detailScrollDistanceToFit(-42f, 360f, 1080f), 0f)
    }

    @Test
    fun `a visible shelf does not move the page`() {
        assertEquals(0f, detailScrollDistanceToFit(720f, 360f, 1080f), 0f)
    }

    @Test
    fun `a horizontal focus request or a shelf spanning the viewport does not move the page`() {
        assertEquals(0f, detailScrollDistanceToFit(1100f, 0f, 1080f), 0f)
        assertEquals(0f, detailScrollDistanceToFit(-30f, 1200f, 1080f), 0f)
    }
}
