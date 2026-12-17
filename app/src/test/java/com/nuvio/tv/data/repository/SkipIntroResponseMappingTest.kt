package com.nuvio.tv.data.repository

import com.nuvio.tv.data.remote.api.IntroDbSegment
import com.nuvio.tv.data.remote.api.IntroDbSegmentsResponse
import com.nuvio.tv.data.remote.api.TheIntroDbMediaResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class SkipIntroResponseMappingTest {
    @Test
    fun `maps v2 credits with an unknown end to the end of playback`() {
        val credits = TheIntroDbMediaResponse(
            credits = listOf(IntroDbSegment(startMs = 2_828_449L))
        ).toCreditsInterval(movie = false)

        assertEquals(SkipInterval(2828.449, Double.MAX_VALUE, "outro", "theintrodb"), credits)
    }

    @Test
    fun `maps proxy segments array into intro recap and outro`() {
        val intervals = IntroDbSegmentsResponse(
            segments = listOf(
                mapOf("type" to "intro", "start_time" to 10.0, "end_time" to 75.0),
                mapOf("type" to "recap", "start_sec" to 80.0, "end_sec" to 100.0),
                mapOf("segment_type" to "outro", "start_ms" to 1_200_000, "end_ms" to 1_260_000)
            )
        ).toSkipIntervals(movie = false)

        assertEquals(listOf("intro", "recap", "outro"), intervals.map { it.type })
        assertEquals(listOf(10.0, 80.0, 1200.0), intervals.map { it.startTime })
        assertEquals(listOf(75.0, 100.0, 1260.0), intervals.map { it.endTime })
        assertEquals(listOf("introdb", "introdb", "introdb"), intervals.map { it.provider })
    }

    @Test
    fun `clips movie credits before the post credits scene`() {
        val intervals = IntroDbSegmentsResponse(
            segment = mapOf("kind" to "credits", "startTime" to 90.0, "endTime" to 130.0),
            postCredits = IntroDbSegment(startSec = 120.0, endSec = 125.0)
        ).toSkipIntervals(movie = true)

        assertEquals(listOf("movie-credits", "post-credits"), intervals.map { it.type })
        assertEquals(90.0, intervals[0].startTime, 0.0)
        assertEquals(120.0, intervals[0].endTime, 0.0)
        assertEquals(120.0, intervals[1].startTime, 0.0)
        assertEquals(125.0, intervals[1].endTime, 0.0)
    }
}
