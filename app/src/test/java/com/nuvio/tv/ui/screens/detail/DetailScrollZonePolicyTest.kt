package com.nuvio.tv.ui.screens.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetailScrollZonePolicyTest {
    @Test
    fun `down from movie hero starts the content zone handoff`() {
        assertEquals(
            DetailZoneAction.ENTER_CONTENT_ZONE,
            resolveDetailZoneAction(
                zone = DetailScrollZone.HERO,
                direction = DetailZoneDirection.DOWN,
                isSeries = false,
                isFirstContentRowFocused = false
            )
        )
    }

    @Test
    fun `up from the first movie content row returns to hero`() {
        assertEquals(
            DetailZoneAction.EXIT_TO_HERO_ZONE,
            resolveDetailZoneAction(
                zone = DetailScrollZone.CONTENT,
                direction = DetailZoneDirection.UP,
                isSeries = false,
                isFirstContentRowFocused = true
            )
        )
    }

    @Test
    fun `up inside a later movie content row remains normal focus navigation`() {
        assertEquals(
            DetailZoneAction.PASS_TO_FOCUS,
            resolveDetailZoneAction(
                zone = DetailScrollZone.CONTENT,
                direction = DetailZoneDirection.UP,
                isSeries = false,
                isFirstContentRowFocused = false
            )
        )
    }

    @Test
    fun `vertical dpad input is consumed while a movie zone transition is running`() {
        assertEquals(
            DetailZoneAction.CONSUME_DPAD,
            resolveDetailZoneAction(
                zone = DetailScrollZone.ENTERING_CONTENT,
                direction = DetailZoneDirection.UP,
                isSeries = false,
                isFirstContentRowFocused = true
            )
        )
        assertEquals(
            DetailZoneAction.CONSUME_DPAD,
            resolveDetailZoneAction(
                zone = DetailScrollZone.EXITING_TO_HERO,
                direction = DetailZoneDirection.DOWN,
                isSeries = false,
                isFirstContentRowFocused = false
            )
        )
    }

    @Test
    fun `series keep their existing season heading focus navigation`() {
        assertEquals(
            DetailZoneAction.PASS_TO_FOCUS,
            resolveDetailZoneAction(
                zone = DetailScrollZone.CONTENT,
                direction = DetailZoneDirection.UP,
                isSeries = true,
                isFirstContentRowFocused = true
            )
        )
    }

    @Test
    fun `scroll distance back to hero includes only the preceding visible items`() {
        assertEquals(
            13f,
            resolveMovieDetailScrollToTopPx(0, 13, 400f, 94f)
        )
        assertEquals(
            416f,
            resolveMovieDetailScrollToTopPx(1, 16, 400f, 94f)
        )
        assertEquals(
            516f,
            resolveMovieDetailScrollToTopPx(2, 22, 400f, 94f)
        )
        assertNull(resolveMovieDetailScrollToTopPx(3, 5, 400f, 94f))
    }
}
