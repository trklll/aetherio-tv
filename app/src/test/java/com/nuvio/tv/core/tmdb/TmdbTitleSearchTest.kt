package com.nuvio.tv.core.tmdb

import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.data.remote.api.TmdbDiscoverResponse
import com.nuvio.tv.data.remote.api.TmdbDiscoverResult
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response

class TmdbTitleSearchTest {
    @Test
    fun `normalizes accents and preserves localized catalogue identity`() = runTest {
        val api = mockk<TmdbApi>()
        val series = TmdbDiscoverResult(
            id = 91, mediaType = "tv", name = "La canción", originalName = "The Song"
        )
        val movie = TmdbDiscoverResult(
            id = 91, mediaType = "movie", title = "Canción para Roberto", popularity = 500.0
        )
        coEvery { api.searchMedia(any(), "La canción", "es-ES", false) } returns
            Response.success(TmdbDiscoverResponse(results = listOf(movie)))
        coEvery { api.searchMedia(any(), "la cancion", "es-ES", false) } returns
            Response.success(TmdbDiscoverResponse(results = listOf(
                series, movie, TmdbDiscoverResult(id = 99, mediaType = "person", name = "La Canción")
            )))

        val results = TmdbTitleSearch(api).search("La canción")

        assertEquals(listOf("series" to "tmdb:91", "movie" to "tmdb:91"), results.map { it.apiType to it.id })
        assertEquals("La canción", results.first().name)
    }
}
