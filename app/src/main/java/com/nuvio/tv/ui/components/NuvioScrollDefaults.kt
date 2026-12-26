package com.nuvio.tv.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import com.nuvio.tv.ui.theme.NuvioFocus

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

/** Moves a focused shelf to its page anchor while retaining a gradual stop. */
internal suspend fun LazyListState.animateContentRowTo(
    index: Int,
    topOffsetPx: Int = 0,
    offscreenOffsetPx: Int? = null,
    animationSpec: AnimationSpec<Float> = verticalFocusScrollAnimation
) {
    val offset = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.offset ?: offscreenOffsetPx
    if (offset == null) {
        animateScrollToItem(index, scrollOffset = -topOffsetPx)
    } else {
        animateScrollBy((offset - topOffsetPx).toFloat(), animationSpec)
    }
}
