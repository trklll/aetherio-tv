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
    fun acceptsDefaultAndCustomHttpManifestUrls() {
        assertTrue(AetherioAddonPolicy.isAllowedAddonUrl("https://aetherio-provider-hub.xoolinnbeats.workers.dev/manifest.json"))
        assertTrue(AetherioAddonPolicy.isAllowedAddonUrl(
            "https://opensubtitles.stremio.homes/ea%7Ces%7Csp/ai-translated=true%7Cfrom=all%7Cauto-adjustment=true/manifest.json"
        ))
        assertTrue(AetherioAddonPolicy.isAllowedAddonUrl("https://other.example/manifest.json"))
        assertTrue(AetherioAddonPolicy.isAllowedAddonUrl("http://addon.local:8080/manifest.json"))
    }

    @Test
    fun rejectsInvalidManifestUrls() {
        assertFalse(AetherioAddonPolicy.isAllowedAddonUrl("file:///manifest.json"))
        assertFalse(AetherioAddonPolicy.isAllowedAddonUrl("https://"))
        assertFalse(AetherioAddonPolicy.isAllowedAddonUrl("https://user:pass@addon.example/manifest.json"))
        assertFalse(AetherioAddonPolicy.isAllowedAddonUrl("https://addon.example/manifest.json#fragment"))
    }

    @Test
    fun keepsCustomUrlsAndPreservesCaseSensitiveConfiguration() {
        val providerHub = AetherioAddonPolicy.defaultUrls.first()

        assertEquals(
            listOf(
                providerHub,
                "https://addon.example/Setup?config=AbC/",
                "https://addon.example/Setup?config=abc/"
            ),
            AetherioAddonPolicy.normalizeConfiguredUrls(
                listOf(
                    providerHub,
                    "https://addon.example/Setup/manifest.json?config=AbC/",
                    "https://addon.example/Setup?config=AbC/",
                    "file:///manifest.json",
                    "https://addon.example/Setup/manifest.json/?config=abc/"
                )
            )
        )
    }

    @Test
    fun excludesCustomUrlsFromAetherioCloudSync() {
        assertTrue(AetherioAddonPolicy.defaultUrls.all(AetherioAddonPolicy::isCloudAddonUrl))
        assertFalse(AetherioAddonPolicy.isCloudAddonUrl("https://addon.example/Setup?config=AbC"))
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
