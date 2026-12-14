package com.nuvio.tv.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.theme.NuvioTheme

/**
 * Two-tone focus ring.
 *
 * A dark outer stroke under a coloured inner stroke keeps the ring visible on both
 * bright and dark artwork, which a single-colour border cannot guarantee.
 * Intended for accessibility cursor focus; regular focus is expressed by the surface
 * zoom and shadow instead.
 */
@Composable
fun NuvioFocusRing(
    visible: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
    color: Color = NuvioTheme.colors.FocusRing,
    outerColor: Color = Color.Black.copy(alpha = 0.45f),
    outerWidth: Dp = 2.dp,
    innerWidth: Dp = 1.dp,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 100 else 200),
        label = "nuvio-focus-ring",
    )
    if (alpha <= 0.01f) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    Canvas(modifier) {
        val path = Path().apply {
            addOutline(shape.createOutline(size, layoutDirection, density))
        }
        drawPath(
            path = path,
            color = outerColor.copy(alpha = outerColor.alpha * alpha),
            style = Stroke(width = (outerWidth + innerWidth).toPx()),
        )
        drawPath(
            path = path,
            color = color.copy(alpha = color.alpha * alpha),
            style = Stroke(width = innerWidth.toPx()),
        )
    }
}