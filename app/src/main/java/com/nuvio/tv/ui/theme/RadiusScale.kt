package com.nuvio.tv.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp

/**
 * Corner radii derived from content density.
 *
 * A poster grid that packs more columns uses smaller corner radii so every tile keeps
 * the same optical weight; at the highest densities rounding is removed entirely.
 * Values are design units on the 1920x1080 grid.
 */
@Immutable
object NuvioRadiusScale {
    const val NONE = 0f
    const val XS = 16f
    const val S = 18f
    const val M = 20f
    const val L = 24f
    const val XL = 28f
    const val XXL = 32f

    fun designUnitsForColumns(columns: Int): Float = when (columns) {
        1 -> XXL
        2 -> XL
        3 -> L
        4 -> M
        5 -> S
        6 -> XS
        else -> NONE
    }

    fun forColumns(columns: Int, grid: NuvioDesignGrid): Dp =
        grid.du(designUnitsForColumns(columns))
}