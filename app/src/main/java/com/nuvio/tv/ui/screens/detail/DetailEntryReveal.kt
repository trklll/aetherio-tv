package com.nuvio.tv.ui.screens.detail

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

private const val ELEMENT_FADE_MS = 360
internal const val DETAIL_COPY_REVEAL_DELAY_MS = 60
internal const val DETAIL_ACTION_REVEAL_DELAY_MS = 120
internal const val DETAIL_ROWS_REVEAL_DELAY_MS = 160
internal const val DETAIL_CONTENT_REVEAL_MS = DETAIL_ROWS_REVEAL_DELAY_MS + ELEMENT_FADE_MS

private val detailEntryEasing = CubicBezierEasing(0.22f, 0.12f, 0.26f, 1f)

internal fun detailEntryFraction(elapsedMs: Float, delayMs: Int = 0): Float =
    detailEntryEasing.transform(((elapsedMs - delayMs) / ELEMENT_FADE_MS).coerceIn(0f, 1f))

internal fun Modifier.revealDetailElement(
    elapsed: State<Float>,
    delayMs: Int,
    lift: Dp
): Modifier = graphicsLayer {
    val reveal = detailEntryFraction(elapsed.value, delayMs)
    alpha = reveal
    translationY = (1f - reveal) * lift.toPx()
}
