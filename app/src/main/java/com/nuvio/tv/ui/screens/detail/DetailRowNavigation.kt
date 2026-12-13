package com.nuvio.tv.ui.screens.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.nuvio.tv.LocalBigPictureOpenRail
import com.nuvio.tv.LocalBigPictureRailFocus

@Composable
internal fun Modifier.detailRowNavigation(): Modifier {
    if (LocalBigPictureRailFocus.current == null) return this
    val focusManager = LocalFocusManager.current
    val openRail = LocalBigPictureOpenRail.current
    val towardsRail = if (LocalLayoutDirection.current == LayoutDirection.Ltr) {
        FocusDirection.Left
    } else {
        FocusDirection.Right
    }

    return focusProperties {
        // Preserve a row's focus restorer for vertical navigation and explicit focus requests.
        val rowExit = onExit
        onExit = {
            when (requestedFocusDirection) {
                FocusDirection.Left, FocusDirection.Right -> cancelFocusChange()
                else -> rowExit()
            }
        }
    }.onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val direction = when (event.key) {
            Key.DirectionLeft -> FocusDirection.Left
            Key.DirectionRight -> FocusDirection.Right
            else -> return@onKeyEvent false
        }
        if (!focusManager.moveFocus(direction) && direction == towardsRail) openRail()
        true
    }
}
