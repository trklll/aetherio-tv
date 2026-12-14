package com.nuvio.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Area-normalized design grid.
 *
 * Layout constants are authored on a 1920x1080 reference surface and converted to
 * device pixels with the geometric-mean area factor:
 *
 *   scale = sqrt(widthPx * heightPx / (1920 * 1080))
 *   pixels = designUnits * scale
 *
 * At 1920x1080 the scale is exactly 1, so a design unit equals one pixel. The result
 * is converted to [Dp] with the current density so Compose emits the intended pixels
 * regardless of the panel's density bucket.
 */
@Immutable
data class NuvioDesignGrid(
    val scale: Float,
    val density: Float,
) {
    /** Converts design units to a [Dp] that resolves to `value * scale` physical pixels. */
    fun du(value: Float): Dp {
        if (density <= 0f) return value.dp
        return (value * scale / density).dp
    }

    fun du(value: Int): Dp = du(value.toFloat())

    /** Physical pixels for a design-unit value, before dp conversion. */
    fun px(value: Float): Float = value * scale

    companion object {
        const val REFERENCE_WIDTH = 1920
        const val REFERENCE_HEIGHT = 1080
        const val REFERENCE_AREA = REFERENCE_WIDTH.toFloat() * REFERENCE_HEIGHT.toFloat()

        val Default = NuvioDesignGrid(scale = 1f, density = 1f)

        fun fromPixels(widthPx: Int, heightPx: Int, density: Float): NuvioDesignGrid {
            if (widthPx <= 0 || heightPx <= 0) return Default.copy(density = density.coerceAtLeast(1f))
            val area = widthPx.toFloat() * heightPx.toFloat()
            val scale = kotlin.math.sqrt(area / REFERENCE_AREA)
            return NuvioDesignGrid(scale = scale, density = density.coerceAtLeast(1f))
        }

        fun fromDp(widthDp: Int, heightDp: Int, density: Float): NuvioDesignGrid {
            val safeDensity = density.coerceAtLeast(1f)
            val widthPx = (widthDp * safeDensity).toInt()
            val heightPx = (heightDp * safeDensity).toInt()
            return fromPixels(widthPx, heightPx, safeDensity)
        }
    }
}

/**
 * Builds the grid for the current window.
 *
 * [screenDensity] is the density the window reports (it converts the configuration's
 * dp size back to physical pixels); [layoutDensity] is the density the UI is actually
 * laid out with, which may be larger than the system density when the app applies a
 * global UI scale. Physical pixels decide the scale, the layout density decides how
 * many dp a design unit resolves to.
 */
@Composable
fun rememberNuvioDesignGrid(
    layoutDensity: Float = LocalDensity.current.density,
    screenDensity: Float = LocalDensity.current.density,
): NuvioDesignGrid {
    val configuration = LocalConfiguration.current
    return remember(
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        layoutDensity,
        screenDensity,
    ) {
        val widthPx = (configuration.screenWidthDp * screenDensity).toInt()
        val heightPx = (configuration.screenHeightDp * screenDensity).toInt()
        NuvioDesignGrid.fromPixels(
            widthPx = widthPx,
            heightPx = heightPx,
            density = layoutDensity,
        )
    }
}

/** Safe-area insets on the 1080p design grid. */
object NuvioSafeArea {
    const val HORIZONTAL = 80f
    const val VERTICAL = 60f

    fun horizontal(grid: NuvioDesignGrid): Dp = grid.du(HORIZONTAL)

    fun vertical(grid: NuvioDesignGrid): Dp = grid.du(VERTICAL)
}