package com.nuvio.tv.ui.screens.cast

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.R
import com.nuvio.tv.core.poster.withCustomPosterUrls
import com.nuvio.tv.core.tmdb.TmdbMetadataService
import com.nuvio.tv.core.tmdb.AnimeCastRepository
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

@HiltViewModel
class CastDetailViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tmdbMetadataService: TmdbMetadataService,
    private val animeCastRepository: AnimeCastRepository,
    private val tmdbSettingsDataStore: TmdbSettingsDataStore,
    private val watchProgressRepository: com.nuvio.tv.domain.repository.WatchProgressRepository,
    private val watchedSeriesStateHolder: com.nuvio.tv.data.local.WatchedSeriesStateHolder,
    private val layoutPreferenceDataStore: com.nuvio.tv.data.local.LayoutPreferenceDataStore,
    val posterOptions: com.nuvio.tv.ui.components.posteroptions.PosterOptionsController,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val personId: Int = savedStateHandle.get<String>("personId")?.toIntOrNull() ?: 0
    val personName: String = (savedStateHandle.get<String>("personName") ?: "").let { raw ->
        runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
    }
    private val preferCrew: Boolean = savedStateHandle.get<Boolean>("preferCrew") ?: false
    private val originPortrait = savedStateHandle.get<String>("rolePhoto")?.takeIf { it.startsWith("https://") }
        ?.let { photo -> savedStateHandle.get<String>("roleName")?.let { CastPortrait(it, photo) } }
    private val _gallery = MutableStateFlow<List<CastPortrait>>(emptyList())
    internal val gallery: StateFlow<List<CastPortrait>> = _gallery.asStateFlow()

    private val _uiState = MutableStateFlow<CastDetailUiState>(CastDetailUiState.Loading)
    val uiState: StateFlow<CastDetailUiState> = _uiState.asStateFlow()

    private val _watchedMovieIds = MutableStateFlow<Set<String>>(emptySet())
    val watchedMovieIds: StateFlow<Set<String>> = _watchedMovieIds.asStateFlow()
    val watchedSeriesIds: StateFlow<Set<String>> = watchedSeriesStateHolder.fullyWatchedSeriesIds

    init {
        posterOptions.bind(viewModelScope)
        loadPersonDetail()
        observeWatchedStatus()
    }

    private fun observeWatchedStatus() {
        viewModelScope.launch {
            watchProgressRepository.observeWatchedMovieIds()
                .collect { ids -> _watchedMovieIds.value = ids }
        }
    }

    fun retry() {
        _uiState.value = CastDetailUiState.Loading
        loadPersonDetail()
    }

    private fun loadPersonDetail() {
        viewModelScope.launch {
            try {
                val language = tmdbSettingsDataStore.settings.first().language
                val resolvedId = personId.takeIf { it > 0 }
                    ?: tmdbMetadataService.findPersonId(personName, language)
                val detail = resolvedId?.let { tmdbMetadataService.fetchPersonDetail(it, preferCrew, language) }
                    ?: originPortrait?.let {
                        com.nuvio.tv.domain.model.PersonDetail(
                            0, personName, null, null, null, null, null, null, emptyList(), emptyList()
                        )
                    }
                if (detail != null) {
                    val pattern = layoutPreferenceDataStore.customPosterUrlPattern.first()
                    val enabledScreens = layoutPreferenceDataStore.customPosterEnabledScreens.first()
                    val effectivePattern = com.nuvio.tv.core.poster.patternForScreen(pattern, com.nuvio.tv.core.poster.CustomPosterScreen.ACTORS, enabledScreens)
                    val overlaidDetail = if (effectivePattern.isNotBlank()) {
                        detail.copy(
                            movieCredits = detail.movieCredits.withCustomPosterUrls(effectivePattern),
                            tvCredits = detail.tvCredits.withCustomPosterUrls(effectivePattern)
                        )
                    } else detail
                    _uiState.value = CastDetailUiState.Success(overlaidDetail)
                    loadGallery(detail)
                } else {
                    _uiState.value = CastDetailUiState.Error(
                        context.getString(R.string.cast_error_load_details_for, personName)
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.value = CastDetailUiState.Error(
                    e.message ?: context.getString(R.string.error_unknown)
                )
            }
        }
    }

    private fun loadGallery(person: com.nuvio.tv.domain.model.PersonDetail) {
        viewModelScope.launch {
            val roles = if (preferCrew) emptyList() else try {
                animeCastRepository.loadVoiceRolePhotos(person.name).map { CastPortrait(it.name, it.imageUrl) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            val primary = CastPortrait(person.name, person.profilePhoto)
            val rolePhotos = (listOfNotNull(originPortrait) + roles)
                .distinctBy { it.label.trim().lowercase() }
                .take(2)
            val otherPhotos = if (rolePhotos.size == 2 || person.tmdbId <= 0) emptyList() else try {
                tmdbMetadataService.fetchPersonPhotos(person.tmdbId)
                    .filterNot { it == person.profilePhoto }
                    .map { CastPortrait(person.name, it) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            val alternatives = (rolePhotos + otherPhotos).take(2)
            _gallery.value = listOfNotNull(alternatives.getOrNull(0), primary, alternatives.getOrNull(1))
        }
    }
}

internal data class CastPortrait(val label: String, val imageUrl: String?)
