package com.nuvio.tv.ui.screens.cast

import com.nuvio.tv.domain.model.MetaPreview
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class CastCreditShelf(
    val key: String,
    val title: Int,
    val credits: List<MetaPreview>,
    val emptyMessage: Int? = null
)

internal fun buildCastCreditShelves(
    movieCredits: List<MetaPreview>,
    tvCredits: List<MetaPreview>,
    movieTitle: Int,
    seriesTitle: Int,
    upcomingTitle: Int,
    upcomingEmptyMessage: Int,
    today: String = currentTmdbDate()
): List<CastCreditShelf> {
    val representativeShelves = listOf(
        CastCreditShelf("series", seriesTitle, tvCredits.forCastShelf()),
        CastCreditShelf("movies", movieTitle, movieCredits.forCastShelf())
    ).filter { it.credits.isNotEmpty() }
        .sortedWith(
            compareByDescending<CastCreditShelf> { it.credits.size }
                .thenBy { if (it.key == "series") 0 else 1 }
        )

    val upcomingCredits = (movieCredits + tvCredits).forUpcomingCastShelf(today)
    return representativeShelves + CastCreditShelf(
        key = "upcoming",
        title = upcomingTitle,
        credits = upcomingCredits,
        emptyMessage = upcomingEmptyMessage
    )
}

internal fun List<MetaPreview>.forUpcomingCastShelf(today: String): List<MetaPreview> =
    mapNotNull { credit ->
        val releaseDate = credit.released?.takeIf(::isValidTmdbDate)
            ?.takeIf { it > today }
            ?: return@mapNotNull null
        releaseDate to credit
    }
        .distinctBy { it.second.castCreditKey }
        .sortedBy { it.first }
        .map { it.second }

private fun List<MetaPreview>.forCastShelf(): List<MetaPreview> =
    distinctBy { it.castCreditKey }
        .sortedByDescending { it.releaseInfo?.trim()?.take(4)?.toIntOrNull() ?: 0 }

private val MetaPreview.castCreditKey: String
    get() = "$apiType:$id"

private fun currentTmdbDate(): String = tmdbDateFormat().format(Date())

private fun isValidTmdbDate(value: String): Boolean {
    if (!value.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) return false
    val parsed = runCatching { tmdbDateFormat().parse(value) }.getOrNull() ?: return false
    return tmdbDateFormat().format(parsed) == value
}

private fun tmdbDateFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    isLenient = false
}
