package com.nuvio.tv.ui.screens.player

internal data class PauseSummaryArtwork(
    val imageUrl: String?,
    val aspectRatio: Float
)

internal fun resolvePauseSummaryArtwork(
    isEpisode: Boolean,
    episodeThumbnailUrl: String?,
    posterUrl: String?
): PauseSummaryArtwork {
    val poster = posterUrl.normalizedArtworkUrl()
    if (!isEpisode) {
        return PauseSummaryArtwork(
            imageUrl = poster,
            aspectRatio = 2f / 3f
        )
    }

    return PauseSummaryArtwork(
        imageUrl = episodeThumbnailUrl.normalizedArtworkUrl() ?: poster,
        aspectRatio = 16f / 9f
    )
}

private fun String?.normalizedArtworkUrl(): String? =
    this?.trim()?.takeIf(String::isNotEmpty)
