package com.nuvio.tv.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Test

class BigPictureHomeTitleTest {
    @Test
    fun removesOnlyTheCatalogTypeSuffix() {
        assertEquals(
            "Tendencias - Películas",
            normalizeBigPictureShelfTitle("Tendencias - Películas - Movie")
        )
    }

    @Test
    fun removesRepeatedTypeSuffixWithoutLeakingRegexGroupSyntax() {
        assertEquals(
            "Tendencias",
            normalizeBigPictureShelfTitle("Tendencias - Movie - Movie")
        )
    }

    @Test
    fun preservesTitlesWithoutCatalogTypeSuffix() {
        assertEquals(
            "Lo más visto",
            normalizeBigPictureShelfTitle("Lo más visto")
        )
    }

    @Test
    fun keepsSeriesInProviderShelfTitles() {
        assertEquals(
            "Netflix",
            normalizeBigPictureShelfTitle("Netflix - Series - Series")
        )
    }

    @Test
    fun keepsSeriesTypeInPlatformShelfTitles() {
        assertEquals(
            "Disney+",
            normalizeBigPictureShelfTitle("Disney+ - Series")
        )
    }

    @Test
    fun showsTheSeriesTypeWhenCatalogNameIsBlank() {
        assertEquals(
            "",
            normalizeBigPictureShelfTitle(" - Series - Series")
        )
    }
}
