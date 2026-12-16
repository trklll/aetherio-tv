package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PauseSummaryMetadataPolicyTest {
    @Test
    fun `duration below one hour uses minutes only`() {
        assertEquals("45 min", formatPauseDurationMinutes(45))
    }

    @Test
    fun `duration of one hour includes remaining minutes`() {
        assertEquals("1 h 24 m", formatPauseDurationMinutes(84))
    }

    @Test
    fun `exact hour keeps the hour and minute units`() {
        assertEquals("2 h 0 m", formatPauseDurationMinutes(120))
    }

    @Test
    fun `missing or nonpositive duration is omitted`() {
        assertNull(formatPauseDurationMinutes(null))
        assertNull(formatPauseDurationMinutes(0))
        assertNull(formatPauseDurationMinutes(-1))
    }
}
