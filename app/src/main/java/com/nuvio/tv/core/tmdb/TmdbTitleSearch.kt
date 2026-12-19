package com.nuvio.tv.core.tmdb

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.data.remote.api.TmdbDiscoverResult
import com.nuvio.tv.domain.model.AETHERIO_TMDB_LANGUAGE
import com.nuvio.tv.domain.model.MetaPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.text.Normalizer
import javax.inject.Inject

private val whitespace = Regex("\\s+")
private val accents = Regex("\\p{M}+")
private val nonTitleCharacters = Regex("[^\\p{L}\\p{N}]+")

internal fun normalizeSearchTitle(title: String): String =
    nonTitleCharacters.replace(
        accents.replace(Normalizer.normalize(title.lowercase().replace("&", " and "), Normalizer.Form.NFD), ""),
        " "
    ).trim()

internal fun rankTmdbTitles(query: String, candidates: List<TmdbDiscoverResult>): List<MetaPreview> {
    val normalizedQuery = normalizeSearchTitle(query)
    return candidates
        .asSequence()
        .mapNotNull { item ->
            val type = when (item.mediaType) {
                "movie" -> "movie"
                "tv" -> "series"
                else -> return@mapNotNull null
            }
            item.toTmdbPreview(type)?.let { it to item }
        }
        .distinctBy { (preview, _) -> preview.apiType to preview.id }
        .sortedWith(
            compareByDescending<Pair<MetaPreview, TmdbDiscoverResult>> { (preview, item) ->
                listOfNotNull(preview.name, item.originalTitle, item.originalName)
                    .maxOf { matchTier(normalizedQuery, normalizeSearchTitle(it)) }
            }.thenByDescending { (_, item) -> item.popularity ?: 0.0 }
                .thenByDescending { (_, item) -> item.voteCount ?: 0 }
        )
        .take(40)
        .map { (preview, _) -> preview }
        .toList()
}

private fun matchTier(query: String, title: String): Int = when {
    query.isBlank() -> 0
    title == query -> 4
    title.startsWith(query) -> 3
    title.contains(query) -> 2
    query.split(' ').all { it in title.split(' ') } -> 1
    else -> 0
}

class TmdbTitleSearch @Inject constructor(private val api: TmdbApi) {
    suspend fun search(query: String): List<MetaPreview> = searchPage(query, 1)?.titles.orEmpty()

    internal data class Page(val titles: List<MetaPreview>, val hasMore: Boolean)

    internal suspend fun searchPage(query: String, page: Int): Page? {
        val compact = whitespace.replace(query.trim(), " ")
        val queries = listOf(compact, normalizeSearchTitle(compact)).filter(String::isNotBlank).distinct()
        val candidates = mutableListOf<TmdbDiscoverResult>()
        var loaded = false
        var hasMore = false
        withTimeoutOrNull(4_000L) {
            for (variant in queries) {
                val result = try {
                    api.searchMedia(BuildConfig.TMDB_API_KEY, variant, AETHERIO_TMDB_LANGUAGE, page = page).body()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
                if (result != null) {
                    loaded = true
                    hasMore = hasMore || page < (result.totalPages ?: page)
                    candidates += result.results.orEmpty()
                }
            }
        }
        return if (loaded) Page(rankTmdbTitles(query, candidates), hasMore) else null
    }

    suspend fun discover(query: String): List<MetaPreview> = coroutineScope {
        tmdbDiscoverSearchFilters(query).map { (type, filters) ->
            async {
                withTimeoutOrNull(4_000L) {
                    try {
                        val apiType = if (type == "tv") "series" else type
                        api.discoverSearchMedia(type, BuildConfig.TMDB_API_KEY, filters).body()
                            ?.results.orEmpty().mapNotNull { it.toTmdbPreview(apiType) }.take(20)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        emptyList()
                    }
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.apiType to it.id }
    }
}
