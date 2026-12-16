package com.nuvio.tv.ui.screens.detail

private val tmdbOriginalArtworkPath = Regex("""(?i)(https?://image\.tmdb\.org/t/p/)original/""")

/** Match the existing TMDB logo request size instead of downloading a full-resolution original. */
internal fun tmdbLogoUrlForDisplay(url: String): String =
    tmdbOriginalArtworkPath.replaceFirst(url) { match -> "${match.groupValues[1]}w500/" }

internal fun resolveDetailLogoUrl(enrichedLogo: String?, currentLogo: String?): String? =
    enrichedLogo?.takeIf(String::isNotBlank) ?: currentLogo?.takeIf(String::isNotBlank)
