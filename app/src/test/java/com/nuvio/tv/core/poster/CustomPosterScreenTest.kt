package com.nuvio.tv.core.poster

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomPosterScreenTest {

    @Test
    fun unsetStorageDefaultsToRequestedSurfaces() {
        assertEquals(CustomPosterScreen.DEFAULT, CustomPosterScreen.fromStorageValue(null))
        assertNull(CustomPosterScreen.toStorageValue(CustomPosterScreen.DEFAULT))
    }

    @Test
    fun emptySetPersistsAsNoneAndReadsBackEmpty() {
        assertEquals(CustomPosterScreen.NONE_KEY, CustomPosterScreen.toStorageValue(emptySet()))
        assertTrue(CustomPosterScreen.fromStorageValue(CustomPosterScreen.NONE_KEY).isEmpty())
        // Legacy blank value written before the fix should also mean none enabled
        assertTrue(CustomPosterScreen.fromStorageValue("").isEmpty())
        assertTrue(CustomPosterScreen.fromStorageValue("   ").isEmpty())
    }

    @Test
    fun partialSelectionRoundTrips() {
        val screens = setOf(CustomPosterScreen.HOME, CustomPosterScreen.PLATFORMS)
        val stored = CustomPosterScreen.toStorageValue(screens)
        assertEquals("home,platforms", stored)
        assertEquals(screens, CustomPosterScreen.fromStorageValue(stored))
    }

    @Test
    fun excludedLegacyScreensAreRemovedFromStoredSelection() {
        assertEquals(
            setOf(CustomPosterScreen.HOME),
            CustomPosterScreen.fromStorageValue("home,search,library,tv_recommendations")
        )
    }

    @Test
    fun onlyHomeMoreLikeThisAndPlatformSurfacesCanUseCustomPosters() {
        val pattern = "https://posters.example/{tmdb_id}"
        val expected = setOf(
            CustomPosterScreen.HOME,
            CustomPosterScreen.CONTINUE_WATCHING,
            CustomPosterScreen.MORE_LIKE_THIS,
            CustomPosterScreen.PLATFORMS
        )

        assertEquals(expected, CustomPosterScreen.DEFAULT)
        expected.forEach { screen ->
            assertEquals(pattern, patternForScreen(pattern, screen, CustomPosterScreen.ALL))
        }
        setOf(
            CustomPosterScreen.SEARCH,
            CustomPosterScreen.LIBRARY,
            CustomPosterScreen.DETAILS,
            CustomPosterScreen.COLLECTIONS,
            CustomPosterScreen.TV_RECOMMENDATIONS,
            CustomPosterScreen.AMBIENT
        ).forEach { screen ->
            assertEquals("", patternForScreen(pattern, screen, CustomPosterScreen.ALL))
        }
    }

    @Test
    fun sharedSpatialPostersHideYearAndRatingAndMoreLikeThisHidesBadges() {
        val screens = CustomPosterScreen.SPATIAL_POSTER_SCREENS

        assertTrue(SharedSpatialPosters.DEFAULT_POSTER_PATTERN.contains("&by=0&br=0"))
        assertTrue(SharedSpatialPosters.MORE_LIKE_THIS_POSTER_PATTERN.contains("&badges=0&ranking=0"))
        assertEquals(
            SharedSpatialPosters.DEFAULT_POSTER_PATTERN,
            patternForScreen(SharedSpatialPosters.LEGACY_DEFAULT_POSTER_PATTERN, CustomPosterScreen.HOME, screens)
        )
        assertEquals(
            SharedSpatialPosters.DEFAULT_POSTER_PATTERN,
            patternForScreen(SharedSpatialPosters.DEFAULT_POSTER_PATTERN, CustomPosterScreen.PLATFORMS, screens)
        )
        assertEquals(
            SharedSpatialPosters.MORE_LIKE_THIS_POSTER_PATTERN,
            patternForScreen(SharedSpatialPosters.DEFAULT_POSTER_PATTERN, CustomPosterScreen.MORE_LIKE_THIS, screens)
        )
        assertEquals(
            "https://custom.example/{tmdb_id}",
            patternForScreen("https://custom.example/{tmdb_id}", CustomPosterScreen.MORE_LIKE_THIS, screens)
        )
    }

    @Test
    fun platformAndMoreLikeThisHavePersistedScreenKeys() {
        assertTrue(CustomPosterScreen.PLATFORMS in CustomPosterScreen.ALL)
        assertTrue(CustomPosterScreen.MORE_LIKE_THIS in CustomPosterScreen.ALL)
        assertEquals(
            setOf(CustomPosterScreen.PLATFORMS, CustomPosterScreen.MORE_LIKE_THIS),
            CustomPosterScreen.fromStorageValue("platforms,more_like_this")
        )
    }
}
