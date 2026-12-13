package com.nuvio.tv.core.tmdb

import com.nuvio.tv.data.remote.api.TmdbImage
import org.junit.Assert.assertEquals
import org.junit.Test

class TmdbDetailArtworkTest {
    @Test
    fun prefersUnletteredExactResolutionBeforeHigherVotes() {
        val images = listOf(
            TmdbImage("/localized.jpg", "es", width = 3840, height = 2160, voteAverage = 10.0),
            TmdbImage("/low.jpg", width = 1280, height = 720, voteAverage = 9.0),
            TmdbImage("/190-votes.jpg", width = 1920, height = 1080, voteAverage = 7.0, voteCount = 190),
            TmdbImage("/4-votes.jpg", width = 1920, height = 1080, voteAverage = 7.0, voteCount = 4)
        )
        assertEquals("/190-votes.jpg", preferredDetailBackdropPath(images, "/fallback.jpg"))
    }

    @Test
    fun skipsOffRatioCandidatesAndUsesFallbackWhenNoneFit() {
        val wide = TmdbImage("/wide.jpg", width = 3000, height = 1200)
        val valid = TmdbImage("/valid.jpg", width = 1600, height = 900)
        assertEquals("/valid.jpg", preferredDetailBackdropPath(listOf(wide, valid), "/fallback.jpg"))
        assertEquals("/fallback.jpg", preferredDetailBackdropPath(listOf(wide), "/fallback.jpg"))
    }
}
