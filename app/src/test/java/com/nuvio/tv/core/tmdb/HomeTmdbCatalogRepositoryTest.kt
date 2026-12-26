package com.nuvio.tv.core.tmdb

import com.nuvio.tv.core.poster.SharedSpatialPosters
import com.nuvio.tv.core.poster.withCustomPosterUrl
import com.nuvio.tv.data.remote.api.TmdbDiscoverResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTmdbCatalogRepositoryTest {
    @Test
    fun `starter rows include popular trending and all streaming providers`() {
        val rows = HomeTmdbCatalogRepository.STARTER_RAILS

        assertEquals(14, rows.size)
        assertEquals(
            listOf("tmdb.top_series", "tmdb.trending_movie", "tmdb.top_movie", "tmdb.trending_series"),
            rows.take(4).map { it.id }
        )
        assertEquals(10, rows.drop(4).count { it.id.contains("streaming_") })
        assertTrue(rows.all { it.excludeChinese })
    }

    @Test
    fun `curated rows preserve PC home order and decade coverage`() {
        val rows = HomeTmdbCatalogRepository.CURATED_RAILS

        assertEquals(18, rows.size)
        assertEquals(
            listOf(
                "tmdb.best_movie_90s",
                "tmdb.best_series_90s",
                "tmdb.best_movie_2000s",
                "tmdb.home.movie.horror",
                "tmdb.home.movie.family",
                "tmdb.best_series_2000s",
                "tmdb.home.series.comedy",
                "tmdb.home.series.drama",
                "tmdb.best_movie_2010s",
                "tmdb.home.movie.science_fiction_fantasy",
                "tmdb.home.movie.romance",
                "tmdb.best_series_2010s",
                "tmdb.home.series.documentary",
                "tmdb.home.series.action_adventure",
                "tmdb.best_movie_2020s",
                "tmdb.home.movie.classics_pre_1990",
                "tmdb.home.series.classics_pre_1990",
                "tmdb.best_series_2020s"
            ),
            rows.map { it.id }
        )
    }

    @Test
    fun `anime rows use TMDB discover fallbacks and anime media type`() {
        val rows = HomeTmdbCatalogRepository.ANIME_RAILS

        assertEquals(12, rows.size)
        assertTrue(rows.all { it.type == "anime" })
        assertEquals(listOf("jikan.top_movies"), rows.filter { it.itemType == "movie" }.map { it.id })
        assertTrue(rows.all { it.params.withGenres == "16" && it.params.withOriginalLanguage == "ja" })
        assertEquals("mal.airing_anime", rows.first().id)
        assertEquals("jikan.best_anime_2010s", rows.last().id)
    }

    @Test
    fun `anime posters use the TMDB movie or series namespace without changing navigation type`() {
        val rows = HomeTmdbCatalogRepository.ANIME_RAILS
        val seriesRow = rows.first()
        val movieRow = rows.single { it.id == "jikan.top_movies" }
        val pattern = SharedSpatialPosters.DEFAULT_POSTER_PATTERN
        val series = checkNotNull(TmdbDiscoverResult(13916, name = "Death Note", posterPath = "/original.jpg")
            .toTmdbPreview(seriesRow.itemType))
        val movie = checkNotNull(TmdbDiscoverResult(129, title = "Spirited Away").toTmdbPreview(movieRow.itemType))

        val seriesPoster = series.withCustomPosterUrl(pattern, seriesRow.tmdbPosterType)
        val moviePoster = movie.withCustomPosterUrl(pattern, movieRow.tmdbPosterType)

        assertTrue(seriesPoster.poster.orEmpty().contains("/api/poster/series/13916?"))
        assertTrue(moviePoster.poster.orEmpty().contains("/api/poster/movie/129?"))
        assertEquals("anime", seriesPoster.apiType)
        assertEquals(series.poster, seriesPoster.rawPosterUrl)
    }

    @Test
    fun `kids rows use Mexican certification and exclude unsuitable genres`() {
        val rows = HomeTmdbCatalogRepository.buildKidsRails { "Kids category $it" }

        assertEquals(15, rows.size)
        assertEquals(rows.size, rows.map { it.id }.distinct().size)
        assertTrue(rows.all { it.id.startsWith("kids.") })
        assertTrue(rows.all { it.params.region == "MX" && it.params.certificationCountry == "MX" })
        assertTrue(rows.all { it.params.certificationLte == "A" })
        assertTrue(rows.all { row ->
            row.params.withoutGenres.orEmpty().split(',').containsAll(listOf("18", "80", "99", "10763", "10767"))
        })
    }

    @Test
    fun `kids home requires a child oriented genre and rejects excluded genre combinations`() {
        assertTrue(isKidsHomeTitle(listOf(16, 35)))
        assertTrue(isKidsHomeTitle(listOf(10751, 12)))
        assertTrue(isKidsHomeTitle(listOf(10762)))
        assertFalse(isKidsHomeTitle(null))
        assertFalse(isKidsHomeTitle(listOf(35, 12)))
        for (genre in listOf(18, 80, 99, 10763, 10764, 10767)) {
            assertFalse(isKidsHomeTitle(listOf(10751, genre)))
        }
    }
}
