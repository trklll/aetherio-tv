package com.nuvio.tv.ui.screens.detail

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
