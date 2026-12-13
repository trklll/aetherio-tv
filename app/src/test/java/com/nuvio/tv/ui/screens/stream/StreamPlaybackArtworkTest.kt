package com.nuvio.tv.ui.screens.stream

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamPlaybackArtworkTest {
    @Test
    fun `latest picker logo and backdrop replace stale launch artwork`() {
        val playbackInfo = playbackInfo().withCurrentArtworkFrom(
            poster = "https://images.test/current-poster.jpg",
            backdrop = "https://images.test/current-backdrop.jpg",
            logo = "https://images.test/current-logo.png"
        )

        assertEquals("https://images.test/current-poster.jpg", playbackInfo.poster)
        assertEquals("https://images.test/current-backdrop.jpg", playbackInfo.backdrop)
        assertEquals("https://images.test/current-logo.png", playbackInfo.logo)
    }

    @Test
    fun `poster keeps the loading background visible when no backdrop is available`() {
        val playbackInfo = playbackInfo().withCurrentArtworkFrom(
            poster = "https://images.test/poster.jpg",
            backdrop = null,
            logo = null
        )

        assertEquals("https://images.test/poster.jpg", playbackInfo.backdrop)
    }

    @Test
    fun `existing launch artwork survives missing or blank picker artwork`() {
        val playbackInfo = playbackInfo().withCurrentArtworkFrom(
            poster = " ",
            backdrop = null,
            logo = ""
        )

        assertEquals("https://images.test/old-poster.jpg", playbackInfo.poster)
        assertEquals("https://images.test/old-backdrop.jpg", playbackInfo.backdrop)
        assertEquals("https://images.test/old-logo.png", playbackInfo.logo)
    }

    private fun playbackInfo(backdrop: String? = "https://images.test/old-backdrop.jpg") = StreamPlaybackInfo(
        url = "https://media.test/video.mp4",
        title = "Title",
        streamName = "Source",
        year = null,
        isExternal = false,
        isTorrent = false,
        infoHash = null,
        ytId = null,
        headers = null,
        contentId = null,
        contentType = "movie",
        contentName = "Title",
        poster = "https://images.test/old-poster.jpg",
        backdrop = backdrop,
        logo = "https://images.test/old-logo.png",
        videoId = null,
        season = null,
        episode = null,
        episodeTitle = null,
        bingeGroup = null,
        profileId = 0
    )
}
