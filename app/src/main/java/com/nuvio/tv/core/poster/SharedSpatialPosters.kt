package com.nuvio.tv.core.poster

/** Shared hosted SpatialPosters instance used when a profile has no custom URL override. */
object SharedSpatialPosters {
    const val BASE_URL = "https://aetherio-spatialposters.vercel.app"

    /**
     * SpatialPosters returns portrait artwork from this route. It accepts both
     * TMDB IDs and IMDb IDs; unsupported namespaces keep Aetherio's original art.
     */
    const val DEFAULT_POSTER_PATTERN =
        "$BASE_URL/api/poster/{type}/{tmdb_id|imdb_id}?lang=es&region=MX"
}
