package com.nuvio.tv.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class NuvioMaterialLevel { UltraThin, Regular, Thick, UltraThick }

enum class NuvioMaterialTone { Dark, Light }

/**
 * Per-level material parameters.
 *
 * [tint] is the translucent wash drawn over the blurred backdrop.
 * [fallback] is the opaque replacement used when blur is unavailable, the device is on
 * the Low tier, or the user asked for reduced transparency.
 *
 * Values are original to Aetherio and were chosen to sit on its darker base surfaces;
 * they are not measurements of any third-party client.
 */
@Immutable
data class NuvioMaterialSpec(
    val tint: Color,
    val fallback: Color,
    val mediumBlur: Dp,
    val highBlur: Dp,
    val dithers: Boolean,
)

@Immutable
data class NuvioResolvedMaterial(
    val tint: Color,
    val blurRadius: Dp,
    val dithers: Boolean,
    val opaqueFallback: Color?,
) {
    val hasBlur: Boolean get() = blurRadius > 0.dp
}

object NuvioMaterials {
    private val UltraThinDark = NuvioMaterialSpec(
        tint = Color.White.copy(alpha = 0.08f),
        fallback = Color(0xFF1C1C1E),
        mediumBlur = 8.dp,
        highBlur = 12.dp,
        dithers = true,
    )
    private val UltraThinLight = NuvioMaterialSpec(
        tint = Color.Black.copy(alpha = 0.06f),
        fallback = Color(0xFFF2F2F7),
        mediumBlur = 8.dp,
        highBlur = 12.dp,
        dithers = true,
    )
    private val RegularDark = NuvioMaterialSpec(
        tint = Color.White.copy(alpha = 0.12f),
        fallback = Color(0xFF2C2C2E),
        mediumBlur = 16.dp,
        highBlur = 24.dp,
        dithers = true,
    )
    private val RegularLight = NuvioMaterialSpec(
        tint = Color.Black.copy(alpha = 0.10f),
        fallback = Color(0xFFE5E5EA),
        mediumBlur = 16.dp,
        highBlur = 24.dp,
        dithers = true,
    )
    private val ThickDark = NuvioMaterialSpec(
        tint = Color(0xFF262628).copy(alpha = 0.92f),
        fallback = Color(0xFF262628),
        mediumBlur = 24.dp,
        highBlur = 32.dp,
        dithers = true,
    )
    private val ThickLight = NuvioMaterialSpec(
        tint = Color(0xFFF2F2F7).copy(alpha = 0.92f),
        fallback = Color(0xFFF2F2F7),
        mediumBlur = 24.dp,
        highBlur = 32.dp,
        dithers = true,
    )
    private val UltraThickDark = NuvioMaterialSpec(
        tint = Color(0xFF1C1C1E).copy(alpha = 0.96f),
        fallback = Color(0xFF1C1C1E),
        mediumBlur = 16.dp,
        highBlur = 20.dp,
        dithers = false,
    )
    private val UltraThickLight = NuvioMaterialSpec(
        tint = Color.White.copy(alpha = 0.94f),
        fallback = Color.White,
        mediumBlur = 16.dp,
        highBlur = 20.dp,
        dithers = false,
    )

    fun spec(level: NuvioMaterialLevel, tone: NuvioMaterialTone): NuvioMaterialSpec =
        when (tone) {
            NuvioMaterialTone.Dark -> when (level) {
                NuvioMaterialLevel.UltraThin -> UltraThinDark
                NuvioMaterialLevel.Regular -> RegularDark
                NuvioMaterialLevel.Thick -> ThickDark
                NuvioMaterialLevel.UltraThick -> UltraThickDark
            }
            NuvioMaterialTone.Light -> when (level) {
                NuvioMaterialLevel.UltraThin -> UltraThinLight
                NuvioMaterialLevel.Regular -> RegularLight
                NuvioMaterialLevel.Thick -> ThickLight
                NuvioMaterialLevel.UltraThick -> UltraThickLight
            }
        }

    /**
     * Resolves a material for the current quality tier.
     *
     * Low, an unsupported API level, or reduced transparency all collapse to an opaque
     * fallback: no blur, no dither. Medium halves the radius by using the reduced
     * parameter, High uses the full radius and enables dither where the level defines it.
     */
    fun resolve(
        level: NuvioMaterialLevel,
        tone: NuvioMaterialTone,
        quality: NuvioQuality,
        blurSupported: Boolean,
        reducedTransparency: Boolean,
    ): NuvioResolvedMaterial {
        val spec = spec(level, tone)
        val useFallback = reducedTransparency || !blurSupported || quality == NuvioQuality.Low
        if (useFallback) {
            return NuvioResolvedMaterial(
                tint = spec.fallback,
                blurRadius = 0.dp,
                dithers = false,
                opaqueFallback = spec.fallback,
            )
        }
        val radius = when (quality) {
            NuvioQuality.Low -> 0.dp
            NuvioQuality.Medium -> spec.mediumBlur
            NuvioQuality.High -> spec.highBlur
        }
        return NuvioResolvedMaterial(
            tint = spec.tint,
            blurRadius = radius,
            dithers = spec.dithers && quality == NuvioQuality.High,
            opaqueFallback = null,
        )
    }
}