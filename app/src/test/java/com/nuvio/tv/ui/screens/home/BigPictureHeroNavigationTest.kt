package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PLACEHOLDER_IMAGE_URL
import com.nuvio.tv.domain.model.PosterShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BigPictureHeroNavigationTest {
    @Test
    fun `Big Picture shows featured titles even if the hidden legacy preference is off`() {
        val featured = title("featured", "featured.jpg")
        val state = HomeUiState(heroSectionEnabled = false, heroItems = listOf(featured))

        assertEquals(listOf(featured), state.bigPictureHeroItems())
    }

    @Test
    fun `Big Picture falls back to visible catalog titles with real artwork`() {
        val placeholder = title("pending", PLACEHOLDER_IMAGE_URL)
        val visible = title("visible", "visible.jpg")
        val state = HomeUiState(
            kidsProfileEnabled = true,
            heroItems = listOf(placeholder),
            catalogRows = listOf(
                CatalogRow("kids", "Kids", "", "family", "Familia", ContentType.MOVIE,
                    items = listOf(placeholder, visible, visible))
            )
        )

        assertEquals(listOf(visible), state.bigPictureHeroItems())
    }

    private fun title(id: String, poster: String) = MetaPreview(
        id = id,
        type = ContentType.MOVIE,
        name = id,
        poster = poster,
        posterShape = PosterShape.POSTER,
        background = null,
        logo = null,
        description = null,
        releaseInfo = null,
        imdbRating = null,
        genres = emptyList()
    )

    @Test
    fun `left moves to the previous hero but does not wrap before the first`() {
        assertEquals(2, bigPictureHeroIndexAfterStep(currentIndex = 3, itemCount = 5, step = -1))
        assertEquals(0, bigPictureHeroIndexAfterStep(currentIndex = 1, itemCount = 5, step = -1))
        assertNull(bigPictureHeroIndexAfterStep(currentIndex = 0, itemCount = 5, step = -1))
    }

    @Test
    fun `right wraps from the last hero like desktop`() {
        assertEquals(0, bigPictureHeroIndexAfterStep(currentIndex = 4, itemCount = 5, step = 1))
    }

    @Test
    fun `does not cycle when there is only one hero`() {
        assertNull(bigPictureHeroIndexAfterStep(currentIndex = 0, itemCount = 1, step = 1))
    }
}
