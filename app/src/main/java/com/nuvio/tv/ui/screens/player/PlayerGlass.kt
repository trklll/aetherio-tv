package com.nuvio.tv.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

internal val LocalPlayerHazeState = compositionLocalOf<HazeState?> { null }
internal val LocalPlayerGlassScale = compositionLocalOf { 1f }

internal fun Modifier.playerGlassSurface(
    hazeState: HazeState?,
    shape: Shape,
    scale: Float,
    shadowElevation: Dp = 8.dp,
    borderWidth: Dp = 1.dp,
    borderColor: Color = Color(0xFFE1E6EE).copy(alpha = 0.09f),
    fallbackBackground: Color = Color(0xE6232325)
): Modifier = this
    .shadow(shadowElevation * scale, shape)
    .clip(shape)
    .then(
        hazeState?.let { state ->
            Modifier.hazeEffect(state) {
                blurRadius = 60.dp * scale
                noiseFactor = 0f
                inputScale = HazeInputScale.Fixed(0.5f)
            }
        } ?: Modifier.background(fallbackBackground)
    )
    .background(Color.White.copy(alpha = 0.12f))
    .border(borderWidth * scale, borderColor, shape)
