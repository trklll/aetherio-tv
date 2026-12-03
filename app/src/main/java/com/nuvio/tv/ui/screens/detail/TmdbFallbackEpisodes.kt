package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.core.tmdb.TmdbEpisodeEnrichment
import com.nuvio.tv.domain.model.Video

/** Builds playable Stremio-style episode IDs for a series backed by TMDB metadata. */
internal fun buildTmdbFallbackVideos(
    contentId: String,
    seasonEpisodeCounts: Map<Int, Int>,
    episodeEnrichment: Map<Pair<Int, Int>, TmdbEpisodeEnrichment>,
    episodeLabel: String
): List<Video> {
    val episodeKeys = buildSet {
        seasonEpisodeCounts.forEach { (season, count) ->
            if (season >= 0 && count > 0) {
                (1..count).forEach { episode -> add(season to episode) }
            }
        }
        episodeEnrichment.keys
            .filter { (season, episode) -> season >= 0 && episode > 0 }
            .forEach(::add)
    }.sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })

    return episodeKeys.map { (season, episodeNumber) ->
        val details = episodeEnrichment[season to episodeNumber]
        Video(
            id = "$contentId:$season:$episodeNumber",
            title = details?.title?.takeIf { it.isNotBlank() } ?: "$episodeLabel $episodeNumber",
            released = details?.airDate,
            thumbnail = details?.thumbnail,
            season = season,
            episode = episodeNumber,
            overview = details?.overview,
            runtime = details?.runtimeMinutes
        )
    }
}
