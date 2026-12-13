package com.nuvio.tv.ui.screens.library

import com.nuvio.tv.domain.model.LibraryEntry
import com.nuvio.tv.domain.model.WatchedItem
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

    private fun entry(id: String, type: String, title: String) = LibraryEntry(
        id = id, type = type, name = title, poster = null, background = null, logo = null,
        description = null, releaseInfo = null, imdbRating = null, genres = emptyList(), addonBaseUrl = null
    )
}
