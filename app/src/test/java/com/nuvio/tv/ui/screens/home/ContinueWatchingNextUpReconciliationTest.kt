package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.ContinueWatchingSortMode
import com.nuvio.tv.domain.model.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinueWatchingNextUpReconciliationTest {
    @Test
    fun `the same episode from two providers appears once`() {
        val original = nextUp("tmdb:10", season = 1, episode = 12, seedSeason = 1, seedEpisode = 11)
        val scheduled = original.copy(info = original.info.copy(name = "Anime", backdrop = "https://example.com/anime.jpg"))
        val duplicate = scheduled.copy(info = scheduled.info.copy(contentId = "kitsu:20"))
        val unrelated = scheduled.copy(info = scheduled.info.copy(contentId = "tmdb:30", backdrop = "https://example.com/other.jpg"))

        val (main, _) = splitUpcomingItems(listOf(scheduled, duplicate, unrelated), ContinueWatchingSortMode.DEFAULT)

        assertEquals(listOf(scheduled, unrelated), main)
    }

    @Test
    fun `local completion advances next up before Trakt updates its episode`() {
        val previous = inProgress("series").progress
            .copy(source = WatchProgress.SOURCE_TRAKT_SHOW_PROGRESS, position = 100L)
        val justFinished = previous.copy(
            episode = 2,
            lastWatched = previous.lastWatched + 1,
            source = WatchProgress.SOURCE_LOCAL
        )

        assertEquals(justFinished, choosePreferredNextUpSeed(listOf(previous, justFinished)))
        assertEquals(justFinished, choosePreferredNextUpSeed(listOf(previous, justFinished), false))
    }

    @Test
    fun `dismissed playback stays hidden when a next up refresh arrives`() {
        val removed = inProgress("movie")
        val unrelated = inProgress("another")

        assertEquals(
            listOf(unrelated),
            reconcileConclusiveNextUpItems(
                currentItems = listOf(removed, unrelated),
                resolvedItems = emptyList(),
                conclusivelyProcessedContentIds = emptySet(),
                dismissedNextUpKeys = setOf("movie")
            )
        )
    }

    @Test
    fun `transient resolution failure retains the existing next up`() {
        val existing = nextUp("series", season = 1, episode = 2, seedSeason = 1, seedEpisode = 1)

        val result = reconcileConclusiveNextUpItems(
            currentItems = listOf(existing),
            resolvedItems = emptyList(),
            conclusivelyProcessedContentIds = emptySet(),
            dismissedNextUpKeys = emptySet()
        )

        assertEquals(listOf(existing), result)
    }

    @Test
    fun `conclusive completion removes stale next up and preserves unrelated items`() {
        val stale = nextUp("completed", season = 3, episode = 2, seedSeason = 3, seedEpisode = 1)
        val unrelated = nextUp("watching", season = 2, episode = 4, seedSeason = 2, seedEpisode = 3)
        val inProgress = inProgress("movie")

        val result = reconcileConclusiveNextUpItems(
            currentItems = listOf(stale, unrelated, inProgress),
            resolvedItems = emptyList(),
            conclusivelyProcessedContentIds = setOf("completed"),
            dismissedNextUpKeys = emptySet()
        )

        assertFalse(result.contains(stale))
        assertTrue(result.contains(unrelated))
        assertTrue(result.contains(inProgress))
    }

    @Test
    fun `conclusive resolution replaces stale episode for the same series`() {
        val stale = nextUp("series", season = 1, episode = 2, seedSeason = 1, seedEpisode = 1)
        val resolved = nextUp("series", season = 5, episode = 17, seedSeason = 5, seedEpisode = 16)

        val result = reconcileConclusiveNextUpItems(
            currentItems = listOf(stale),
            resolvedItems = listOf(resolved),
            conclusivelyProcessedContentIds = setOf("series"),
            dismissedNextUpKeys = emptySet()
        )

        assertEquals(listOf(resolved), result)
    }

    @Test
    fun `in progress episode continues to suppress resolved next up`() {
        val inProgress = inProgress("series")
        val resolved = nextUp("series", season = 2, episode = 4, seedSeason = 2, seedEpisode = 3)

        val result = reconcileConclusiveNextUpItems(
            currentItems = listOf(inProgress),
            resolvedItems = listOf(resolved),
            conclusivelyProcessedContentIds = setOf("series"),
            dismissedNextUpKeys = emptySet()
        )

        assertEquals(listOf(inProgress), result)
    }

    @Test
    fun `dismissed resolved next up removes the existing card without adding another`() {
        val stale = nextUp("series", season = 1, episode = 2, seedSeason = 1, seedEpisode = 1)
        val resolved = nextUp("series", season = 1, episode = 3, seedSeason = 1, seedEpisode = 2)

        val result = reconcileConclusiveNextUpItems(
            currentItems = listOf(stale),
            resolvedItems = listOf(resolved),
            conclusivelyProcessedContentIds = setOf("series"),
            dismissedNextUpKeys = setOf(nextUpDismissKey("series", 1, 3))
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun `late enrichment does not resurrect a removed stale card`() {
        val stale = nextUp("series", season = 1, episode = 2, seedSeason = 1, seedEpisode = 1)
        val enrichedStale = stale.copy(info = stale.info.copy(name = "Enriched stale"))
        val unrelated = nextUp("other", season = 1, episode = 3, seedSeason = 1, seedEpisode = 2)

        val result = mergeConcurrentContinueWatchingEnrichment(
            currentItems = listOf(unrelated),
            originalItems = listOf(stale),
            enrichedItems = listOf(enrichedStale)
        )

        assertEquals(listOf(unrelated), result)
    }

    @Test
    fun `late enrichment preserves a newer replacement for the same series`() {
        val stale = nextUp("series", season = 1, episode = 2, seedSeason = 1, seedEpisode = 1)
        val enrichedStale = stale.copy(info = stale.info.copy(name = "Enriched stale"))
        val replacement = nextUp("series", season = 8, episode = 7, seedSeason = 8, seedEpisode = 6)

        val result = mergeConcurrentContinueWatchingEnrichment(
            currentItems = listOf(replacement),
            originalItems = listOf(stale),
            enrichedItems = listOf(enrichedStale)
        )

        assertEquals(listOf(replacement), result)
    }

    @Test
    fun `persisted snapshot excludes rejected items and broken thumbnails`() {
        val stale = nextUp("completed", season = 3, episode = 2, seedSeason = 3, seedEpisode = 1)
        val retained = nextUp(
            contentId = "watching",
            season = 2,
            episode = 4,
            seedSeason = 2,
            seedEpisode = 3,
            thumbnail = "broken"
        )
        val reconciled = reconcileConclusiveNextUpItems(
            currentItems = listOf(stale, retained, inProgress("movie")),
            resolvedItems = emptyList(),
            conclusivelyProcessedContentIds = setOf("completed"),
            dismissedNextUpKeys = emptySet()
        )

        val snapshot = reconciled.toCachedNextUpSnapshot(setOf("broken"))

        assertEquals(listOf("watching"), snapshot.map { item -> item.contentId })
        assertEquals(null, snapshot.single().thumbnail)
    }

    @Test
    fun `completed episode replaces its older resume`() {
        val resume = inProgress("series").progress
        val completed = resume.copy(position = resume.duration, lastWatched = resume.lastWatched + 1)

        assertFalse(shouldKeepContinueWatchingResume(resume, listOf(completed), nextUpFromFurthestEpisode = true))
        assertTrue(
            shouldKeepContinueWatchingResume(
                resume.copy(lastWatched = completed.lastWatched + 1),
                listOf(completed),
                nextUpFromFurthestEpisode = true
            )
        )
    }

    @Test
    fun `removing next up uses the displayed episode as its dismissal key`() {
        val item = nextUp("series", season = 2, episode = 1, seedSeason = 1, seedEpisode = 12)

        assertEquals(
            HomeEvent.OnRemoveContinueWatching("series", season = 2, episode = 1, isNextUp = true),
            item.removeFromContinueWatchingEvent()
        )
    }

    private fun nextUp(
        contentId: String,
        season: Int,
        episode: Int,
        seedSeason: Int,
        seedEpisode: Int,
        thumbnail: String? = null
    ) = ContinueWatchingItem.NextUp(
        NextUpInfo(
            contentId = contentId,
            contentType = "series",
            name = contentId,
            poster = null,
            backdrop = null,
            logo = null,
            videoId = "$contentId:$season:$episode",
            season = season,
            episode = episode,
            episodeTitle = null,
            thumbnail = thumbnail,
            lastWatched = 100L,
            sortTimestamp = 100L,
            seedSeason = seedSeason,
            seedEpisode = seedEpisode
        )
    )

    private fun inProgress(contentId: String) = ContinueWatchingItem.InProgress(
        WatchProgress(
            contentId = contentId,
            contentType = "series",
            name = contentId,
            poster = null,
            backdrop = null,
            logo = null,
            videoId = "$contentId:1:1",
            season = 1,
            episode = 1,
            episodeTitle = null,
            position = 40L,
            duration = 100L,
            lastWatched = 100L
        )
    )
}
