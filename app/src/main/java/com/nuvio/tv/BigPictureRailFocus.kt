package com.nuvio.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer

internal val LocalBigPictureRailFocus = compositionLocalOf<BigPictureRailFocus?> { null }

internal class BigPictureRailFocus {
    class Target(val requester: FocusRequester, val container: PinnableContainer?)

    private var focused: Target? = null
    private var saved: Target? = null
    private var pin: PinnableContainer.PinnedHandle? = null

    fun onFocusChanged(target: Target, isFocused: Boolean) {
        if (isFocused) {
            focused = target
        } else if (focused === target) {
            focused = null
        }
    }

    fun save() {
        clear()
        saved = focused
        pin = focused?.container?.pin()
    }

    fun restore(): Boolean {
        val target = saved ?: return false
        if (focused !== target) target.requester.requestFocus()
        if (focused !== target) return false
        clear()
        return true
    }

    fun clear() {
        pin?.release()
        pin = null
        saved = null
    }
}

@Composable
internal fun Modifier.bigPictureRailFocusTarget(requester: FocusRequester? = null): Modifier {
    val railFocus = LocalBigPictureRailFocus.current
    if (railFocus == null) return if (requester == null) this else focusRequester(requester)

    val targetRequester = requester ?: remember { FocusRequester() }
    val container = LocalPinnableContainer.current
    val target = remember(targetRequester, container) { BigPictureRailFocus.Target(targetRequester, container) }
    return focusRequester(targetRequester).onFocusChanged { railFocus.onFocusChanged(target, it.isFocused) }
}
