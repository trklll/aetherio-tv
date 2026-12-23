package com.nuvio.tv.core.poster

/** Shared hosted SpatialPosters instance used when a profile has no custom URL override. */
object SharedSpatialPosters {
    const val BASE_URL = "https://aetherio-spatialposters.vercel.app"

    private const val PORTRAIT_POSTER_PATTERN =
        "$BASE_URL/api/poster/{type}/{tmdb_id|imdb_id}?lang=es&region=MX"

    /**
     * SpatialPosters returns portrait artwork from this route. It accepts both
     * TMDB IDs and IMDb IDs; unsupported namespaces keep Aetherio's original art.
     */
    const val DEFAULT_POSTER_PATTERN = "$PORTRAIT_POSTER_PATTERN&by=0&br=0"

    /** More Like This hides both global and ranking badges in addition to year/rating. */
    const val MORE_LIKE_THIS_POSTER_PATTERN =
        "$PORTRAIT_POSTER_PATTERN&by=0&br=0&badges=0&ranking=0"

    /** Top shelves keep only Aetherio's own card numbering, with no SpatialPosters badges. */
    const val TOP_ROW_POSTER_PATTERN = MORE_LIKE_THIS_POSTER_PATTERN

    /** Previous app releases used this URL before year/rating were disabled by default. */
    internal const val LEGACY_DEFAULT_POSTER_PATTERN = PORTRAIT_POSTER_PATTERN

    fun isDefaultPosterPattern(pattern: String): Boolean =
        pattern == DEFAULT_POSTER_PATTERN || pattern == LEGACY_DEFAULT_POSTER_PATTERN

    private val animeSource = Regex("""(?:^|[^a-z0-9])(?:anime|anilist|animelist|animeav1|henaojara|tioanime|latanime|kitsu)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE)
    private val tmdbId = Regex("""tmdb:[1-9][0-9]*""")
    private val imdbId = Regex("""tt[0-9]+""")

    internal fun isAnimeSource(value: String?): Boolean = value != null && animeSource.containsMatchIn(value)

    internal fun canUseContentId(id: String): Boolean =
        tmdbId.matches(id) || imdbId.matches(id)

    internal fun ownsPattern(pattern: String): Boolean =
        pattern.startsWith("$BASE_URL/", ignoreCase = true)
}
