package com.nuvio.tv.ui.screens.search

import androidx.lifecycle.ViewModel
import com.nuvio.tv.core.tmdb.TmdbMetadataService
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@HiltViewModel
class SearchRecommendationsViewModel @Inject constructor(
    private val tmdbService: TmdbService,
    private val tmdbMetadataService: TmdbMetadataService,
    private val tmdbSettingsDataStore: TmdbSettingsDataStore
) : ViewModel() {
    internal var openedPath = emptyList<MetaPreview>()

    internal suspend fun relatedTo(title: MetaPreview): List<MetaPreview> {
        val type = if (title.isSearchSeries()) ContentType.SERIES else ContentType.MOVIE
        val tmdbId = tmdbService.ensureTmdbId(title.id, title.apiType, fallbackImdbId = title.imdbId)
            ?: return emptyList()
        val language = tmdbSettingsDataStore.settings.first().language
        return tmdbMetadataService.fetchMoreLikeThis(tmdbId, type, language)
            .filterNot { it.id == title.id || (title.imdbId != null && it.imdbId == title.imdbId) }
    }
}
