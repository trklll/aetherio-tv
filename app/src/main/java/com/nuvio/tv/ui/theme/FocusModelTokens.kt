package com.nuvio.tv.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Focus model for a focusable surface.
 *
 * [zoom] is the scale applied while focused. Focus is expressed as a continuous
 * progress value so zoom, shadow, label colour and platter can share one clock.
 */
@Immutable
data class NuvioFocusModel(
    val zoom: Float,
    val inMillis: Int = NuvioInteractions.FOCUS_IN_MILLIS,
    val outMillis: Int = NuvioInteractions.FOCUS_OUT_MILLIS,
    val candidateFraction: Float = 0.4f,
    val idleElevation: Dp = 0.dp,
    val focusedElevation: Dp = 10.dp,
    val ringWidth: Dp = 2.dp,
    val innerRingWidth: Dp = 1.dp,
)

object NuvioFocusModels {
    val Poster = NuvioFocusModel(
        zoom = NuvioComponents.tokens.posterCard.focusedScale,
        focusedElevation = 12.dp,
    )
    val Backdrop = NuvioFocusModel(
        zoom = NuvioComponents.tokens.backdropCard.focusedScale,
        focusedElevation = 10.dp,
    )
    val Collection = NuvioFocusModel(
        zoom = NuvioComponents.tokens.collectionCard.focusedScale,
        focusedElevation = 10.dp,
    )
    val ContinueWatching = NuvioFocusModel(
        zoom = NuvioComponents.tokens.continueWatchingCard.focusedScale,
        focusedElevation = 8.dp,
    )
    val Episode = NuvioFocusModel(
        zoom = NuvioComponents.tokens.episodeCard.focusedScale,
        focusedElevation = 8.dp,
    )
    val Default = Backdrop
}