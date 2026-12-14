package com.nuvio.tv.ui.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import com.nuvio.tv.ui.theme.NuvioFocusModel
import com.nuvio.tv.ui.theme.NuvioFocusModels

/**
 * Continuous focus progress in `0f..1f`.
 *
 * Focus in is intentionally faster than focus out: the highlight feels instantaneous
 * on press while the release is slow enough to read when moving quickly across a row.
 * Hover contributes a partial value so there is a state between idle and focused.
 *
 * When motion is disabled the value jumps to its target instead of animating.
 */
@Composable
fun rememberFocusProgress(
    interactionSource: InteractionSource,
    model: NuvioFocusModel = NuvioFocusModels.Default,
    motionEnabled: Boolean = LocalNuvioMotionEnabled.current,
): State<Float> {
    val focused by interactionSource.collectIsFocusedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()

    val target = when {
        focused -> 1f
        hovered -> model.candidateFraction
        else -> 0f
    }

    val duration = if (target > 0.5f) model.inMillis else model.outMillis
    val easing = if (target > 0.5f) LinearOutSlowInEasing else FastOutSlowInEasing

    return animateFloatAsState(
        targetValue = target,
        animationSpec = if (motionEnabled) tween(durationMillis = duration, easing = easing) else snap(),
        label = "nuvio-focus-progress",
    )
}