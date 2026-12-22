package com.nuvio.tv.ui.screens.detail

import android.text.format.DateFormat
import com.nuvio.tv.core.util.parseEpisodeReleaseLocalDate
import com.nuvio.tv.domain.model.Video
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatReleaseDate(isoDate: String): String {
    val locale = Locale.getDefault()
    val releaseDate = parseEpisodeReleaseLocalDate(isoDate) ?: return ""
    val pattern = DateFormat.getBestDateTimePattern(locale, "dMMMMy")
    return DateTimeFormatter.ofPattern(pattern, locale).format(releaseDate)
}

internal fun formatEpisodeCardDate(episode: Video, locale: Locale): String? {
    return formatDetailReleaseDate(episode.released, episode.tmdbAirDate, locale)
}

internal fun formatDetailReleaseDate(released: String?, fallback: String?, locale: Locale): String? {
    val date = parseEpisodeReleaseLocalDate(released)
        ?: parseEpisodeReleaseLocalDate(fallback)
        ?: return null
    val pattern = DateFormat.getBestDateTimePattern(locale, "dMMMy")
    return DateTimeFormatter.ofPattern(pattern, locale).format(date)
}
