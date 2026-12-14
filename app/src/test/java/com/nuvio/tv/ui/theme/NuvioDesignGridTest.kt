package com.nuvio.tv.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class NuvioDesignGridTest {

    @Test
    fun `reference resolution has unit scale`() {
        val grid = NuvioDesignGrid.fromPixels(1920, 1080, density = 1f)
        assertEquals(1f, grid.scale, 0.0001f)
        assertEquals(80f, grid.px(80f), 0.0001f)
    }

    @Test
    fun `scale is the geometric mean of the area ratio`() {
        val grid = NuvioDesignGrid.fromPixels(1280, 720, density = 1f)
        assertEquals(2f / 3f, grid.scale, 0.0001f)
        assertEquals(53.333f, grid.px(80f), 0.01f)
    }

    @Test
    fun `four times the area doubles the scale`() {
        val grid = NuvioDesignGrid.fromPixels(3840, 2160, density = 1f)
        assertEquals(2f, grid.scale, 0.0001f)
        assertEquals(160f, grid.px(80f), 0.0001f)
    }

    @Test
    fun `density is removed from the design unit conversion`() {
        // 960x540 dp at density 2 is 1920x1080 px, so the scale must be 1.
        val grid = NuvioDesignGrid.fromDp(960, 540, density = 2f)
        assertEquals(1f, grid.scale, 0.0001f)
        assertEquals(40f, grid.du(80f).value, 0.001f)
    }

    @Test
    fun `invalid size falls back to scale one`() {
        val grid = NuvioDesignGrid.fromPixels(0, 0, density = 2f)
        assertEquals(1f, grid.scale, 0.0001f)
    }
}