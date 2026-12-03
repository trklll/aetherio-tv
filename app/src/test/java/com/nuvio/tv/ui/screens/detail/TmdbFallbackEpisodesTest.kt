package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.core.tmdb.TmdbEpisodeEnrichment
import org.junit.Assert.assertEquals
import org.junit.Test

class TmdbFallbackEpisodesTest {
    @Test
    fun `fallback episode catalog creates stream-compatible ids and fills available metadata`() {
        val episodes = buildTmdbFallbackVideos(
            contentId = "tt0396375",
            seasonEpisodeCounts = mapOf(1 to 2, 2 to 1),
            episodeEnrichment = mapOf(
                (1 to 1) to TmdbEpisodeEnrichment(
                    title = "Pilot",
                    overview = "The first case.",
                    thumbnail = "https://image.example/pilot.jpg",
                    airDate = "2008-09-23",
                    runtimeMinutes = 43
                )
            ),
            episodeLabel = "Episode"
        )

        assertEquals(listOf("tt0396375:1:1", "tt0396375:1:2", "tt0396375:2:1"), episodes.map { it.id })
        assertEquals("Pilot", episodes[0].title)
        assertEquals("The first case.", episodes[0].overview)
        assertEquals("https://image.example/pilot.jpg", episodes[0].thumbnail)
        assertEquals(43, episodes[0].runtime)
        assertEquals("Episode 2", episodes[1].title)
        assertEquals(2, episodes[2].season)
    }
}
