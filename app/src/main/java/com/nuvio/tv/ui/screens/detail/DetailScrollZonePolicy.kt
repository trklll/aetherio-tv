package com.nuvio.tv.ui.screens.detail

internal const val SERIES_DETAIL_SCROLL_DURATION_MS = 740
internal const val SERIES_HERO_COLLAPSED_SEASON_HEADER_HEIGHT_CSS_PX = 40

internal fun shouldCollapseSeriesSeasonHeader(
    isSeries: Boolean,
    isContentVisible: Boolean,
    isTrailerPlaying: Boolean
): Boolean = isSeries && !isContentVisible && !isTrailerPlaying

internal enum class DetailScrollZone {
    HERO,
    ENTERING_CONTENT,
    CONTENT,
    EXITING_TO_HERO
}

internal enum class DetailZoneDirection {
    UP,
    DOWN,
    OTHER
}

internal enum class DetailZoneAction {
    ENTER_CONTENT_ZONE,
    EXIT_TO_HERO_ZONE,
    CONSUME_DPAD,
    PASS_TO_FOCUS
}

/**
 * Movies have two explicit DPAD zones in Big Picture: Hero and the detail
 * shelves. Series retain their existing season-header focus path.
 */
internal fun resolveDetailZoneAction(
    zone: DetailScrollZone,
    direction: DetailZoneDirection,
    isSeries: Boolean,
    isFirstContentRowFocused: Boolean
): DetailZoneAction {
    if (isSeries || direction == DetailZoneDirection.OTHER) {
        return DetailZoneAction.PASS_TO_FOCUS
    }

    if (zone == DetailScrollZone.ENTERING_CONTENT || zone == DetailScrollZone.EXITING_TO_HERO) {
        return DetailZoneAction.CONSUME_DPAD
    }

    return when {
        zone == DetailScrollZone.HERO && direction == DetailZoneDirection.DOWN ->
            DetailZoneAction.ENTER_CONTENT_ZONE

        zone == DetailScrollZone.CONTENT &&
            direction == DetailZoneDirection.UP &&
            isFirstContentRowFocused -> DetailZoneAction.EXIT_TO_HERO_ZONE

        else -> DetailZoneAction.PASS_TO_FOCUS
    }
}

/** Calculates the absolute list scroll needed to align the movie hero at top. */
internal fun resolveMovieDetailScrollToTopPx(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    heroHeightPx: Float,
    contentHeaderHeightPx: Float
): Float? {
    if (firstVisibleItemScrollOffset < 0 || heroHeightPx < 0f || contentHeaderHeightPx < 0f) return null

    val precedingItemsPx = when (firstVisibleItemIndex) {
        0 -> 0f
        1 -> heroHeightPx
        2 -> heroHeightPx + contentHeaderHeightPx
        else -> return null
    }
    return precedingItemsPx + firstVisibleItemScrollOffset
}

/** Scrolls the rendered hero edge just above the viewport, matching PC's +24px exit gap. */
internal fun resolveSeriesEpisodeScrollDeltaPx(
    contentTopOffsetPx: Int,
    heroEdgeGapPx: Int
): Int = contentTopOffsetPx + heroEdgeGapPx
