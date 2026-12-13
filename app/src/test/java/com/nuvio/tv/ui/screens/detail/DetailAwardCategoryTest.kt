package com.nuvio.tv.ui.screens.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class DetailAwardCategoryTest {
    @Test
    fun `award category matches the Spanish Big Picture label`() {
        assertEquals(
            "Mejor Sonido Effects Montaje",
            detailAwardCategoryLabel("Best Sound Effects Editing", "Best Sound Effects Editing")
        )
    }

    @Test
    fun `award category keeps already localized values`() {
        assertEquals(
            "Mejor Fotografía",
            detailAwardCategoryLabel("Mejor Fotografía", "Best Cinematography")
        )
    }

    @Test
    fun `award category falls back to the original when the localized value is blank`() {
        assertEquals(
            "Untranslated category",
            detailAwardCategoryLabel(" ", "Untranslated category")
        )
    }
}
