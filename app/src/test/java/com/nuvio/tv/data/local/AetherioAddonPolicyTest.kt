package com.nuvio.tv.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AetherioAddonPolicyTest {
    @Test
    fun defaultsOnlyToProviderHubAndOpenSubtitlesPro() {
        assertEquals(
            listOf(
                "https://aetherio-provider-hub.xoolinnbeats.workers.dev",
                "https://opensubtitles.stremio.homes/ea%7Ces%7Csp/ai-translated=true%7Cfrom=all%7Cauto-adjustment=true"
            ),
            AetherioAddonPolicy.defaultUrls
        )
    }

    @Test
    fun acceptsOnlyTheTwoDefaultManifestUrls() {
        assertTrue(AetherioAddonPolicy.isAllowedAddonUrl("https://aetherio-provider-hub.xoolinnbeats.workers.dev/manifest.json"))
        assertTrue(AetherioAddonPolicy.isAllowedAddonUrl(
            "https://opensubtitles.stremio.homes/ea%7Ces%7Csp/ai-translated=true%7Cfrom=all%7Cauto-adjustment=true/manifest.json"
        ))
        assertFalse(AetherioAddonPolicy.isAllowedAddonUrl("https://v3-cinemeta.strem.io/manifest.json"))
        assertFalse(AetherioAddonPolicy.isAllowedAddonUrl("https://other.example/manifest.json"))
    }

    @Test
    fun migratesPreviousDefaultsAndDropsOtherSources() {
        assertEquals(
            AetherioAddonPolicy.defaultUrls,
            AetherioAddonPolicy.normalizeConfiguredUrls(
                listOf(
                    "https://v3-cinemeta.strem.io",
                    "https://opensubtitles-v3.strem.io",
                    "https://other.example"
                )
            )
        )
    }

    @Test
    fun dropsUnsupportedSourcesWhenAnApprovedSourceIsPresent() {
        val providerHub = AetherioAddonPolicy.defaultUrls.first()

        assertEquals(
            listOf(providerHub),
            AetherioAddonPolicy.normalizeConfiguredUrls(
                listOf(providerHub, "https://other.example")
            )
        )
    }

    @Test
    fun preservesAllowedOrderAndAnExplicitlyEmptyList() {
        val defaults = AetherioAddonPolicy.defaultUrls
        assertEquals(
            listOf(defaults[1], defaults[0]),
            AetherioAddonPolicy.normalizeConfiguredUrls(listOf(defaults[1], defaults[0]))
        )
        assertEquals(emptyList<String>(), AetherioAddonPolicy.normalizeConfiguredUrls(emptyList()))
    }
}
