package com.nuvio.tv.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

internal val PlayerContextGlassBlurRadius = 52.dp
internal val StaticVideoGlass = Color(0xFF353537)

internal fun Modifier.playerVideoGlassSurface(
    shape: Shape,
    scale: Float,
    shadowElevation: Dp,
    borderWidth: Dp,
    borderColor: Color,
    imageBackdrop: HazeState? = null,
    imageBlurRadius: Dp = PlayerContextGlassBlurRadius
): Modifier = shadow(shadowElevation * scale, shape)
    .clip(shape)
    .then(if (imageBackdrop == null) {
        Modifier.background(StaticVideoGlass)
    } else {
        // Only still artwork may be sampled by the glass.
        Modifier.hazeEffect(imageBackdrop) {
            blurRadius = imageBlurRadius
            backgroundColor = Color(0xFF17191D)
            noiseFactor = 0f
            inputScale = HazeInputScale.Fixed(0.5f)
        }.background(Color(0x9417191D))
    })
    .border(borderWidth * scale, borderColor, shape)
