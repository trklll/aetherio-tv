package com.nuvio.tv.ui.components

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp

private class HeldShelfInput {
    var job: Job? = null
    var key = 0
    var direction = 1
    var pressed = false
    var lastEvent = 0L
}

internal val heldShelfLandingAnimation = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 58f)

/** While held, move the viewport continuously; focus the landing item once. */
@Composable
internal fun Modifier.heldShelfScroll(
    state: ScrollableState,
    horizontal: Boolean,
    viewportSize: () -> Int,
    onActive: (Boolean) -> Unit = {},
    onLand: suspend (direction: Int) -> Unit
): Modifier {
    val scope = rememberCoroutineScope()
    val input = remember(state) { HeldShelfInput() }
    val size by rememberUpdatedState(viewportSize)
    val active by rememberUpdatedState(onActive)
    val land by rememberUpdatedState(onLand)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val motion = scope.coroutineContext[MotionDurationScale]

    return onPreviewKeyEvent { event ->
        val key = event.nativeKeyEvent
        val direction = when {
            horizontal && key.keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> if (rtl) 1 else -1
            horizontal && key.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> if (rtl) -1 else 1
            !horizontal && key.keyCode == KeyEvent.KEYCODE_DPAD_UP -> -1
            !horizontal && key.keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> 1
            else -> 0
        }
        if (direction == 0) return@onPreviewKeyEvent false
        if (key.action == KeyEvent.ACTION_UP) {
            if (input.key != key.keyCode) return@onPreviewKeyEvent false
            input.pressed = false
            return@onPreviewKeyEvent input.job?.isActive == true
        }
        if (key.action != KeyEvent.ACTION_DOWN || motion?.scaleFactor == 0f) return@onPreviewKeyEvent false
        if (input.job?.isActive != true && key.repeatCount == 0) return@onPreviewKeyEvent false

        input.key = key.keyCode
        input.direction = direction
        input.pressed = true
        input.lastEvent = key.eventTime
        if (input.job?.isActive == true) return@onPreviewKeyEvent true
        // A fresh press can open the rail. A repeat that reaches the edge just stops.
        if (direction > 0 && !state.canScrollForward || direction < 0 && !state.canScrollBackward) {
            return@onPreviewKeyEvent true
        }

        input.job = scope.launch {
            active(true)
            try {
                state.scroll(MutatePriority.UserInput) {
                    var previous = withFrameNanos { it }
                    var velocity = 0f
                    while (true) {
                        val frame = withFrameNanos { it }
                        val elapsed = (frame - previous).coerceAtMost(32_000_000L) / 1_000_000_000f
                        previous = frame
                        val held = input.pressed && SystemClock.uptimeMillis() - input.lastEvent < 320L
                        val target = if (held) input.direction * size() * (if (horizontal) 1.15f else 1.6f) else 0f
                        val response = if (held) 0.16f else 0.095f
                        val next = target + (velocity - target) * exp(-elapsed / response)
                        val distance = (velocity + next) * 0.5f * elapsed
                        velocity = next
                        if (distance != 0f && scrollBy(distance) == 0f) break
                        if (!held && abs(velocity) < 18f) break
                    }
                }
                land(input.direction)
            } finally {
                input.pressed = false
                active(false)
            }
        }
        true
    }
}

internal suspend fun LazyListState.landHorizontalShelf(direction: Int, requestFocus: (Int) -> Boolean) {
    val info = layoutInfo
    val edge = if (direction > 0) info.viewportEndOffset - info.afterContentPadding else 0
    val target = info.visibleItemsInfo.minByOrNull {
        val itemEdge = if (direction > 0) it.offset + it.size else it.offset
        abs(itemEdge - edge)
    } ?: return
    val delta = if (direction > 0) target.offset + target.size - edge else target.offset
    if (delta != 0) animateScrollBy(delta.toFloat(), heldShelfLandingAnimation)
    requestFocus(target.index)
}
