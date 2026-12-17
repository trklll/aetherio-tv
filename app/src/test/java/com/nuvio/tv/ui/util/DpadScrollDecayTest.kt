package com.nuvio.tv.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DpadScrollDecayTest {

    @Test
    fun `release glide gives fast scrolling a longer settling window`() {
        assertEquals(600_000_000L, DEFAULT_RELEASE_DECELERATION_NANOS)
    }

    @Test
    fun `release multiplier starts at full speed and decays smoothly`() {
        assertEquals(1f, dpadReleaseVelocityMultiplier(0L, 1_000L), 0f)
        assertEquals(0.421875f, dpadReleaseVelocityMultiplier(250L, 1_000L), 0.000001f)
        assertEquals(0.125f, dpadReleaseVelocityMultiplier(500L, 1_000L), 0.000001f)
    }

    @Test
    fun `release multiplier reaches zero at and after the duration`() {
        assertEquals(0f, dpadReleaseVelocityMultiplier(1_000L, 1_000L), 0f)
        assertEquals(0f, dpadReleaseVelocityMultiplier(1_500L, 1_000L), 0f)
    }

    @Test
    fun `release multiplier is monotonic and handles invalid durations`() {
        val values = (0L..1_000L step 100L).map {
            dpadReleaseVelocityMultiplier(it, 1_000L)
        }

        assertTrue(values.zipWithNext().all { (current, next) -> current >= next })
        assertEquals(1f, dpadReleaseVelocityMultiplier(-1L, 1_000L), 0f)
        assertEquals(0f, dpadReleaseVelocityMultiplier(0L, 0L), 0f)
    }
}
