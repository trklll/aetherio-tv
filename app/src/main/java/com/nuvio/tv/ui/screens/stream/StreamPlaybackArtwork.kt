package com.nuvio.tv.ui.screens.stream

/**
 * Carry artwork enriched while the source picker was open into the player route.
 * The saved navigation arguments can be older (and may not contain TMDB artwork).
 */
internal fun StreamPlaybackInfo.withCurrentArtworkFrom(
    poster: String?,
    backdrop: String?,
    logo: String?
): StreamPlaybackInfo {
    val currentPoster = poster?.takeIf(String::isNotBlank)
    return copy(
        poster = currentPoster ?: this.poster,
        backdrop = backdrop?.takeIf(String::isNotBlank)
            ?: currentPoster
            ?: this.backdrop
            ?: this.poster,
        logo = logo?.takeIf(String::isNotBlank) ?: this.logo
    )
}
