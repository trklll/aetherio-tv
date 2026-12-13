package com.nuvio.tv.core.streams

import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamFormatBadgeCatalogTest {
    private val testManifest = """
        {
          "entries": [
            {"pattern":"(?i)\\bweb[-_. ]?dl\\b","file":"./q-w.png","status":"downloaded"},
            {"pattern":"(?i)\\b2160p\\b","file":"./2160p.png","status":"downloaded"},
            {"pattern":"(?i)\\bhdr10\\b","file":"./hdr10.png","status":"downloaded"},
            {"pattern":"(?i)\\bhevc\\b","file":"./video-codec-hevc.png","status":"downloaded"},
            {"pattern":"(?i)\\b10[ ._-]?bit\\b","file":"./bit-depth-10bit.png","status":"downloaded"},
            {"pattern":"(?i)\\bnot-used\\b","file":"./2160p.png","status":"generated"}
          ]
        }
    """.trimIndent()

    @Test
    fun `detects PC release badges and keeps PC display ordering`() {
        val badges = StreamFormatBadgeCatalog.detectWithManifest(
            stream(name = "Film.2160p.WEB-DL.HEVC.HDR10.10bit"),
            technicalMetadata = null,
            manifestJson = testManifest
        )

        val names = badges.map { it.name }
        assertTrue(names.containsAll(listOf("WebDL", "2160p", "HDR10", "HEVC", "10-Bit")))
        assertEquals(names.size, names.distinct().size)
        assertTrue(names.indexOf("WebDL") < names.indexOf("2160p"))
        assertTrue(names.indexOf("2160p") < names.indexOf("HDR10"))
    }

    @Test
    fun `adds technical metadata badges without duplicating filename matches`() {
        val badges = StreamFormatBadgeCatalog.detectWithManifest(
            stream(name = "Film.2160p"),
            technicalMetadata = StreamFormatTechnicalMetadata(
                resolution = "2160p",
                videoCodec = "HEVC",
                audioCodec = "Dolby Atmos E-AC-3",
                audioChannels = 6,
                dynamicRange = "Dolby Vision",
                bitDepth = "10-bit"
            ),
            manifestJson = testManifest
        )

        val names = badges.map { it.name }
        assertTrue(names.containsAll(listOf("2160p", "HEVC", "Dolby Atmos", "Dolby Digital Plus", "5.1 canales", "Dolby Vision", "10-Bit")))
        assertEquals(names.size, names.distinct().size)
    }

    @Test
    fun `detects badges from cached playback text`() {
        val badges = StreamFormatBadgeCatalog.detectTextWithManifest(
            candidates = listOf("Movie.Remux.2160p", "Dolby Atmos TrueHD"),
            manifestJson = testManifest
        )

        assertTrue(badges.map { it.name }.contains("2160p"))
    }

    @Test
    fun `Big Picture title badges match the PC source and video allow-list`() {
        val badges = listOf(
            badge("Dolby Atmos", "atmos.png"),
            badge("REMUX T1", "remux-tier-1.png"),
            badge("1080p", "1080p.png"),
            badge("Remux", "q-r.png"),
            badge("WEB T1", "web-tier-1.png")
        )

        assertEquals(
            listOf("REMUX T1", "1080p", "Remux"),
            StreamFormatBadgeCatalog.bigPictureVideoBadges(badges).map { it.name }
        )
    }

    @Test
    fun `audio header badges are ordered like PC and capped at two`() {
        val badges = listOf(
            badge("Dolby TrueHD", "truehd.png"),
            badge("DTS:X", "dts-x.png"),
            badge("Dolby Atmos", "atmos.png")
        )

        assertEquals(
            listOf("Dolby Atmos", "Dolby TrueHD"),
            StreamFormatBadgeCatalog.audioHeaderBadges(badges).map { it.name }
        )
        assertEquals(emptyList<StreamBadge>(), StreamFormatBadgeCatalog.audioHeaderBadges(badges, limit = 0))
    }

    private fun badge(name: String, fileName: String) = StreamBadge(
        name = name,
        imageURL = "file:///android_asset/stream-tags/$fileName"
    )

    private fun stream(name: String) = Stream(
        name = name,
        title = null,
        description = null,
        url = null,
        ytId = null,
        infoHash = null,
        fileIdx = null,
        externalUrl = null,
        behaviorHints = null,
        addonName = "Test Addon",
        addonLogo = null
    )
}
