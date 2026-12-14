package com.nuvio.tv.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit

/**
 * Small typographic modifiers.
 *
 * [tabular] is the important one: animated counters and timers must not reflow as
 * digits change, so they use tabular figures.
 */
object NuvioTypeVariants {
    fun tabular(base: TextStyle): TextStyle {
        val existing = base.fontFeatureSettings?.takeIf { it.isNotBlank() }
        val features = if (existing == null) "tnum" else "$existing, tnum"
        return base.copy(fontFeatureSettings = features)
    }

    fun tight(base: TextStyle): TextStyle = base.withLineHeightScale(0.98f)

    fun tall(base: TextStyle): TextStyle = base.withLineHeightScale(1.02f)

    private fun TextStyle.withLineHeightScale(factor: Float): TextStyle {
        if (lineHeight == TextUnit.Unspecified) return this
        return copy(lineHeight = lineHeight * factor)
    }
}