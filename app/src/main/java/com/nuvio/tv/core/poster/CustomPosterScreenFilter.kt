package com.nuvio.tv.core.poster

/**
 * Returns the pattern only if [screen] is enabled in [enabledScreens], empty string otherwise.
 * This avoids unnecessary poster URL resolution for disabled screens.
 */
fun patternForScreen(
    pattern: String,
    screen: CustomPosterScreen,
    enabledScreens: Set<CustomPosterScreen>,
    topRankedRow: Boolean = false,
    catalogType: String? = null,
    catalogSource: String? = null
): String {
    if (screen !in CustomPosterScreen.SPATIAL_POSTER_SCREENS || screen !in enabledScreens) return ""
    if (SharedSpatialPosters.ownsPattern(pattern) &&
        (SharedSpatialPosters.isAnimeSource(catalogType) || SharedSpatialPosters.isAnimeSource(catalogSource))
    ) return ""
    if (!SharedSpatialPosters.isDefaultPosterPattern(pattern)) return pattern

    if (topRankedRow && screen in TOP_RANKED_SPATIAL_POSTER_SCREENS) {
        return SharedSpatialPosters.TOP_ROW_POSTER_PATTERN
    }

    return if (screen in BADGELESS_SPATIAL_POSTER_SCREENS) {
        SharedSpatialPosters.MORE_LIKE_THIS_POSTER_PATTERN
    } else {
        SharedSpatialPosters.DEFAULT_POSTER_PATTERN
    }
}

private val BADGELESS_SPATIAL_POSTER_SCREENS = setOf(
    CustomPosterScreen.MORE_LIKE_THIS,
    CustomPosterScreen.ACTORS,
    CustomPosterScreen.PRODUCTIONS,
    CustomPosterScreen.LIBRARY
)

private val TOP_RANKED_SPATIAL_POSTER_SCREENS = setOf(
    CustomPosterScreen.HOME,
    CustomPosterScreen.PLATFORMS
)
