package com.nuvio.tv.ui.screens.library

import com.nuvio.tv.domain.model.LibraryEntry
import com.nuvio.tv.domain.model.WatchedItem
import com.nuvio.tv.core.poster.CustomPosterScreen
import com.nuvio.tv.core.poster.SharedSpatialPosters
import com.nuvio.tv.core.poster.patternForScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BigPictureLibraryTest {
    @Test
    fun `saved movie and watched history share one card and keep saved artwork`() {
        val saved = entry("tmdb:12", "movie", "Cinema").copy(poster = "saved-poster")
        val history = WatchedItem("tmdb:12", "movie", "Cinema", watchedAt = 50)

        val result = buildBigPictureLibrary(listOf(saved), emptyList(), listOf(history), emptySet())

        assertEquals(1, result.size)
        assertEquals("saved-poster", result.single().poster)
        assertEquals(50L, result.single().addedAt)
        assertTrue(result.single().watched)
    }

    @Test
    fun `episode history does not mark a whole show watched until it is complete`() {
        val episode = WatchedItem("tt123", "series", "Show", season = 1, episode = 1, watchedAt = 30)

        assertFalse(buildBigPictureLibrary(emptyList(), emptyList(), listOf(episode), emptySet()).single().watched)
        assertTrue(buildBigPictureLibrary(emptyList(), emptyList(), listOf(episode), setOf("tt123")).single().watched)
    }

    @Test
    fun `library custom poster uses the shared badge-free pattern and preserves original artwork`() {
        val source = BigPictureLibraryItem("tmdb:12", "movie", "Cinema", "tmdb-poster", 0, false)
        val pattern = patternForScreen(
            SharedSpatialPosters.DEFAULT_POSTER_PATTERN,
            CustomPosterScreen.LIBRARY,
            CustomPosterScreen.DEFAULT
        )

        val result = source.withCustomPosterUrl(pattern)

        assertEquals(SharedSpatialPosters.MORE_LIKE_THIS_POSTER_PATTERN, pattern)
        assertEquals(
            "https://aetherio-spatialposters.vercel.app/api/poster/movie/12?lang=es&region=MX&by=0&br=0&badges=0&ranking=0",
            result.poster
        )
        assertEquals("tmdb-poster", result.fallbackPoster)
    }

    @Test
    fun `library keeps original poster when SpatialPosters cannot resolve the ID or screen is disabled`() {
        val source = BigPictureLibraryItem("kitsu:12", "anime", "Anime", "source-poster", 0, false)
        val disabledPattern = patternForScreen(
            SharedSpatialPosters.DEFAULT_POSTER_PATTERN,
            CustomPosterScreen.LIBRARY,
            emptySet()
        )

        assertEquals(source, source.withCustomPosterUrl(disabledPattern))
        assertEquals(source, source.withCustomPosterUrl(SharedSpatialPosters.MORE_LIKE_THIS_POSTER_PATTERN))

        val custom = BigPictureLibraryItem("tmdb:12", "movie", "Cinema", "tmdb-poster", 0, false)
            .withCustomPosterUrl(SharedSpatialPosters.MORE_LIKE_THIS_POSTER_PATTERN)
        assertEquals("tmdb-poster", custom.withCustomPosterUrl(disabledPattern).poster)
    }

    private fun entry(id: String, type: String, title: String) = LibraryEntry(
        id = id, type = type, name = title, poster = null, background = null, logo = null,
        description = null, releaseInfo = null, imdbRating = null, genres = emptyList(), addonBaseUrl = null
    )
}
