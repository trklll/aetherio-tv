package com.nuvio.tv.ui.components

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NuvioScrollMotionTest {

    @Test
    fun `vertical focus scroll settles gradually without bouncing`() {
        val scrollSpec = NuvioScrollDefaults.smoothScrollSpec.scrollAnimationSpec
        assertTrue(scrollSpec is SpringSpec<*>)
        val spring = scrollSpec as SpringSpec<*>
        assertEquals(Spring.DampingRatioNoBouncy, spring.dampingRatio, 0f)
        assertEquals(20f, spring.stiffness, 0f)
    }

    @Test
    fun `only repeating a horizontal key speeds up the focus scroll`() {
        var now = 1000L
        val spec = ShelfFocusScrollSpec { now }
        val frame = 80_000_000L
        spec.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, isRepeat = false, eventTime = now)
        val tap = spec.getValueFromNanos(frame, 300f, 0f, 0f)

        spec.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, isRepeat = true, eventTime = now)
        assertEquals(tap, spec.getValueFromNanos(frame, 300f, 0f, 0f), 0.01f)
        now += 120L
        val accelerating = spec.getValueFromNanos(frame, 300f, 0f, 0f)
        now += 120L
        val held = spec.getValueFromNanos(frame, 300f, 0f, 0f)
        assertTrue(held < accelerating && accelerating < tap)
        spec.onKeyUp(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(held, spec.getValueFromNanos(frame, 300f, 0f, 0f), 0.01f)
        spec.onKeyUp(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(tap, spec.getValueFromNanos(frame, 300f, 0f, 0f), 0.01f)

        spec.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, isRepeat = true, eventTime = now)
        now += 500L
        assertEquals(tap, spec.getValueFromNanos(frame, 300f, 0f, 0f), 0.01f)
    }

    @Test
    fun `release preserves incoming speed and does not cross the focus slot`() {
        val spec = ShelfFocusScrollSpec { 1000L }
        spec.onKeyDown(KeyEvent.KEYCODE_DPAD_LEFT, isRepeat = true, eventTime = 1000L)
        spec.onKeyUp(KeyEvent.KEYCODE_DPAD_LEFT)

        assertEquals(-900f, spec.getVelocityFromNanos(0L, 100f, 0f, -900f), 0.01f)
        val first = spec.getValueFromNanos(80_000_000L, 100f, 0f, -900f)
        val later = spec.getValueFromNanos(150_000_000L, 100f, 0f, -900f)
        assertTrue(later > 0f && later < first && first < 100f)
        assertTrue(spec.getVelocityFromNanos(150_000_000L, 100f, 0f, -900f) in -900f..0f)
    }
}
