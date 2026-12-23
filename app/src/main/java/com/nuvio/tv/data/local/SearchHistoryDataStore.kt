package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.core.tmdb.normalizeSearchTitle
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchHistoryDataStore @Inject constructor(
    private val factory: ProfileDataStoreFactory,
    private val profileManager: ProfileManager,
    moshi: Moshi
) {
    companion object {
        private const val FEATURE = "search_history"
        private const val DEFAULT_MAX_RECENT_SEARCHES = 8
    }

    private fun store(profileId: Int = profileManager.activeProfileId.value) =
        factory.get(profileId, FEATURE)

    private val gson = Gson()
    private val recentSearchesKey = stringPreferencesKey("recent_searches")

    private val recentTitlesKey = stringPreferencesKey("recent_titles")
    private val recentTitleAdapter = moshi.adapter<List<RecentSearchTitle>>(
        Types.newParameterizedType(List::class.java, RecentSearchTitle::class.java)
    )

    val recentTitles: Flow<List<MetaPreview>> = profileManager.activeProfileId.flatMapLatest { profileId ->
        store(profileId).data.map { prefs -> parseRecentTitles(prefs[recentTitlesKey]).map { it.toPreview() } }
    }

    suspend fun saveRecentTitle(item: MetaPreview) {
        val title = RecentSearchTitle(
            item.id, item.apiType, item.name, item.imdbId, item.poster, item.background,
            item.releaseInfo ?: item.released, item.genres.firstOrNull(), item.sourceAddonBaseUrl
        )
        store().edit { prefs ->
            val current = parseRecentTitles(prefs[recentTitlesKey])
            prefs[recentTitlesKey] = recentTitleAdapter.toJson(
                (listOf(title) + current).distinctBy { it.type to (it.imdbId ?: it.id) }.take(DEFAULT_MAX_RECENT_SEARCHES)
            )
        }
    }

    suspend fun removeRecentTitle(item: MetaPreview) {
        val identity = item.imdbId ?: item.id
        store().edit { prefs ->
            val remaining = parseRecentTitles(prefs[recentTitlesKey]).filterNot {
                it.type == item.apiType && (it.imdbId ?: it.id) == identity
            }
            prefs[recentTitlesKey] = recentTitleAdapter.toJson(remaining)
            val name = normalizeSearchTitle(item.name)
            if (name.isNotEmpty() && remaining.none { normalizeSearchTitle(it.name) == name }) {
                val queries = parseRecentSearches(prefs[recentSearchesKey])
                    .filterNot { normalizeSearchTitle(it) == name }
                prefs[recentSearchesKey] = gson.toJson(queries)
            }
        }
    }

    private fun parseRecentTitles(raw: String?): List<RecentSearchTitle> =
        raw?.let { runCatching { recentTitleAdapter.fromJson(it) }.getOrNull() }.orEmpty()

    val recentSearches: Flow<List<String>> = profileManager.activeProfileId.flatMapLatest { profileId ->
        factory.get(profileId, FEATURE).data.map { prefs ->
            parseRecentSearches(prefs[recentSearchesKey])
        }
    }

    suspend fun saveRecentSearch(query: String, maxItems: Int = DEFAULT_MAX_RECENT_SEARCHES) {
        val normalized = query.trim()
        if (normalized.isEmpty()) return

        val current = recentSearches.first()
        val updated = buildList {
            add(normalized)
            addAll(
                current.filterNot { existing ->
                    existing.equals(normalized, ignoreCase = true) ||
                        // Live search saves each query the user pauses on, and on a remote every
                        // prefix of a word is one of those. Collapse them into the query actually
                        // landed on instead of listing "f", "fr", "fri" alongside "frieren".
                        normalized.startsWith(existing, ignoreCase = true)
                }
            )
        }.take(maxItems.coerceAtLeast(1))

        store().edit { prefs ->
            prefs[recentSearchesKey] = gson.toJson(updated)
        }
    }

    suspend fun clearRecentSearches() {
        store().edit { prefs ->
            prefs.remove(recentSearchesKey)
            prefs.remove(recentTitlesKey)
        }
    }

    suspend fun removeRecentSearch(query: String) {
        val normalized = query.trim()
        if (normalized.isEmpty()) return

        store().edit { prefs ->
            val updated = parseRecentSearches(prefs[recentSearchesKey])
                .filterNot { it.equals(normalized, ignoreCase = true) }

            if (updated.isEmpty()) {
                prefs.remove(recentSearchesKey)
            } else {
                prefs[recentSearchesKey] = gson.toJson(updated)
            }
        }
    }

    private fun parseRecentSearches(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            val parsed = gson.fromJson<List<String>>(raw, type).orEmpty()
            normalizeRecentSearches(parsed)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun normalizeRecentSearches(items: List<String>): List<String> {
        val seen = linkedSetOf<String>()
        return items.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filter { value -> seen.add(value.lowercase()) }
            .toList()
    }
}

@JsonClass(generateAdapter = true)
internal data class RecentSearchTitle(
    val id: String,
    val type: String,
    val name: String,
    val imdbId: String?,
    val poster: String?,
    val backdrop: String?,
    val releaseInfo: String?,
    val genre: String?,
    val addonBaseUrl: String?
) {
    fun toPreview() = MetaPreview(
        id = id,
        type = ContentType.fromString(type),
        rawType = type,
        name = name,
        poster = poster,
        posterShape = PosterShape.POSTER,
        background = backdrop,
        logo = null,
        description = null,
        releaseInfo = releaseInfo,
        imdbRating = null,
        genres = listOfNotNull(genre),
        imdbId = imdbId,
        sourceAddonBaseUrl = addonBaseUrl
    )
}
