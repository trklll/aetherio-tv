package com.nuvio.tv.core.streams

import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamBehaviorHints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamSourceCardPresentationTest {
    @Test
    fun `extracts filename seeders and marks a healthy Spanish torrent as priority`() {
        val presentation = StreamSourceCardPresentation.from(
            stream(
                name = "Film audio Spanish 1.2k seeders",
                infoHash = "torrent-hash",
                behaviorHints = StreamBehaviorHints(
                    notWebReady = false,
                    bingeGroup = null,
                    countryWhitelist = null,
                    proxyHeaders = null,
                    filename = "Film.1080p.mkv"
                ),
                languages = listOf("es")
            )
        )

        assertEquals("Film.1080p.mkv", presentation.fileName)
        assertTrue(presentation.isTorrent)
        assertEquals(1200, presentation.seeders)
        assertTrue(presentation.isPriority)
    }

    @Test
    fun `respects an explicit zero seeder count and does not prioritize non web ready streams`() {
        val presentation = StreamSourceCardPresentation.from(
            stream(
                name = "Film audio Spanish 20 seeders",
                infoHash = "torrent-hash",
                seeders = 0,
                behaviorHints = StreamBehaviorHints(
                    notWebReady = true,
                    bingeGroup = null,
                    countryWhitelist = null,
                    proxyHeaders = null
                ),
                languages = listOf("Spanish")
            )
        )

        assertEquals(0, presentation.seeders)
        assertFalse(presentation.isPriority)
    }

    private fun stream(
        name: String,
        infoHash: String? = null,
        seeders: Int? = null,
        behaviorHints: StreamBehaviorHints? = null,
        languages: List<String>? = null
    ) = Stream(
        name = name,
        title = null,
        description = null,
        url = null,
        ytId = null,
        infoHash = infoHash,
        fileIdx = null,
        externalUrl = null,
        behaviorHints = behaviorHints,
        addonName = "Test Addon",
        addonLogo = null,
        seeders = seeders,
        languages = languages
    )
}
