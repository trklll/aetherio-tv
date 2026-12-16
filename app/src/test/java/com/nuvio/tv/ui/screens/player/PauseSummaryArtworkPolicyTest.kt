package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PauseSummaryArtworkPolicyTest {
    @Test
    fun `episode uses its thumbnail in landscape format`() {
        val artwork = resolvePauseSummaryArtwork(
            isEpisode = true,
            episodeThumbnailUrl = "https://image.tmdb.org/t/p/w500/episode.jpg",
            posterUrl = "https://image.tmdb.org/t/p/w500/series.jpg"
        )

        assertEquals("https://image.tmdb.org/t/p/w500/episode.jpg", artwork.imageUrl)
        assertEquals(16f / 9f, artwork.aspectRatio, 0f)
    }

    @Test
    fun `episode falls back to the poster but keeps landscape format`() {
        val artwork = resolvePauseSummaryArtwork(
            isEpisode = true,
            episodeThumbnailUrl = " ",
            posterUrl = "https://image.tmdb.org/t/p/w500/series.jpg"
        )

        assertEquals("https://image.tmdb.org/t/p/w500/series.jpg", artwork.imageUrl)
        assertEquals(16f / 9f, artwork.aspectRatio, 0f)
    }

    @Test
    fun `movie keeps its poster in portrait format`() {
        val artwork = resolvePauseSummaryArtwork(
            isEpisode = false,
            episodeThumbnailUrl = "https://image.tmdb.org/t/p/w500/episode.jpg",
            posterUrl = "https://image.tmdb.org/t/p/w500/movie.jpg"
        )

        assertEquals("https://image.tmdb.org/t/p/w500/movie.jpg", artwork.imageUrl)
        assertEquals(2f / 3f, artwork.aspectRatio, 0f)
    }
}
