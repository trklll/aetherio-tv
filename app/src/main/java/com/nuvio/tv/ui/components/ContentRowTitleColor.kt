package com.nuvio.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
internal fun contentRowTitleColor(
    focused: Boolean
): Color = animateColorAsState(
    targetValue = if (focused) Color.White else Color.White.copy(alpha = 0.6f),
    animationSpec = tween(durationMillis = 250),
    label = "contentRowTitleColor"
).value
