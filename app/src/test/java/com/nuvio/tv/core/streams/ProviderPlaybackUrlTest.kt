package com.nuvio.tv.core.streams

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderPlaybackUrlTest {
    @Test
    fun `uses a declared resolver URL even without a video extension`() {
        val url = "https://provider.example/resolve/abcdef"
        assertEquals(url, providerPlaybackUrl(url, null, isIframe = false))
    }

    @Test
    fun `skips an iframe and a search result but keeps the HLS fallback`() {
        val playlist = "https://cdn.example/video.m3u8?key=abc"
        assertEquals(playlist, providerPlaybackUrl(
            "https://provider.example/embed/abcdef",
            listOf("https://provider.example/search/video.mp4", playlist),
            isIframe = true
        ))
    }

    @Test
    fun `does not pass a file hosting page to the player`() {
        assertNull(providerPlaybackUrl("https://mega.nz/file/abcdef", null, isIframe = false))
    }
}
