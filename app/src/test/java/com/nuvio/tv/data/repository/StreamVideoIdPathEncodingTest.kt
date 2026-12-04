package com.nuvio.tv.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamVideoIdPathEncodingTest {
    @Test
    fun `keeps episode separators literal in addon stream paths`() {
        assertEquals(
            "tt0903747:1:1",
            encodeStremioVideoIdPathSegment("tt0903747:1:1")
        )
    }
}
