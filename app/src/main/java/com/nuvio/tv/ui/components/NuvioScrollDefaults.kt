package com.nuvio.tv.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import com.nuvio.tv.ui.theme.NuvioFocus
import kotlin.coroutines.coroutineContext

internal val verticalFocusScrollAnimation = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 20f
)

@OptIn(ExperimentalFoundationApi::class)
object NuvioScrollDefaults {
    val smoothScrollSpec = object : BringIntoViewSpec {
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override val scrollAnimationSpec: AnimationSpec<Float> = verticalFocusScrollAnimation

        override fun calculateScrollDistance(
            offset: Float,
            size: Float,
            containerSize: Float
        ): Float {
            if (containerSize <= 0f || size <= 0f) return 0f
            val itemCenter = offset + size / 2f
            val viewportTarget = containerSize * NuvioFocus.tokens.scrollViewportTarget
            val distance = itemCenter - viewportTarget
            if (offset >= 0f && offset + size <= containerSize && distance > 0f && distance < 12f) {
                return 0f
            }
            return distance
        }
    }
}

/** Follow changing focus targets in one scroll, retaining speed between key repeats. */
internal suspend fun ScrollableState.followShelfFocus(
    animation: ShelfFocusScrollSpec,
    remainingDistance: () -> Float?
) {
    val motionScale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    scroll {
        var velocity = 0f
        var previousFrame = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            val remaining = remainingDistance() ?: break
            if (remaining == 0f) break
            val delta = if (motionScale == 0f || kotlin.math.abs(remaining) <= 1f) {
                remaining
            } else {
                val elapsed = ((frame - previousFrame).coerceAtMost(32_000_000L) / motionScale).toLong()
                val next = animation.getValueFromNanos(elapsed, remaining, 0f, velocity)
                velocity = animation.getVelocityFromNanos(elapsed, remaining, 0f, velocity)
                remaining - next
            }
            previousFrame = frame
            if (delta != 0f && scrollBy(delta) == 0f) break
        }
    }
}
