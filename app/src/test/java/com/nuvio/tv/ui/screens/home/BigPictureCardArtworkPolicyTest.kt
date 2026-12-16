package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.PLACEHOLDER_IMAGE_URL
import org.junit.Assert.assertEquals
import org.junit.Test

class BigPictureCardArtworkPolicyTest {
    @Test
    fun prefersEpisodeThumbnailWhenAvailable() {
        assertEquals(
            "episode-still.jpg",
            resolveBigPictureCardArtwork(
                episodeThumbnail = "episode-still.jpg",
                backdrop = "show-backdrop.jpg",
                poster = "poster.jpg",
                preferBackdrop = true
            )
        )
    }

    @Test
    fun skipsBlankOrPlaceholderEpisodeThumbnail() {
        assertEquals(
            "show-backdrop.jpg",
            resolveBigPictureCardArtwork(
                episodeThumbnail = PLACEHOLDER_IMAGE_URL,
                backdrop = "show-backdrop.jpg",
                poster = "poster.jpg",
                preferBackdrop = true
            )
        )
        assertEquals(
            "show-backdrop.jpg",
            resolveBigPictureCardArtwork(
                episodeThumbnail = " ",
                backdrop = "show-backdrop.jpg",
                poster = "poster.jpg",
                preferBackdrop = true
            )
        )
    }

    @Test
    fun fallsBackToPosterWhenNoHorizontalBackdropIsPreferred() {
        assertEquals(
            "poster.jpg",
            resolveBigPictureCardArtwork(
                episodeThumbnail = " ",
                backdrop = "show-backdrop.jpg",
                poster = "poster.jpg",
                preferBackdrop = false
            )
        )
    }
}
