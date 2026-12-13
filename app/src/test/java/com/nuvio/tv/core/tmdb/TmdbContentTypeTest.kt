package com.nuvio.tv.core.tmdb

import com.nuvio.tv.domain.model.ContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbContentTypeTest {
    @Test
    fun `anime route uses TMDB series metadata`() {
        assertEquals(ContentType.SERIES, tmdbContentTypeFromApiType("anime"))
    }

    @Test
    fun `standard TMDB media types remain supported`() {
        assertEquals(ContentType.MOVIE, tmdbContentTypeFromApiType("movie"))
        assertEquals(ContentType.SERIES, tmdbContentTypeFromApiType("series"))
        assertEquals(ContentType.SERIES, tmdbContentTypeFromApiType("tv"))
    }

    @Test
    fun `unknown addon types are not guessed as TMDB content`() {
        assertNull(tmdbContentTypeFromApiType("live"))
        assertNull(tmdbContentTypeFromApiType(" "))
        assertNull(tmdbContentTypeFromApiType(null))
    }
}
