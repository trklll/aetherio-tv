package com.nuvio.tv.ui.components

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.core.FloatAnimationSpec
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.Spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import kotlin.math.exp
import kotlin.math.sqrt

internal const val SHELF_SCROLL_STIFFNESS = 16f
private const val HELD_SCROLL_STIFFNESS = 48f
private const val REPEAT_RAMP_MS = 240f
private const val REPEAT_TIMEOUT_MS = 450L

internal class ShelfFocusScrollSpec(
    private val uptimeMillis: () -> Long = SystemClock::uptimeMillis
) : FloatAnimationSpec {
    private val settle = FloatSpringSpec(Spring.DampingRatioNoBouncy, SHELF_SCROLL_STIFFNESS)
    private val ramp = List(17) { step ->
        val progress = step / 16f
        val eased = progress * (2f - progress)
        FloatSpringSpec(Spring.DampingRatioNoBouncy, SHELF_SCROLL_STIFFNESS + (HELD_SCROLL_STIFFNESS - SHELF_SCROLL_STIFFNESS) * eased)
    }
    private var heldKey: Int? = null
    private var repeatUntil = 0L
    private var repeatStartedAt = 0L

    fun onKeyDown(keyCode: Int, isRepeat: Boolean, eventTime: Long) {
        if (heldKey != keyCode || !isRepeat || eventTime >= repeatUntil) repeatStartedAt = eventTime
        heldKey = keyCode
        repeatUntil = if (isRepeat) eventTime + REPEAT_TIMEOUT_MS else 0L
    }

    fun onKeyUp(keyCode: Int) {
        if (heldKey == keyCode) {
            heldKey = null
            repeatUntil = 0L
        }
    }

    // Compose's focus scroll re-evaluates this spec each frame with its remaining distance
    // and velocity. Switching gears keeps the same scroll alive when the key is released.
    private fun springForFrame(): FloatSpringSpec {
        val now = uptimeMillis()
        if (heldKey == null || now >= repeatUntil) return settle
        val progress = (now - repeatStartedAt).coerceAtLeast(0L) / REPEAT_RAMP_MS
        return ramp[(progress.coerceAtMost(1f) * ramp.lastIndex).toInt()]
    }

    private fun FloatSpringSpec.limitVelocity(start: Float, target: Float, velocity: Float): Float {
        val limit = (target - start) * sqrt(stiffness)
        return velocity.coerceIn(minOf(0f, limit), maxOf(0f, limit))
    }

    private fun FloatSpringSpec.brakeFactor(timeNanos: Long, start: Float, target: Float, velocity: Float): Float? {
        if (start == target) return null
        val rate = velocity / (target - start)
        // Keep the incoming speed instead of clipping it on release. An exponential tail
        // slows to the target without passing the slot when the normal spring would overshoot.
        return if (rate.isFinite() && rate > sqrt(stiffness)) exp(-rate * (timeNanos / 1_000_000_000f)) else null
    }

    override fun getValueFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float
    ): Float = with(springForFrame()) {
        val brake = brakeFactor(playTimeNanos, initialValue, targetValue, initialVelocity)
        if (brake != null) targetValue + (initialValue - targetValue) * brake
        else getValueFromNanos(playTimeNanos, initialValue, targetValue, limitVelocity(initialValue, targetValue, initialVelocity))
    }

    override fun getVelocityFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float
    ): Float = with(springForFrame()) {
        val brake = brakeFactor(playTimeNanos, initialValue, targetValue, initialVelocity)
        if (brake != null) initialVelocity * brake
        else getVelocityFromNanos(playTimeNanos, initialValue, targetValue, limitVelocity(initialValue, targetValue, initialVelocity))
    }

    override fun getDurationNanos(initialValue: Float, targetValue: Float, initialVelocity: Float): Long =
        with(springForFrame()) {
            getDurationNanos(initialValue, targetValue, limitVelocity(initialValue, targetValue, initialVelocity))
        }

    override fun getEndVelocity(initialValue: Float, targetValue: Float, initialVelocity: Float): Float = 0f
}

internal fun Modifier.trackShelfRepeat(spec: ShelfFocusScrollSpec, horizontal: Boolean): Modifier =
    onPreviewKeyEvent { event ->
        val key = event.nativeKeyEvent
        val matches = if (horizontal) {
            key.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || key.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        } else {
            key.keyCode == KeyEvent.KEYCODE_DPAD_UP || key.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        }
        if (matches) {
            when (key.action) {
                KeyEvent.ACTION_DOWN -> spec.onKeyDown(key.keyCode, key.repeatCount > 0, key.eventTime)
                KeyEvent.ACTION_UP -> spec.onKeyUp(key.keyCode)
            }
        }
        false
    }
