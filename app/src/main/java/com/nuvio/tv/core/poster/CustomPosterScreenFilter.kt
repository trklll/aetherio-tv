package com.nuvio.tv.core.poster

/**
 * Returns the pattern only if [screen] is enabled in [enabledScreens], empty string otherwise.
 * This avoids unnecessary poster URL resolution for disabled screens.
 */
fun patternForScreen(
    pattern: String,
    screen: CustomPosterScreen,
    enabledScreens: Set<CustomPosterScreen>
): String {
    if (screen !in CustomPosterScreen.SPATIAL_POSTER_SCREENS || screen !in enabledScreens) return ""
    if (!SharedSpatialPosters.isDefaultPosterPattern(pattern)) return pattern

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
