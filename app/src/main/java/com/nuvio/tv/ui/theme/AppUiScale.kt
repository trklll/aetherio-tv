package com.nuvio.tv.ui.theme

import androidx.compose.ui.unit.Dp

/** App-wide Big Picture sizing, independent of the TV's system display settings. */
internal const val BIG_PICTURE_UI_SCALE = 1.25f

/**
 * BoxWithConstraints reports dimensions using the app-scaled density. Undo that factor
 * before deriving responsive sizes, so those sizes can then grow with the app UI scale.
 */
internal fun responsiveBigPictureScale(
    viewportDimension: Dp,
    referenceDimension: Dp,
    minimum: Float = 0f
): Float = (viewportDimension / referenceDimension * BIG_PICTURE_UI_SCALE).coerceAtLeast(minimum)
