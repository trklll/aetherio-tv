package com.nuvio.tv.core.tmdb

import com.nuvio.tv.data.repository.MDBListRepository
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.TmdbSettings
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MetaPreviewEnricherTest {
    @Test
    fun `uses the shared TMDB enrichment for the hero logo and canonical media type`() = runTest {
        val tmdbService = mockk<TmdbService>(relaxed = true)
        val metadataService = mockk<TmdbMetadataService>()
        val mdbListRepository = mockk<MDBListRepository>(relaxed = true)
        val aggregate = mockk<TmdbEnrichment>(relaxed = true)
        val logoUrl = "https://image.tmdb.org/t/p/w500/title-logo.png"
        every { aggregate.logo } returns logoUrl
        coEvery { tmdbService.ensureTmdbId("tt1234567", "series", null) } returns "42"
        coEvery { metadataService.fetchEnrichment("42", ContentType.SERIES, "es-ES") } returns aggregate

        val result = MetaPreviewEnricher(tmdbService, metadataService, mdbListRepository)
            .enrich(listOf(preview(id = "tt1234567", type = ContentType.UNKNOWN, rawType = "anime")), TmdbSettings())

        assertEquals(logoUrl, result.single().logo)
        coVerify(exactly = 1) { metadataService.fetchEnrichment("42", ContentType.SERIES, "es-ES") }
        coVerify(exactly = 0) { metadataService.fetchLogo(any(), any(), any()) }
    }

    @Test
    fun `uses the addon IMDb id when resolving the same TMDB item as detail`() = runTest {
        val tmdbService = mockk<TmdbService>(relaxed = true)
        val metadataService = mockk<TmdbMetadataService>()
        val mdbListRepository = mockk<MDBListRepository>(relaxed = true)
        val aggregate = mockk<TmdbEnrichment>(relaxed = true)
        val logoUrl = "https://image.tmdb.org/t/p/w500/title-logo.png"
        every { aggregate.logo } returns logoUrl
        coEvery { tmdbService.ensureTmdbId("catalog:abc", "movie", "tt1234567") } returns "42"
        coEvery { metadataService.fetchEnrichment("42", ContentType.MOVIE, "es-ES") } returns aggregate

        val result = MetaPreviewEnricher(tmdbService, metadataService, mdbListRepository)
            .enrich(
                listOf(preview(id = "catalog:abc", imdbId = "tt1234567")),
                TmdbSettings()
            )

        assertEquals(logoUrl, result.single().logo)
        coVerify(exactly = 1) { tmdbService.ensureTmdbId("catalog:abc", "movie", "tt1234567") }
    }

    @Test
    fun `matches unresolved anime titles as TV before loading the shared enrichment`() = runTest {
        val tmdbService = mockk<TmdbService>(relaxed = true)
        val metadataService = mockk<TmdbMetadataService>()
        val mdbListRepository = mockk<MDBListRepository>(relaxed = true)
        val aggregate = mockk<TmdbEnrichment>(relaxed = true)
        val logoUrl = "https://image.tmdb.org/t/p/w500/anime-logo.png"
        every { aggregate.logo } returns logoUrl
        coEvery { tmdbService.ensureTmdbId("kitsu:abc", "series", null) } returns null
        coEvery { tmdbService.matchAnimeTitle("Anime Example", "series", "2024") } returns "77"
        coEvery { metadataService.fetchEnrichment("77", ContentType.SERIES, "es-ES") } returns aggregate

        val result = MetaPreviewEnricher(tmdbService, metadataService, mdbListRepository)
            .enrich(
                listOf(
                    preview(
                        id = "kitsu:abc",
                        type = ContentType.UNKNOWN,
                        rawType = "anime",
                        name = "Anime Example",
                        releaseInfo = "2024"
                    )
                ),
                TmdbSettings()
            )

        assertEquals(logoUrl, result.single().logo)
        coVerify(exactly = 1) { tmdbService.matchAnimeTitle("Anime Example", "series", "2024") }
    }

    @Test
    fun `keeps the catalog logo when shared TMDB enrichment has no logo`() = runTest {
        val tmdbService = mockk<TmdbService>(relaxed = true)
        val metadataService = mockk<TmdbMetadataService>()
        val mdbListRepository = mockk<MDBListRepository>(relaxed = true)
        val originalLogo = "https://catalog.example/title-logo.png"
        val aggregate = mockk<TmdbEnrichment>(relaxed = true)
        every { aggregate.logo } returns null
        coEvery { tmdbService.ensureTmdbId("tmdb:42", "movie", null) } returns "42"
        coEvery { metadataService.fetchEnrichment("42", ContentType.MOVIE, "es-ES") } returns aggregate

        val result = MetaPreviewEnricher(tmdbService, metadataService, mdbListRepository)
            .enrich(listOf(preview(logo = originalLogo)), TmdbSettings())

        assertEquals(originalLogo, result.single().logo)
        coVerify(exactly = 0) { metadataService.fetchLogo(any(), any(), any()) }
    }

    private fun preview(
        id: String = "tmdb:42",
        type: ContentType = ContentType.MOVIE,
        rawType: String = "movie",
        imdbId: String? = null,
        logo: String? = null,
        name: String = "Example",
        releaseInfo: String? = null
    ) = MetaPreview(
        id = id,
        type = type,
        rawType = rawType,
        name = name,
        poster = null,
        posterShape = PosterShape.POSTER,
        background = null,
        logo = logo,
        description = null,
        releaseInfo = releaseInfo,
        imdbRating = null,
        genres = emptyList(),
        imdbId = imdbId
    )
}
