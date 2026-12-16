package com.nuvio.tv.ui.screens.player

internal data class PlayerTmdbMediaMetadata(
    val description: String?,
    val posterUrl: String?
)

internal fun resolvePlayerTmdbMediaMetadata(
    contentType: String?,
    movieOverview: String?,
    episodeOverview: String?,
    tmdbPosterUrl: String?
): PlayerTmdbMediaMetadata {
    val isSeries = contentType.equals("series", ignoreCase = true) ||
        contentType.equals("tv", ignoreCase = true)
    val description = if (isSeries) {
        episodeOverview.normalizedTmdbText() ?: movieOverview.normalizedTmdbText()
    } else {
        movieOverview.normalizedTmdbText()
    }

    return PlayerTmdbMediaMetadata(
        description = description,
        posterUrl = tmdbPosterUrl.normalizedTmdbText()
    )
}

private fun String?.normalizedTmdbText(): String? =
    this?.trim()?.takeIf(String::isNotEmpty)
