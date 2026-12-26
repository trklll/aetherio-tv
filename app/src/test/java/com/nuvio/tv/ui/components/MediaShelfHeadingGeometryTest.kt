package com.nuvio.tv.ui.components

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaShelfHeadingGeometryTest {
    private val heading = Rect(left = 0f, top = 100f, right = 200f, bottom = 138f)
    private val posterDirectlyBelow = Rect(left = 50f, top = 150f, right = 310f, bottom = 540f)

    @Test
    fun `header only lifts when poster focus expansion overlaps it`() {
        assertFalse(mediaShelfPosterOverlapsHeading(heading, posterDirectlyBelow, focusedScale = 1f))
        assertTrue(mediaShelfPosterOverlapsHeading(heading, posterDirectlyBelow, focusedScale = 1.1f))
    }

    @Test
    fun `header lift clears the expanded poster by the exact overlap`() {
        assertEquals(
            7.5f,
            mediaShelfPosterHeadingLift(heading, posterDirectlyBelow, focusedScale = 1.1f),
            0.01f
        )
    }

    @Test
    fun `header does not lift for a poster that is horizontally separate`() {
        val posterBesideHeading = Rect(left = 300f, top = 150f, right = 560f, bottom = 540f)

        assertFalse(mediaShelfPosterOverlapsHeading(heading, posterBesideHeading, focusedScale = 1.1f))
        assertEquals(0f, mediaShelfPosterHeadingLift(heading, posterBesideHeading, focusedScale = 1.1f), 0f)
    }
}
