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
            setOf(CustomPosterScreen.HOME, CustomPosterScreen.LIBRARY),
            CustomPosterScreen.fromStorageValue("home,search,library,tv_recommendations")
        )
    }

    @Test
    fun onlySupportedSurfacesCanUseCustomPosters() {
        val pattern = "https://posters.example/{tmdb_id}"
        val expected = setOf(
            CustomPosterScreen.HOME,
            CustomPosterScreen.CONTINUE_WATCHING,
            CustomPosterScreen.MORE_LIKE_THIS,
            CustomPosterScreen.ACTORS,
            CustomPosterScreen.PRODUCTIONS,
            CustomPosterScreen.PLATFORMS,
            CustomPosterScreen.LIBRARY
        )

        assertEquals(expected, CustomPosterScreen.DEFAULT)
        expected.forEach { screen ->
            assertEquals(pattern, patternForScreen(pattern, screen, CustomPosterScreen.ALL))
        }
        setOf(
            CustomPosterScreen.SEARCH,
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
        setOf(
            CustomPosterScreen.ACTORS,
            CustomPosterScreen.PRODUCTIONS,
            CustomPosterScreen.LIBRARY
        ).forEach { screen ->
            assertEquals(
                SharedSpatialPosters.MORE_LIKE_THIS_POSTER_PATTERN,
                patternForScreen(SharedSpatialPosters.DEFAULT_POSTER_PATTERN, screen, screens)
            )
        }
        assertEquals(
            "https://custom.example/{tmdb_id}",
            patternForScreen("https://custom.example/{tmdb_id}", CustomPosterScreen.MORE_LIKE_THIS, screens)
        )
    }

    @Test
    fun topRowsOnHomeAndPlatformsHideSpatialPostersBadges() {
        val screens = CustomPosterScreen.SPATIAL_POSTER_SCREENS
        val expected = SharedSpatialPosters.TOP_ROW_POSTER_PATTERN

        assertEquals(expected, patternForScreen(
            SharedSpatialPosters.DEFAULT_POSTER_PATTERN,
            CustomPosterScreen.HOME,
            screens,
            topRankedRow = true
        ))
        assertEquals(expected, patternForScreen(
            SharedSpatialPosters.DEFAULT_POSTER_PATTERN,
            CustomPosterScreen.PLATFORMS,
            screens,
            topRankedRow = true
        ))
        assertEquals(
            SharedSpatialPosters.DEFAULT_POSTER_PATTERN,
            patternForScreen(SharedSpatialPosters.DEFAULT_POSTER_PATTERN, CustomPosterScreen.HOME, screens)
        )
        assertEquals(
            "https://custom.example/{tmdb_id}",
            patternForScreen("https://custom.example/{tmdb_id}", CustomPosterScreen.HOME, screens, topRankedRow = true)
        )
    }

    @Test
    fun animeHomeCatalogUsesOriginalArtWithSharedSpatialPosters() {
        val screens = CustomPosterScreen.DEFAULT
        assertEquals(
            "",
            patternForScreen(
                SharedSpatialPosters.DEFAULT_POSTER_PATTERN, CustomPosterScreen.HOME, screens,
                catalogType = "series", catalogSource = "AniList Top"
            )
        )
        assertEquals(
            "",
            patternForScreen(SharedSpatialPosters.DEFAULT_POSTER_PATTERN, CustomPosterScreen.HOME, screens, catalogType = "anime")
        )
        val customPattern = "https://posters.example/{mal_id}"
        assertEquals(
            customPattern,
            patternForScreen(customPattern, CustomPosterScreen.HOME, screens, catalogType = "anime")
        )
    }

    @Test
    fun newSupportedSurfacesHavePersistedScreenKeys() {
        assertTrue(CustomPosterScreen.PLATFORMS in CustomPosterScreen.ALL)
        assertTrue(CustomPosterScreen.MORE_LIKE_THIS in CustomPosterScreen.ALL)
        assertEquals(
            setOf(
                CustomPosterScreen.PLATFORMS,
                CustomPosterScreen.MORE_LIKE_THIS,
                CustomPosterScreen.ACTORS,
                CustomPosterScreen.PRODUCTIONS,
                CustomPosterScreen.LIBRARY
            ),
            CustomPosterScreen.fromStorageValue("platforms,more_like_this,actors,productions,library")
        )
    }
}
