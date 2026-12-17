package com.nuvio.tv.ui.util

import android.view.KeyEvent
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectPressTest {
    @Test
    fun `popup consumes the opening press until a fresh OK press`() {
        val press = SelectPress()

        assertTrue(press.consume(ok(KeyEvent.ACTION_DOWN, time = 10L, repeats = 2)))
        assertTrue(press.consume(ok(KeyEvent.ACTION_UP, time = 10L)))
        assertFalse(press.consume(ok(KeyEvent.ACTION_DOWN, time = 20L)))
        assertTrue(press.consume(ok(KeyEvent.ACTION_DOWN, time = 20L, repeats = 1)))
        assertFalse(press.consume(ok(KeyEvent.ACTION_UP, time = 20L)))
        assertTrue(press.consume(ok(KeyEvent.ACTION_UP, time = 20L)))
    }

    private fun ok(keyAction: Int, time: Long, repeats: Int = 0): KeyEvent = mockk {
        every { keyCode } returns KeyEvent.KEYCODE_DPAD_CENTER
        every { action } returns keyAction
        every { repeatCount } returns repeats
        every { downTime } returns time
        every { deviceId } returns 1
        every { isLongPress } returns false
        every { isCanceled } returns false
    }
}
