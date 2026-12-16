package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerTmdbMediaMetadataPolicyTest {
    @Test
    fun `movie uses TMDB movie overview and poster`() {
        val metadata = resolvePlayerTmdbMediaMetadata(
            contentType = "movie",
            movieOverview = "TMDB movie synopsis",
            episodeOverview = "An unrelated episode",
            tmdbPosterUrl = "https://image.tmdb.org/t/p/w500/movie.jpg"
        )

        assertEquals("TMDB movie synopsis", metadata.description)
        assertEquals("https://image.tmdb.org/t/p/w500/movie.jpg", metadata.posterUrl)
    }

    @Test
    fun `series prefers the current episode overview and keeps the TMDB poster`() {
        val metadata = resolvePlayerTmdbMediaMetadata(
            contentType = "series",
            movieOverview = "TMDB series synopsis",
            episodeOverview = "TMDB episode synopsis",
            tmdbPosterUrl = "https://image.tmdb.org/t/p/w500/series.jpg"
        )

        assertEquals("TMDB episode synopsis", metadata.description)
        assertEquals("https://image.tmdb.org/t/p/w500/series.jpg", metadata.posterUrl)
    }

    @Test
    fun `blank TMDB fields are treated as unavailable`() {
        val metadata = resolvePlayerTmdbMediaMetadata(
            contentType = "movie",
            movieOverview = " ",
            episodeOverview = null,
            tmdbPosterUrl = ""
        )

        assertEquals(null, metadata.description)
        assertEquals(null, metadata.posterUrl)
    }
}
