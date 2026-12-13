package com.nuvio.tv.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.data.local.DetailCustomizationStore
import com.nuvio.tv.data.local.WatchedSeriesStateHolder
import com.nuvio.tv.domain.repository.AddonRepository
import com.nuvio.tv.domain.repository.LibraryRepository
import com.nuvio.tv.domain.repository.WatchProgressRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val DISCOVER_BATCH = 24

internal data class LibraryDiscoverSelection(
    val catalog: LibraryDiscoverCatalog,
    val genre: String?
)

internal data class LibraryDiscoverState(
    val selection: LibraryDiscoverSelection? = null,
    val items: List<BigPictureLibraryItem> = emptyList(),
    val visibleCount: Int = DISCOVER_BATCH,
    val nextPage: Int? = null,
    val loading: Boolean = false,
    val failed: Boolean = false
) {
    val canShowMore get() = visibleCount < items.size || nextPage != null
}

@HiltViewModel
internal class BigPictureLibraryViewModel @Inject constructor(
    library: LibraryRepository,
    progress: WatchProgressRepository,
    watchedSeries: WatchedSeriesStateHolder,
    customization: DetailCustomizationStore,
    addons: AddonRepository,
    private val catalogs: BigPictureLibraryCatalogs
) : ViewModel() {
    val items = combine(
        library.libraryItems, progress.allProgress, progress.watchedItems,
        watchedSeries.fullyWatchedSeriesIds, customization.observeRatings()
    ) { saved, playback, history, completeSeries, ratings ->
        buildBigPictureLibrary(saved, playback, history, completeSeries).map { item ->
            item.copy(rating = ratings[customization.mediaKey(item.type, item.id)])
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val discoverCatalogs = addons.getInstalledAddons().map(catalogs::available)
        .stateIn(viewModelScope, SharingStarted.Eagerly, catalogs.available(emptyList()))

    private val _discover = MutableStateFlow(LibraryDiscoverState())
    val discover = _discover.asStateFlow()
    private var loadJob: Job? = null

    fun selectDiscover(selection: LibraryDiscoverSelection) {
        if (_discover.value.selection == selection) return
        loadJob?.cancel()
        val firstPage = if (selection.catalog.addon != null) 0 else 1
        load(LibraryDiscoverState(selection = selection, nextPage = firstPage), firstPage)
    }

    fun showMore() {
        val state = _discover.value
        if (state.loading) return
        if (state.visibleCount < state.items.size) {
            _discover.value = state.copy(visibleCount = state.visibleCount + DISCOVER_BATCH)
        } else {
            state.nextPage?.let { load(state, it) }
        }
    }

    private fun load(state: LibraryDiscoverState, page: Int) {
        val selection = checkNotNull(state.selection)
        _discover.value = state.copy(loading = true, failed = false)
        loadJob = viewModelScope.launch {
            try {
                val result = catalogs.load(selection.catalog, selection.genre, page)
                val items = (state.items + result.items).distinctBy(BigPictureLibraryItem::key)
                val advanced = if (state.items.isEmpty()) state.visibleCount else state.visibleCount + DISCOVER_BATCH
                _discover.value = state.copy(
                    items = items,
                    visibleCount = advanced,
                    nextPage = result.nextPage.takeIf { items.size > state.items.size }
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _discover.value = state.copy(failed = true)
            }
        }
    }
}