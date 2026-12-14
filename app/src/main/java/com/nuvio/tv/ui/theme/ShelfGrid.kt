package com.nuvio.tv.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Shelf geometry derived from a column count.
 *
 * Item width = (safe-area width - (columns - 1) * gutter) / columns, floored to whole
 * design units; the height assumes a 16:9 tile unless the variant is square.
 *
 * [NuvioShelfVariant] mirrors the named layout variants: each one fixes its column
 * count, its own corner radius and, for the logo row, a square aspect.
 */
@Immutable
data class NuvioShelfVariant(
    val name: String,
    val columns: Int,
    val radiusDesignUnits: Float,
    val verticalSpacingDesignUnits: Float = 109f,
    val square: Boolean = false,
)

@Immutable
object NuvioShelfGrid {
    const val GUTTER = 40f
    const val SAFE_AREA_WIDTH = 1760f

    val A = NuvioShelfVariant("A", columns = 2, radiusDesignUnits = NuvioRadiusScale.XL)
    val B = NuvioShelfVariant("B", columns = 3, radiusDesignUnits = NuvioRadiusScale.L)
    val C = NuvioShelfVariant("C", columns = 4, radiusDesignUnits = NuvioRadiusScale.M)
    val D = NuvioShelfVariant("D", columns = 5, radiusDesignUnits = NuvioRadiusScale.M)
    val E = NuvioShelfVariant("E", columns = 6, radiusDesignUnits = NuvioRadiusScale.S)
    val F = NuvioShelfVariant("F", columns = 8, radiusDesignUnits = NuvioRadiusScale.S)
    val L = NuvioShelfVariant(
        name = "L",
        columns = 5,
        radiusDesignUnits = NuvioRadiusScale.L,
        verticalSpacingDesignUnits = 104f,
        square = true,
    )

    val variants: List<NuvioShelfVariant> = listOf(A, B, C, D, E, F, L)

    fun itemWidthDesignUnits(
        columns: Int,
        safeAreaWidth: Float = SAFE_AREA_WIDTH,
        gutter: Float = GUTTER,
    ): Float {
        if (columns <= 0) return 0f
        val total = safeAreaWidth - (columns - 1) * gutter
        if (total <= 0f) return 0f
        return floor(total / columns)
    }

    fun itemHeightDesignUnits(
        columns: Int,
        square: Boolean = false,
        aspectRatio: Float = 16f / 9f,
    ): Float {
        val width = itemWidthDesignUnits(columns)
        if (width <= 0f) return 0f
        return if (square) width else (width / aspectRatio).roundToInt().toFloat()
    }

    fun itemWidthDesignUnits(variant: NuvioShelfVariant): Float =
        itemWidthDesignUnits(variant.columns)

    fun itemHeightDesignUnits(variant: NuvioShelfVariant): Float =
        itemHeightDesignUnits(variant.columns, square = variant.square)

    fun itemWidth(columns: Int, grid: NuvioDesignGrid): Dp =
        grid.du(itemWidthDesignUnits(columns))

    fun itemHeight(columns: Int, grid: NuvioDesignGrid): Dp =
        grid.du(itemHeightDesignUnits(columns))

    fun radius(variant: NuvioShelfVariant, grid: NuvioDesignGrid): Dp =
        grid.du(variant.radiusDesignUnits)

    fun radius(columns: Int, grid: NuvioDesignGrid): Dp =
        NuvioRadiusScale.forColumns(columns, grid)
}