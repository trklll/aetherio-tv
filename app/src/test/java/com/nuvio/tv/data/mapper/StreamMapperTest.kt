package com.nuvio.tv.data.mapper

import com.nuvio.tv.data.remote.dto.BehaviorHintsDto
import com.nuvio.tv.data.remote.dto.StreamDto
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamMapperTest {
    @Test
    fun `stream source name survives mapping for provider-specific ranking`() {
        val stream = StreamDto(sourceName = "AnimeAV1")
            .toDomain(addonName = "AnimES", addonLogo = null)

        assertEquals("AnimeAV1", stream.pluginSourceName)
    }

    @Test
    fun `provider label is used when source name is missing`() {
        val stream = StreamDto(provider = "AnimeAV1")
            .toDomain(addonName = "AnimES", addonLogo = null)

        assertEquals("AnimeAV1", stream.pluginSourceName)
    }

    @Test
    fun `maps source card metadata from top level and behavior hints`() {
        val stream = StreamDto(
            seeders = 8,
            size = 1_000_000L,
            folderSize = 2_000_000L,
            indexer = "Indexer X",
            duration = 7200L,
            languages = listOf("Spanish"),
            behaviorHints = BehaviorHintsDto(
                seeders = 12,
                filename = "Film.mkv",
                indexer = "Fallback indexer"
            )
        ).toDomain(addonName = "Test Addon", addonLogo = null)

        assertEquals(8, stream.seeders)
        assertEquals(1_000_000L, stream.size)
        assertEquals(2_000_000L, stream.folderSize)
        assertEquals("Indexer X", stream.indexer)
        assertEquals(7200L, stream.duration)
        assertEquals(listOf("Spanish"), stream.languages)
        assertEquals(12, stream.behaviorHints?.seeders)
        assertEquals("Fallback indexer", stream.behaviorHints?.indexer)
    }
}
