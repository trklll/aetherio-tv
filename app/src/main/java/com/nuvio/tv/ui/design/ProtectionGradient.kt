package com.nuvio.tv.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * Bottom protection gradient for text over artwork.
 *
 * A linear fade keeps headlines legible over arbitrary art without dimming the whole
 * image. Height defaults to 416 design units so it scales with the design grid.
 */
@Composable
fun Modifier.nuvioProtectionGradient(
    strength: Float = 0.5f,
    height: Dp? = null,
): Modifier {
    val grid = LocalNuvioGrid.current
    val resolvedHeight = height ?: grid.du(416f)
    return drawBehind {
        val heightPx = resolvedHeight.toPx().coerceAtMost(size.height)
        val top = size.height - heightPx
        val brush = Brush.verticalGradient(
            0f to Color.Transparent,
            1f to Color.Black.copy(alpha = strength.coerceIn(0f, 1f)),
            startY = top,
            endY = size.height,
        )
        drawRect(
            brush = brush,
            topLeft = Offset(0f, top),
            size = Size(size.width, heightPx),
        )
    }
}
