package com.nuvio.tv.core.tracking

import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.WatchedItem

internal fun mergeProgressProjectionWithRetainedLocal(
    providerEntries: List<WatchProgress>,
    localEntries: List<WatchProgress>,
    retainsLocalProgress: (String) -> Boolean
): List<WatchProgress> {
    val providerKeys = providerEntries.mapTo(mutableSetOf(), WatchProgress::projectionKey)
    return buildList {
        addAll(providerEntries)
        localEntries.forEach { progress ->
            if (retainsLocalProgress(progress.contentId) && progress.projectionKey() !in providerKeys) {
                add(progress)
            }
        }
    }.sortedByDescending(WatchProgress::lastWatched)
}

private fun WatchProgress.projectionKey() = Triple(contentId, season, episode)

/** The active tracker can lag behind a playback that is already saved on this device. */
internal fun mergeContinueWatchingProgress(
    providerEntries: List<WatchProgress>,
    localEntries: List<WatchProgress>
): List<WatchProgress> {
    val latest = LinkedHashMap<Triple<String, Int?, Int?>, WatchProgress>()
    for (progress in providerEntries.asSequence() + localEntries.asSequence()) {
        val key = progress.projectionKey()
        val current = latest[key]
        if (current == null || progress.lastWatched > current.lastWatched ||
            (progress.lastWatched == current.lastWatched && progress.isCompleted() && !current.isCompleted())
        ) {
            latest[key] = if (progress.episodeThumbnail.isNullOrBlank() && !current?.episodeThumbnail.isNullOrBlank()) {
                progress.copy(episodeThumbnail = current?.episodeThumbnail)
            } else progress
        } else if (current.episodeThumbnail.isNullOrBlank() && !progress.episodeThumbnail.isNullOrBlank()) {
            latest[key] = current.copy(episodeThumbnail = progress.episodeThumbnail)
        }
    }
    return latest.values.sortedByDescending(WatchProgress::lastWatched)
}

internal fun mergeWatchedEpisodeProjection(
    providerEpisodes: Map<String, Set<Pair<Int, Int>>>,
    localItems: List<WatchedItem>,
    retainsLocalWatchedEpisode: (WatchedItem) -> Boolean
): Map<String, Set<Pair<Int, Int>>> {
    val merged = providerEpisodes.mapValuesTo(linkedMapOf()) { (_, episodes) -> episodes.toMutableSet() }
    localItems.forEach { item ->
        val season = item.season
        val episode = item.episode
        if (season != null && episode != null && retainsLocalWatchedEpisode(item)) {
            merged.getOrPut(item.contentId, ::linkedSetOf).add(season to episode)
        }
    }
    return merged
}
