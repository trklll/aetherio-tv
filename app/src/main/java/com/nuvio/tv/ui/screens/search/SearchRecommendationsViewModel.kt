package com.nuvio.tv.ui.screens.search

import androidx.lifecycle.ViewModel
import com.nuvio.tv.core.profile.KidsContentGate
import com.nuvio.tv.core.profile.ProfileManager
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
    private val tmdbSettingsDataStore: TmdbSettingsDataStore,
    private val profileManager: ProfileManager,
    private val kidsContentGate: KidsContentGate
) : ViewModel() {
    internal var openedPath = emptyList<MetaPreview>()

    internal suspend fun relatedTo(title: MetaPreview): List<MetaPreview> {
        val profileId = profileManager.activeProfileId.value
        val profile = profileManager.profiles.first { profiles ->
            profileManager.activeProfileId.value != profileId || profiles.any { it.id == profileId }
        }.firstOrNull { it.id == profileId } ?: return emptyList()
        if (profileManager.activeProfileId.value != profileId) return emptyList()
        val type = if (title.isSearchSeries()) ContentType.SERIES else ContentType.MOVIE
        val tmdbId = tmdbService.ensureTmdbId(title.id, title.apiType, fallbackImdbId = title.imdbId)
            ?: return emptyList()
        val language = tmdbSettingsDataStore.settings.first().language
        val recommendations = tmdbMetadataService.fetchMoreLikeThis(tmdbId, type, language)
            .filterNot { it.id == title.id || (title.imdbId != null && it.imdbId == title.imdbId) }
        val filtered = if (profile.isKids) {
            kidsContentGate.filterPreviews(recommendations, language)
        } else {
            recommendations
        }
        return filtered.takeIf {
            val currentProfile = profileManager.profiles.value.firstOrNull { it.id == profileId }
            profileManager.activeProfileId.value == profileId &&
                currentProfile != null && currentProfile.isKids == profile.isKids &&
                tmdbSettingsDataStore.settings.value.language == language
        }.orEmpty()
    }
}
