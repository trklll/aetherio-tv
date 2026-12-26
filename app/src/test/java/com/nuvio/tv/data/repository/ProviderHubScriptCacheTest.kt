package com.nuvio.tv.data.repository

import com.nuvio.tv.domain.model.ScraperManifestInfo
import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderHubScriptCacheTest {

    @Test
    fun `manifest and script code survive cache recreation`() {
        val directory = temporaryDirectory()
        try {
            val script = scraper(version = "1.2.3")
            val firstCache = ProviderHubScriptCache(directory)
            firstCache.writeManifest(listOf(script))
            firstCache.writeCode(script, "module.exports.getStreams = async () => [];")

            val reopenedCache = ProviderHubScriptCache(directory)

            assertEquals(listOf(script), reopenedCache.readManifest())
            assertEquals("module.exports.getStreams = async () => [];", reopenedCache.readCode(script))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `script code is not reused across manifest versions`() {
        val directory = temporaryDirectory()
        try {
            val oldScript = scraper(version = "1.0.0")
            val newScript = oldScript.copy(version = "1.0.1")
            val cache = ProviderHubScriptCache(directory)
            cache.writeCode(oldScript, "old script")

            assertNull(cache.readCode(newScript))

            cache.writeCode(newScript, "new script")

            assertEquals("new script", cache.readCode(newScript))
            assertNull(cache.readCode(oldScript))
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun scraper(version: String) = ScraperManifestInfo(
        id = "animeav1",
        name = "AnimeAV1",
        version = version,
        filename = "/scripts/animeav1.js",
        supportedTypes = listOf("tv"),
        enabled = true
    )

    private fun temporaryDirectory(): File = File(
        System.getProperty("java.io.tmpdir"),
        "aetherio-provider-hub-cache-${UUID.randomUUID()}"
    ).apply { mkdirs() }
}
