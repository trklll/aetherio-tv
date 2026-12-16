package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.core.tmdb.TmdbEpisodeEnrichment
import com.nuvio.tv.domain.model.Video

internal object PlayerEpisodeRowPolicy {
    fun episodesForSeason(episodes: List<Video>, season: Int?): List<Video> =
        episodes
            .asSequence()
            .filter { season == null || it.season == season }
            .sortedWith(compareBy<Video> { it.episode ?: Int.MAX_VALUE }.thenBy { it.title })
            .toList()

    fun initialFocusIndex(episodes: List<Video>, season: Int?, episode: Int?): Int {
        if (episodes.isEmpty()) return -1
        return episodes.indexOfFirst { it.season == season && it.episode == episode }
            .takeIf { it >= 0 }
            ?: 0
    }

    fun mergeTmdbMetadata(
        episodes: List<Video>,
        metadata: Map<Pair<Int, Int>, TmdbEpisodeEnrichment>,
    ): List<Video> = episodes.map { episode ->
        val season = episode.season
        val number = episode.episode
        val tmdb = if (season != null && number != null) metadata[season to number] else null
        if (tmdb == null) {
            episode
        } else {
            episode.copy(
                title = tmdb.title?.takeIf(String::isNotBlank) ?: episode.title,
                overview = tmdb.overview?.takeIf(String::isNotBlank) ?: episode.overview,
                thumbnail = tmdb.thumbnail?.takeIf(String::isNotBlank) ?: episode.thumbnail,
                released = tmdb.airDate?.takeIf(String::isNotBlank) ?: episode.released,
                runtime = tmdb.runtimeMinutes?.takeIf { it > 0 } ?: episode.runtime,
            )
        }
    }
}
