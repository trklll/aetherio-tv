package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.isPlaceholder

private val tmdbSizedArtwork =
    Regex("""^(https?://image\.tmdb\.org/t/p/)[wh]\d+(?:_[a-z0-9]+)*(/)""", RegexOption.IGNORE_CASE)

internal fun originalTmdbArtwork(url: String): String =
    tmdbSizedArtwork.replaceFirst(url, "$1original$2")

internal fun resolvePlayerLoadingBackdropUrl(
    episodeThumbnailUrl: String?,
    backdropUrl: String?
): String? = (episodeThumbnailUrl?.takeUnless { it.isBlank() || it.isPlaceholder() }
    ?: backdropUrl?.takeUnless { it.isBlank() || it.isPlaceholder() })?.let(::originalTmdbArtwork)
