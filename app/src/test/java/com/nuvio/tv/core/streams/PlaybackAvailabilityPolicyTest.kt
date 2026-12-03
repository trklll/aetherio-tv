package com.nuvio.tv.core.streams

import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.AddonResource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAvailabilityPolicyTest {
    @Test
    fun `series stream resource supports tv playback type and imdb id prefix`() {
        val addon = Addon(
            id = "series-addon",
            name = "Series addon",
            version = "1",
            description = null,
            logo = null,
            baseUrl = "https://addon.example",
            catalogs = emptyList(),
            types = emptyList(),
            resources = listOf(
                AddonResource("stream", listOf("series"), listOf("tt"))
            )
        )
        val availability = PlaybackAvailability(addons = listOf(addon), isLoaded = true)

        assertEquals("series", addon.resolveStreamResourceType("tv", "tt1234567:1:1"))
        assertTrue(availability.canStream("tv", "tt1234567:1:1", "tt1234567"))
        assertFalse(availability.canStream("movie", "tt1234567:1:1", "tt1234567"))
    }
}
