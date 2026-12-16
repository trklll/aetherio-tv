package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.core.tmdb.TmdbEpisodeEnrichment
import com.nuvio.tv.domain.model.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerEpisodeRowPolicyTest {
    @Test
    fun `episodes are scoped to selected season and ordered by episode number`() {
        val episodes = listOf(
            video(id = "s2e1", season = 2, episode = 1),
            video(id = "s1e3", season = 1, episode = 3),
            video(id = "s1e1", season = 1, episode = 1),
            video(id = "s1e2", season = 1, episode = 2),
        )

        assertEquals(
            listOf("s1e1", "s1e2", "s1e3"),
            PlayerEpisodeRowPolicy.episodesForSeason(episodes, season = 1).map(Video::id)
        )
    }

    @Test
    fun `initial focus follows current episode and falls back to first item`() {
        val episodes = listOf(
            video(id = "s1e1", season = 1, episode = 1),
            video(id = "s1e2", season = 1, episode = 2),
        )

        assertEquals(1, PlayerEpisodeRowPolicy.initialFocusIndex(episodes, season = 1, episode = 2))
        assertEquals(0, PlayerEpisodeRowPolicy.initialFocusIndex(episodes, season = 1, episode = 9))
        assertEquals(-1, PlayerEpisodeRowPolicy.initialFocusIndex(emptyList(), season = 1, episode = 1))
    }

    @Test
    fun `tmdb data fills episode cards without replacing playback identity`() {
        val episode = video(
            id = "provider:show:1:4",
            season = 1,
            episode = 4,
            title = "Provider title",
            overview = null,
            thumbnail = "provider-still.jpg",
            released = null,
            runtime = null,
        )
        val tmdb = TmdbEpisodeEnrichment(
            title = "TMDB title",
            overview = "Episode synopsis",
            thumbnail = "tmdb-still.jpg",
            airDate = "2024-01-02",
            runtimeMinutes = 48,
        )

        val enriched = PlayerEpisodeRowPolicy.mergeTmdbMetadata(
            listOf(episode),
            mapOf((1 to 4) to tmdb),
        ).single()

        assertEquals(episode.id, enriched.id)
        assertEquals("TMDB title", enriched.title)
        assertEquals("Episode synopsis", enriched.overview)
        assertEquals("tmdb-still.jpg", enriched.thumbnail)
        assertEquals("2024-01-02", enriched.released)
        assertEquals(48, enriched.runtime)
    }

    @Test
    fun `empty tmdb values preserve provider metadata`() {
        val episode = video(
            id = "provider:show:1:4",
            season = 1,
            episode = 4,
            title = "Provider title",
            overview = "Provider synopsis",
            thumbnail = "provider-still.jpg",
            released = "2023-12-31",
            runtime = 47,
        )
        val tmdb = TmdbEpisodeEnrichment(
            title = " ",
            overview = null,
            thumbnail = null,
            airDate = "",
            runtimeMinutes = 0,
        )

        val enriched = PlayerEpisodeRowPolicy.mergeTmdbMetadata(
            listOf(episode),
            mapOf((1 to 4) to tmdb),
        ).single()

        assertEquals("Provider title", enriched.title)
        assertEquals("Provider synopsis", enriched.overview)
        assertEquals("provider-still.jpg", enriched.thumbnail)
        assertEquals("2023-12-31", enriched.released)
        assertEquals(47, enriched.runtime)
    }

    private fun video(
        id: String,
        season: Int?,
        episode: Int?,
        title: String = id,
        overview: String? = null,
        thumbnail: String? = null,
        released: String? = null,
        runtime: Int? = null,
    ) = Video(
        id = id,
        title = title,
        released = released,
        thumbnail = thumbnail,
        season = season,
        episode = episode,
        overview = overview,
        runtime = runtime,
    )
}
