package com.nuvio.tv.ui.screens.library

import com.nuvio.tv.core.poster.CustomPosterUrlResolver
import com.nuvio.tv.core.poster.SharedSpatialPosters
import com.nuvio.tv.domain.model.LibraryEntry
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.WatchedItem
import java.text.Collator
import java.util.Locale

internal data class BigPictureLibraryItem(
    val id: String,
    val type: String,
    val title: String,
    val poster: String?,
    val addedAt: Long,
    val watched: Boolean,
    val genres: List<String> = emptyList(),
    val addonUrl: String? = null,
    val rating: Int? = null,
    val fallbackPoster: String? = null,
    val usesOriginalAnimeArtwork: Boolean = false
) {
    val key get() = "${libraryType(type)}:$id"
    val category get() = libraryType(type)
}

internal fun libraryType(type: String): String = when (val normalized = type.lowercase(Locale.ROOT)) {
    "tv", "show" -> "series"
    else -> normalized
}

internal fun buildBigPictureLibrary(
    saved: List<LibraryEntry>,
    progress: List<WatchProgress>,
    history: List<WatchedItem>,
    completeSeries: Set<String>
): List<BigPictureLibraryItem> {
    val items = linkedMapOf<String, BigPictureLibraryItem>()
    fun add(item: BigPictureLibraryItem) {
        val previous = items[item.key]
        items[item.key] = if (previous == null) item else item.copy(
            title = item.title.ifBlank { previous.title },
            poster = item.poster ?: previous.poster,
            addedAt = maxOf(item.addedAt, previous.addedAt),
            watched = item.watched || previous.watched,
            genres = item.genres.ifEmpty { previous.genres },
            addonUrl = item.addonUrl ?: previous.addonUrl,
            fallbackPoster = item.fallbackPoster ?: previous.fallbackPoster,
            usesOriginalAnimeArtwork = item.usesOriginalAnimeArtwork || previous.usesOriginalAnimeArtwork
        )
    }

    progress.asSequence().filter { it.isCompleted() }.sortedBy { it.lastWatched }.forEach { entry ->
        add(BigPictureLibraryItem(
            entry.contentId, entry.contentType, entry.name, entry.poster, entry.lastWatched,
            libraryType(entry.contentType) == "movie" || entry.contentId in completeSeries ||
                ((entry.season ?: 0) == 0 && (entry.episode ?: 0) == 0),
            addonUrl = entry.addonBaseUrl
        ))
    }
    history.sortedBy { it.watchedAt }.forEach { entry ->
        add(BigPictureLibraryItem(
            entry.contentId, entry.contentType, entry.title, entry.poster, entry.watchedAt,
            libraryType(entry.contentType) == "movie" || entry.contentId in completeSeries ||
                ((entry.season ?: 0) == 0 && (entry.episode ?: 0) == 0)
        ))
    }
    saved.forEach { entry ->
        add(BigPictureLibraryItem(
            entry.id, entry.type, entry.name, entry.poster, entry.listedAt,
            entry.id in completeSeries || entry.listKeys.any {
                it.substringAfterLast(':') in setOf("watched", "completed")
            },
            entry.genres, entry.addonBaseUrl,
            fallbackPoster = entry.rawPosterUrl,
            usesOriginalAnimeArtwork = SharedSpatialPosters.isAnimeSource(entry.mediaCategory) ||
                SharedSpatialPosters.isAnimeSource(entry.trackingProviderId)
        ))
    }
    return items.values.toList()
}

internal fun BigPictureLibraryItem.withCustomPosterUrl(pattern: String): BigPictureLibraryItem {
    val originalPoster = fallbackPoster ?: poster
    if (pattern.isBlank() || SharedSpatialPosters.ownsPattern(pattern) &&
        (usesOriginalAnimeArtwork || SharedSpatialPosters.isAnimeSource(addonUrl))
    ) {
        return if (fallbackPoster == null) this else copy(poster = originalPoster, fallbackPoster = null)
    }
    val resolvedPoster = CustomPosterUrlResolver.resolve(
        pattern = pattern,
        ids = CustomPosterUrlResolver.extractIds(id),
        type = libraryType(type)
    ) ?: return if (fallbackPoster == null) this else copy(poster = originalPoster, fallbackPoster = null)

    return copy(
        poster = resolvedPoster,
        fallbackPoster = originalPoster
    )
}

internal enum class BigPictureLibrarySort {
    RECENT, OLDEST, TITLE_ASC, TITLE_DESC, RATING
}

internal fun sortBigPictureLibrary(
    items: List<BigPictureLibraryItem>,
    sort: BigPictureLibrarySort,
    locale: Locale
): List<BigPictureLibraryItem> {
    val collator = Collator.getInstance(locale)
    val titles = Comparator<BigPictureLibraryItem> { a, b ->
        collator.compare(a.title.trim().replace(leadingArticle, ""), b.title.trim().replace(leadingArticle, ""))
    }
    val order = when (sort) {
        BigPictureLibrarySort.RECENT -> compareByDescending<BigPictureLibraryItem> { it.addedAt }.then(titles)
        BigPictureLibrarySort.OLDEST -> compareBy<BigPictureLibraryItem> { it.addedAt }.then(titles)
        BigPictureLibrarySort.TITLE_ASC -> titles
        BigPictureLibrarySort.TITLE_DESC -> titles.reversed()
        BigPictureLibrarySort.RATING -> compareByDescending<BigPictureLibraryItem> { it.rating ?: 0 }
            .thenByDescending { it.addedAt }.then(titles)
    }
    return items.sortedWith(order)
}

private val leadingArticle = Regex("^(the|an|a|el|la|los|las|un|una)\\s+", RegexOption.IGNORE_CASE)
