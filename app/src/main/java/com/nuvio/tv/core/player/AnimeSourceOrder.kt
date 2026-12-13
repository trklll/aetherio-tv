package com.nuvio.tv.core.player

import com.nuvio.tv.domain.model.AddonStreams
import com.nuvio.tv.domain.model.Stream
import java.text.Normalizer
import java.util.Locale

internal object AnimeSourceOrder {
    private val genreSeparators = Regex("[•,;|]")
    private val combiningMarks = Regex("\\p{Mn}+")
    // Keep this in sync with Aetherio PC's animeSourcePriority ladder.
    private val sourceOrder = listOf(
        "animeav1", "animes", "animeflv", "gojowtf", "animekai", "torrentio", "nyaasi", "seadex",
        "animetosho", "thepiratebay", "animesaturn", "animesaturnmirror", "animeunity",
        "animeunitymirror", "animeworld"
    )
    private val animeProviderPrefixes = setOf(
        "anime", "animeav1", "anilist", "anidb", "henaojara", "kitsu", "latanime", "mal", "tioanime"
    )
    private val explicitAnimeGenres = setOf(
        "anime", "japanese animation", "animacion japonesa"
    )

    /** Mirrors PC's anime checks and also recognizes localized TMDB Animation + original Japanese. */
    fun isAnimeContent(
        contentType: String,
        videoId: String,
        contentId: String?,
        genres: String?,
        contentLanguage: String?
    ): Boolean {
        if (contentType.trim().equals("anime", ignoreCase = true)) return true
        if (listOfNotNull(videoId, contentId).any(::hasAnimeProviderPrefix)) return true

        val genreNames = genres.orEmpty()
            .split(genreSeparators)
            .map(::normalize)
            .filter(String::isNotBlank)
        if (genreNames.any { it in explicitAnimeGenres }) return true

        val isJapanese = normalize(contentLanguage.orEmpty()).let { language ->
            language == "ja" || language == "jpn" || language == "japanese" || language.startsWith("ja-")
        }
        return isJapanese && genreNames.any { it == "animation" || it == "animacion" }
    }

    fun sourcePriority(group: AddonStreams): Int {
        val providerPriorities = group.streams
            .map(::sourcePriority)
        return minOf(sourcePriority(group.addonName), providerPriorities.minOrNull() ?: sourceOrder.size)
    }

    fun isKnownAnimeSource(group: AddonStreams): Boolean = sourcePriority(group) < sourceOrder.size

    fun sourcePriority(sourceName: String): Int {
        val token = normalize(sourceName).filter(Char::isLetterOrDigit)
        val exactIndex = sourceOrder.indexOf(token)
        if (exactIndex >= 0) return exactIndex
        return sourceOrder.indexOfFirst { source -> source != "animes" && token.contains(source) }
            .takeIf { it >= 0 }
            ?: sourceOrder.size
    }

    fun orderStreams(streams: List<Stream>, fallbackSourceName: String): List<Stream> =
        streams.withIndex()
            .sortedBy { indexedStream ->
                minOf(sourcePriority(indexedStream.value), sourcePriority(fallbackSourceName))
            }
            .map { it.value }

    private fun hasAnimeProviderPrefix(id: String): Boolean {
        val prefix = id.substringBefore(':').trim().lowercase(Locale.ROOT)
        return ':' in id && prefix in animeProviderPrefixes
    }

    private fun sourcePriority(stream: Stream): Int = listOfNotNull(
        stream.pluginSourceName,
        stream.name,
        stream.title,
        stream.description,
        stream.behaviorHints?.filename
    ).minOfOrNull(::sourcePriority) ?: sourceOrder.size

    private fun normalize(value: String): String = Normalizer
        .normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(combiningMarks, "")
}
