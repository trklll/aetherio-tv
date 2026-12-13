package com.nuvio.tv.ui.screens.search

import androidx.lifecycle.ViewModel
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.core.tmdb.normalizeSearchTitle
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.domain.model.AETHERIO_TMDB_LANGUAGE
import com.nuvio.tv.domain.model.MetaPreview
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

internal data class SearchPerson(
    val id: Int,
    val name: String,
    val department: String,
    val photo: String?
) {
    val preferCrew get() = department.isNotBlank() && department != "Acting"
}

internal data class PeopleResults(
    val people: List<SearchPerson> = emptyList(),
    val topMatch: SearchPerson? = null
)

@HiltViewModel
class BigPicturePeopleViewModel @Inject constructor(
    private val api: TmdbApi,
    private val tmdb: TmdbService
) : ViewModel() {
    internal suspend fun byName(query: String): PeopleResults {
        val tokens = normalizeSearchTitle(query).split(' ').filter(String::isNotBlank)
        if (tokens.isEmpty()) return PeopleResults()
        val matches = request {
            api.searchPeople(BuildConfig.TMDB_API_KEY, query, AETHERIO_TMDB_LANGUAGE)
                .body()?.results.orEmpty()
        }.orEmpty().filter {
            val candidate = normalizeSearchTitle(it.name).split(' ').filter(String::isNotBlank)
            tokens.all { token -> candidate.any { name -> nameTokenMatches(token, name) } }
        }
        val top = matches.firstOrNull { it.popularity >= 5 }
        return PeopleResults(
            people = matches.distinctBy { it.id }.take(12).map {
                person(it.id, it.name, it.department.orEmpty(), it.profilePath)
            },
            topMatch = top?.let { person(it.id, it.name, it.department.orEmpty(), it.profilePath) }
        )
    }

    internal suspend fun byCredits(titles: List<MetaPreview>): PeopleResults = coroutineScope {
        val people = titles.map { title ->
            async {
                request { credits(title) }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy(SearchPerson::id).take(12)
        PeopleResults(people)
    }

    private suspend fun credits(title: MetaPreview): List<SearchPerson> {
        val type = if (title.isSearchSeries()) "series" else "movie"
        val id = title.id.removePrefix("tmdb:").takeIf { title.id.startsWith("tmdb:") }?.toIntOrNull()
            ?: (title.imdbId ?: title.id).takeIf { it.startsWith("tt") }?.let { tmdb.imdbToTmdb(it, type) }
            ?: return emptyList()
        val credits = if (type == "series") {
            api.getTvCredits(id, BuildConfig.TMDB_API_KEY, AETHERIO_TMDB_LANGUAGE)
        } else {
            api.getMovieCredits(id, BuildConfig.TMDB_API_KEY, AETHERIO_TMDB_LANGUAGE)
        }.body() ?: return emptyList()

        val actors = credits.cast.orEmpty().mapNotNull {
            val personId = it.id ?: return@mapNotNull null
            val name = it.name ?: return@mapNotNull null
            person(personId, name, "Acting", it.profilePath)
        }.take(4)
        val directors = credits.crew.orEmpty().filter { it.job == "Director" }.mapNotNull {
            val personId = it.id ?: return@mapNotNull null
            val name = it.name ?: return@mapNotNull null
            person(personId, name, "Directing", it.profilePath)
        }.distinctBy(SearchPerson::id).take(2)
        return actors + directors
    }

    private suspend fun <T> request(block: suspend () -> T): T? = withTimeoutOrNull(4_000) {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun person(id: Int, name: String, department: String, path: String?) =
        SearchPerson(id, name, department, path?.let { "https://image.tmdb.org/t/p/w185$it" })
}

private fun nameTokenMatches(query: String, name: String): Boolean {
    if (query == name) return true
    val (shorter, longer) = if (query.length <= name.length) query to name else name to query
    if (shorter.length >= 3 && longer.startsWith(shorter)) return true
    if (longer.length < 6 || longer.length - shorter.length > 1) return false

    val mismatch = shorter.indices.firstOrNull { shorter[it] != longer[it] } ?: return true
    if (shorter.length < longer.length) {
        return shorter.regionMatches(mismatch, longer, mismatch + 1, shorter.length - mismatch)
    }
    if (shorter.regionMatches(mismatch + 1, longer, mismatch + 1, shorter.length - mismatch - 1)) {
        return true
    }
    return mismatch + 1 < shorter.length &&
        shorter[mismatch] == longer[mismatch + 1] && shorter[mismatch + 1] == longer[mismatch] &&
        shorter.regionMatches(mismatch + 2, longer, mismatch + 2, shorter.length - mismatch - 2)
}
