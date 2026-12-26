package com.nuvio.tv.ui.components

import android.view.KeyEvent
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp

internal val LocalKeepShelfFocusInsidePadding = staticCompositionLocalOf { false }

internal val shelfFocusScrollAnimation = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = SHELF_SCROLL_STIFFNESS
)

/** Bring a lazy item into range when it cannot receive focus yet. */
internal suspend fun LazyListState.revealAdjacentShelfItem(currentIndex: Int, targetIndex: Int) {
    val info = layoutInfo
    val current = info.visibleItemsInfo.firstOrNull { it.index == currentIndex }
    val target = info.visibleItemsInfo.firstOrNull { it.index == targetIndex }
    val reference = target ?: current
    if (reference == null || target == null && kotlin.math.abs(targetIndex - currentIndex) != 1) {
        animateScrollToItem(targetIndex)
        return
    }
    val size = reference.size
    val offset = target?.offset ?: run {
        val step = size + info.mainAxisItemSpacing
        reference.offset + if (targetIndex > currentIndex) step else -step
    }
    val viewportEnd = info.viewportEndOffset - info.afterContentPadding
    val distance = when {
        offset < 0 -> offset
        offset + size > viewportEnd -> offset + size - viewportEnd
        else -> 0
    }
    if (distance != 0) animateScrollBy(distance.toFloat(), shelfFocusScrollAnimation)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NuvioLazyRow(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: LazyListScope.() -> Unit
) {
    val parentSpec = LocalBringIntoViewSpec.current
    val keepInsets = LocalKeepShelfFocusInsidePadding.current
    val direction = LocalLayoutDirection.current
    val (leftInset, rightInset) = with(LocalDensity.current) {
        contentPadding.calculateLeftPadding(direction).toPx() to
            contentPadding.calculateRightPadding(direction).toPx()
    }
    val horizontalScroll = remember { ShelfHorizontalScrollSpec() }
    val rowSpec = remember(parentSpec, keepInsets, leftInset, rightInset, horizontalScroll) {
        object : BringIntoViewSpec by parentSpec {
            @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
            override val scrollAnimationSpec: AnimationSpec<Float> = horizontalScroll

            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                if (!keepInsets || size > containerSize - leftInset - rightInset) {
                    return parentSpec.calculateScrollDistance(offset, size, containerSize)
                }
                val end = offset + size
                return when {
                    offset < leftInset -> offset - leftInset
                    end > containerSize - rightInset -> end - (containerSize - rightInset)
                    else -> 0f
                }
            }
        }
    }

    CompositionLocalProvider(LocalBringIntoViewSpec provides rowSpec) {
        LazyRow(
            modifier = modifier.onPreviewKeyEvent { event ->
                val key = event.nativeKeyEvent
                if (key.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || key.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    when (key.action) {
                        KeyEvent.ACTION_DOWN -> horizontalScroll.onKeyDown(key.keyCode, key.repeatCount > 0, key.eventTime)
                        KeyEvent.ACTION_UP -> horizontalScroll.onKeyUp(key.keyCode)
                    }
                }
                false
            },
            state = state,
            contentPadding = contentPadding,
            horizontalArrangement = horizontalArrangement,
            content = content
        )
    }
}
