package com.nuvio.tv.ui.screens.cast

import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import org.junit.Assert.assertEquals
import org.junit.Test

class CastCreditShelfPolicyTest {
    @Test
    fun `upcoming credits require a confirmed future date and sort by nearest date`() {
        val credits = listOf(
            credit("later", ContentType.MOVIE, "2027-04-01"),
            credit("no-date", ContentType.MOVIE, null),
            credit("today", ContentType.SERIES, "2026-12-26"),
            credit("earlier", ContentType.SERIES, "2027-01-09"),
            credit("past", ContentType.MOVIE, "2026-12-25"),
            credit("invalid", ContentType.MOVIE, "2027-99-99")
        )

        val upcoming = credits.forUpcomingCastShelf("2026-12-26")

        assertEquals(listOf("earlier", "later"), upcoming.map { it.name })
    }

    @Test
    fun `filmography shelves put the larger category first and keep upcoming third`() {
        val shelves = buildCastCreditShelves(
            movieCredits = listOf(
                credit("movie-1", ContentType.MOVIE, "2020-01-01"),
                credit("movie-2", ContentType.MOVIE, "2021-01-01")
            ),
            tvCredits = listOf(credit("series-1", ContentType.SERIES, "2022-01-01")),
            movieTitle = 1,
            seriesTitle = 2,
            upcomingTitle = 3,
            upcomingEmptyMessage = 4,
            today = "2026-12-26"
        )

        assertEquals(listOf("movies", "series", "upcoming"), shelves.map { it.key })
    }

    private fun credit(id: String, type: ContentType, released: String?): MetaPreview = MetaPreview(
        id = "tmdb:$id",
        type = type,
        name = id,
        poster = "/$id.jpg",
        posterShape = PosterShape.POSTER,
        background = null,
        logo = null,
        description = null,
        releaseInfo = released?.take(4),
        imdbRating = null,
        genres = emptyList(),
        released = released
    )
}
