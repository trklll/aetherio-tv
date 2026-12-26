package com.nuvio.tv.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.ui.theme.BIG_PICTURE_UI_SCALE

/** Media shelf measurements at 1920 × 1080, scaled to the viewport by each screen. */
internal object TvMediaRows {
    const val GUTTER = 80f
    const val CARD_GAP = 40f
    const val ROW_GAP = 78f
    const val HEADING_GAP = 10f
    const val HEADING_SIZE = 32f
    const val HEADING_LINE_HEIGHT = 38f
    const val HEADING_FOCUS_LIFT = 14f
    const val WIDE_CARD_GAP = CARD_GAP * 0.675f
    const val CHRONOLOGICAL_CARD_GAP = CARD_GAP * 1.05f
    const val WIDE_FOCUS_SCALE = 1.045f
    const val POSTER_WIDTH = 260f
    const val POSTER_HEIGHT = 390f
    const val POSTER_FOCUS_SCALE = 1.10f
    const val LANDSCAPE_WIDTH = 320f
    const val LANDSCAPE_HEIGHT = 180f
    // Aetherio's original widescreen card, reduced by 20% on both axes.
    const val COMPACT_LANDSCAPE_WIDTH = 510f * 0.8f
    const val COMPACT_LANDSCAPE_HEIGHT = 297.6f * 0.8f
    const val CARD_RADIUS = 20f
    const val FEATURED_CARD_RADIUS = CARD_RADIUS * 1.35f

    fun cardRadius(scale: Float, wide: Boolean): Dp =
        dp(if (wide) CARD_RADIUS * 0.9f else CARD_RADIUS, scale)

    // Shelf measurements already include the visual size; undo the app-wide density boost.
    fun dp(pixels: Float, scale: Float) = (pixels * scale / BIG_PICTURE_UI_SCALE).dp
    fun sp(pixels: Float, scale: Float) = (pixels * scale / BIG_PICTURE_UI_SCALE).sp
}
