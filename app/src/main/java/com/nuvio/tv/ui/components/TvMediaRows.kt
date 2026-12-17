package com.nuvio.tv.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.ui.theme.BIG_PICTURE_UI_SCALE

/** Media shelf measurements at 1920 × 1080, scaled to the viewport by each screen. */
internal object TvMediaRows {
    const val GUTTER = 80f
    const val CARD_GAP = 40f
    const val ROW_GAP = 78f
    const val HEADING_GAP = 10f
    const val POSTER_WIDTH = 260f
    const val POSTER_HEIGHT = 390f
    const val POSTER_FOCUS_SCALE = 1.10f
    const val LANDSCAPE_WIDTH = 320f
    const val LANDSCAPE_HEIGHT = 180f
    const val LANDSCAPE_FOCUS_SCALE = 1.125f
    // Aetherio's original widescreen card, reduced by 20% on both axes.
    const val COMPACT_LANDSCAPE_WIDTH = 510f * 0.8f
    const val COMPACT_LANDSCAPE_HEIGHT = 297.6f * 0.8f
    const val CARD_RADIUS = 20f

    // Shelf measurements already include the visual size; undo the app-wide density boost.
    fun dp(pixels: Float, scale: Float) = (pixels * scale / BIG_PICTURE_UI_SCALE).dp
    fun sp(pixels: Float, scale: Float) = (pixels * scale / BIG_PICTURE_UI_SCALE).sp
}
