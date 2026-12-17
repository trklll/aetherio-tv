package com.nuvio.tv.ui.util

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent

/** A popup may receive the repeats or release of the press that opened it. */
@Composable
internal fun Modifier.requireFreshSelectPress(): Modifier {
    val press = remember { SelectPress() }
    return onPreviewKeyEvent { press.consume(it.nativeKeyEvent) }
}

internal class SelectPress {
    private data class Press(val keyCode: Int, val deviceId: Int, val downTime: Long)

    private var down: Press? = null

    fun consume(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_MENU -> Unit
            else -> return false
        }

        return when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0 && !event.isLongPress) {
                    down = Press(event.keyCode, event.deviceId, event.downTime)
                    false
                } else true
            }
            KeyEvent.ACTION_UP -> {
                val pressed = down
                down = null
                event.isCanceled || pressed == null || pressed.keyCode != event.keyCode ||
                    pressed.deviceId != event.deviceId || pressed.downTime != event.downTime
            }
            else -> true
        }
    }
}
