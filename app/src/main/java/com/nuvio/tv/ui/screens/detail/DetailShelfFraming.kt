package com.nuvio.tv.ui.screens.detail

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween

internal val detailFocusScrollAnimation = tween<Float>(
    durationMillis = 420,
    easing = CubicBezierEasing(0.16f, 0.36f, 0.28f, 1f)
)

/** Place the heading in the upper third, moving taller shelves up to keep them visible. */
internal fun detailShelfTop(viewportSize: Float, rowSize: Float, headingGap: Float): Float =
    (viewportSize / 3f - headingGap).coerceIn(0f, (viewportSize - rowSize).coerceAtLeast(0f))

/** Scroll only as far as necessary to reveal the target's bounds. */
internal fun detailScrollDistanceToFit(offset: Float, size: Float, viewportSize: Float): Float {
    if (size <= 0f || viewportSize <= 0f) return 0f
    val end = offset + size
    return when {
        offset < 0f && end <= viewportSize -> offset
        offset >= 0f && end > viewportSize -> end - viewportSize
        else -> 0f
    }
}
