package com.nuvio.tv.ui.screens.detail

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesDetailEntryPolicyTest {
    @Test
    fun `series season header gives the initial hero peek its vertical space back`() {
        assertTrue(shouldCollapseSeriesSeasonHeader(isSeries = true, isContentVisible = false, isTrailerPlaying = false))
        assertFalse(shouldCollapseSeriesSeasonHeader(isSeries = true, isContentVisible = true, isTrailerPlaying = false))
        assertFalse(shouldCollapseSeriesSeasonHeader(isSeries = false, isContentVisible = false, isTrailerPlaying = false))
        assertFalse(shouldCollapseSeriesSeasonHeader(isSeries = true, isContentVisible = false, isTrailerPlaying = true))
        assertEquals(40, SERIES_HERO_COLLAPSED_SEASON_HEADER_HEIGHT_CSS_PX)
    }

    @Test
    fun `series hero leaves the first episode row peeking at 1080p`() {
        val layout = BigPictureDetailLayout(scale = 0.6f)

        assertEquals(385.2f, layout.seriesHeroHeight(540.dp).value, 0.01f)
    }

    @Test
    fun `episode entry scroll aligns content to 24 pixel hero edge`() {
        assertEquals(144, resolveSeriesEpisodeScrollDeltaPx(contentTopOffsetPx = 120, heroEdgeGapPx = 24))
        assertEquals(0, resolveSeriesEpisodeScrollDeltaPx(contentTopOffsetPx = -24, heroEdgeGapPx = 24))
        assertEquals(-16, resolveSeriesEpisodeScrollDeltaPx(contentTopOffsetPx = -40, heroEdgeGapPx = 24))
    }

    @Test
    fun `series content handoff uses the pc transition duration`() {
        assertEquals(740, SERIES_DETAIL_SCROLL_DURATION_MS)
    }
}
