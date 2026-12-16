package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.PLACEHOLDER_IMAGE_URL
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerLoadingBackdropPolicyTest {
    @Test
    fun prefersEpisodeThumbnailDuringPlaybackStartup() {
        assertEquals(
            "https://addon.example/episode.jpg",
            resolvePlayerLoadingBackdropUrl(
                episodeThumbnailUrl = "https://addon.example/episode.jpg",
                backdropUrl = "https://image.tmdb.org/t/p/original/show-backdrop.jpg"
            )
        )
    }

    @Test
    fun fallsBackToShowBackdropWhenNoEpisodeThumbnailExists() {
        assertEquals(
            "https://image.tmdb.org/t/p/original/show-backdrop.jpg",
            resolvePlayerLoadingBackdropUrl(null, "https://image.tmdb.org/t/p/original/show-backdrop.jpg")
        )
        assertEquals(
            "https://image.tmdb.org/t/p/original/show-backdrop.jpg",
            resolvePlayerLoadingBackdropUrl(PLACEHOLDER_IMAGE_URL, "https://image.tmdb.org/t/p/original/show-backdrop.jpg")
        )
    }

    @Test
    fun returnsNullWhenNoUsableArtworkExists() {
        assertEquals(null, resolvePlayerLoadingBackdropUrl(" ", null))
    }
}
