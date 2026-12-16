package com.nuvio.tv.ui.screens.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class DetailLogoImageUrlTest {
    @Test
    fun requestsSizedTmdbLogoInsteadOfOriginal() {
        assertEquals(
            "https://image.tmdb.org/t/p/w500/series-logo.png",
            tmdbLogoUrlForDisplay("https://image.tmdb.org/t/p/original/series-logo.png")
        )
    }

    @Test
    fun leavesAlreadySizedTmdbLogoUnchanged() {
        val url = "https://image.tmdb.org/t/p/w500/series-logo.png"
        assertEquals(url, tmdbLogoUrlForDisplay(url))
    }

    @Test
    fun leavesExternalLogoUrlsUnchanged() {
        val url = "https://cdn.example.test/logos/series.png"
        assertEquals(url, tmdbLogoUrlForDisplay(url))
    }

    @Test
    fun preservesFastLogoWhenFullEnrichmentHasNoLogo() {
        val logo = "https://image.tmdb.org/t/p/w500/series-logo.png"
        assertEquals(logo, resolveDetailLogoUrl(null, logo))
    }

    @Test
    fun prefersFullEnrichmentLogoWhenAvailable() {
        assertEquals(
            "https://image.tmdb.org/t/p/w500/enriched-logo.png",
            resolveDetailLogoUrl(
                "https://image.tmdb.org/t/p/w500/enriched-logo.png",
                "https://image.tmdb.org/t/p/w500/fast-logo.png"
            )
        )
    }
}
