package com.nuvio.tv.ui.design

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.lerp
import com.nuvio.tv.ui.theme.NuvioFocusModel
import com.nuvio.tv.ui.theme.NuvioFocusModels

/**
 * Focus-aware surface: zoom, elevation shadow and clipping from one progress value.
 *
 * The scale is applied first so the shadow is generated from the scaled silhouette;
 * the shadow is declared before the clip so it is not cut off by the card shape and
 * is occluded by the opaque content drawn above it.
 */
fun Modifier.nuvioFocusSurface(
    progress: Float,
    shape: Shape,
    model: NuvioFocusModel = NuvioFocusModels.Default,
): Modifier {
    val fraction = progress.coerceIn(0f, 1f)
    val scale = 1f + (model.zoom - 1f) * fraction
    val elevation = lerp(model.idleElevation, model.focusedElevation, fraction)
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .shadow(elevation = elevation, shape = shape, clip = false)
        .clip(shape)
}