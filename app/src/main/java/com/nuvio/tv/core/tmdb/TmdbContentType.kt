package com.nuvio.tv.core.tmdb

import com.nuvio.tv.domain.model.ContentType
import java.util.Locale

/** Maps app/addon media labels to the movie/TV types accepted by TMDB. */
internal fun tmdbContentTypeFromApiType(apiType: String?): ContentType? =
    when (apiType?.trim()?.lowercase(Locale.ROOT).orEmpty()) {
        "movie", "film" -> ContentType.MOVIE
        "series", "tv", "show", "tvshow", "anime" -> ContentType.SERIES
        else -> null
    }
