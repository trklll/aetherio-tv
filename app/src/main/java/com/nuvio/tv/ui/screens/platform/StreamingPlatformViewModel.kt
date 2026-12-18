package com.nuvio.tv.ui.screens.platform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.ui.components.posteroptions.PosterOptionsController
import com.nuvio.tv.R
import com.nuvio.tv.core.tmdb.PlatformCatalogPage
import com.nuvio.tv.core.tmdb.PlatformShelf
import com.nuvio.tv.core.tmdb.PlatformSaga
import com.nuvio.tv.core.tmdb.StreamingPlatformCatalog
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.StreamingPlatform
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class PlatformGenre(val label: Int, val movies: String?, val series: String?) {
    ALL(R.string.platform_genre_all, null, null),
    ACTION(R.string.platform_genre_action, "28|12", "10759"),
    ANIMATION(R.string.platform_genre_animation, "16", "16"),
    COMEDY(R.string.platform_genre_comedy, "35", "35"),
    CRIME(R.string.platform_genre_crime, "80", "80"),
    DOCUMENTARY(R.string.platform_genre_documentary, "99", "99"),
    DRAMA(R.string.platform_genre_drama, "18", "18"),
    FAMILY(R.string.platform_genre_family, "10751", "10751"),
    FANTASY(R.string.platform_genre_fantasy, "878|14", "10765"),
    HISTORY(R.string.platform_genre_history, "36", null),
    HORROR(R.string.platform_genre_horror, "27", null),
    KIDS(R.string.platform_genre_kids, null, "10762"),
    MUSIC(R.string.platform_genre_music, "10402", null),
    MYSTERY(R.string.platform_genre_mystery, "9648", "9648"),
    NEWS(R.string.platform_genre_news, null, "10763"),
    REALITY(R.string.platform_genre_reality, null, "10764"),
    ROMANCE(R.string.platform_genre_romance, "10749", null),
    SOAP(R.string.platform_genre_soap, null, "10766"),
    TALK(R.string.platform_genre_talk, null, "10767"),
    THRILLER(R.string.platform_genre_thriller, "53", null),
    TV_MOVIE(R.string.platform_genre_tv_movie, "10770", null),
    WAR(R.string.platform_genre_war, "10752", "10768"),
    WESTERN(R.string.platform_genre_western, "37", "37")
}

internal data class PlatformRows(
    val pages: Map<PlatformShelf, PlatformCatalogPage> = emptyMap(),
    val loading: Boolean = true,
    val failed: Boolean = false
)

@HiltViewModel
internal class StreamingPlatformViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val catalog: StreamingPlatformCatalog,
    val posterOptions: PosterOptionsController
) : ViewModel() {
    val platform = StreamingPlatform.entries.firstOrNull { it.id == savedState.get<String>("platformId") }
    val sagaId = savedState.get<Int>("sagaId")?.takeIf { it > 0 }
    private val _editorial = MutableStateFlow(PlatformRows())
    val editorial = _editorial.asStateFlow()
    private val _trending = MutableStateFlow(PlatformRows())
    val trending = _trending.asStateFlow()
    private val _genre = MutableStateFlow(PlatformGenre.ALL)
    val genre = _genre.asStateFlow()
    private val _sagas = MutableStateFlow<List<PlatformSaga>>(emptyList())
    val sagas = _sagas.asStateFlow()
    private val _saga = MutableStateFlow<PlatformSaga?>(null)
    val saga = _saga.asStateFlow()
    private var trendingJob: Job? = null
    private var editorialJob: Job? = null
    private val pendingPages = mutableSetOf<PlatformShelf>()

    init {
        posterOptions.bind(viewModelScope)
        reload()
        if (sagaId == null) selectGenre(PlatformGenre.ALL)
    }

    fun reload() {
        editorialJob?.cancel()
        val id = sagaId
        if (id != null) {
            editorialJob = viewModelScope.launch {
                _editorial.value = PlatformRows()
                _saga.value = try {
                    catalog.loadSaga(id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                _editorial.value = PlatformRows(loading = false, failed = _saga.value == null)
            }
            return
        }
        _sagas.value = emptyList()
        editorialJob = loadRows(
            _editorial,
            listOf(
                PlatformShelf.ANIME_TOP, PlatformShelf.POPULAR_MOVIES, PlatformShelf.POPULAR_SERIES,
                PlatformShelf.TOP_MOVIES, PlatformShelf.TOP_SERIES
            ),
            PlatformGenre.ALL
        )
    }

    fun selectGenre(value: PlatformGenre) {
        _genre.value = value
        trendingJob?.cancel()
        val shelves = buildList {
            if (platform != StreamingPlatform.CRUNCHYROLL && (value == PlatformGenre.ALL || value.movies != null)) {
                add(PlatformShelf.TRENDING_MOVIES)
            }
            if (value == PlatformGenre.ALL || value.series != null) add(PlatformShelf.TRENDING_SERIES)
        }
        trendingJob = loadRows(_trending, shelves, value)
    }

    private fun loadRows(
        state: MutableStateFlow<PlatformRows>,
        shelves: List<PlatformShelf>,
        genre: PlatformGenre
    ) = viewModelScope.launch {
        val selected = platform ?: return@launch
        state.value = PlatformRows()
        val results = shelves.map { shelf ->
            async {
                val genres = if (shelf.mediaType == "movie") genre.movies else genre.series
                shelf to try {
                    catalog.load(selected, shelf, genres)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
        }.awaitAll()
        val pages = results.mapNotNull { (key, page) -> page?.let { key to it } }.toMap()
        state.value = PlatformRows(pages, loading = false, failed = results.isNotEmpty() && pages.isEmpty())
        if (state === _editorial) {
            _sagas.value = catalog.loadSagas(
                pages[PlatformShelf.POPULAR_MOVIES]?.items.orEmpty() + pages[PlatformShelf.TOP_MOVIES]?.items.orEmpty()
            )
        }
    }

    fun loadMore(shelf: PlatformShelf, trending: Boolean) {
        val selected = platform ?: return
        val state = if (trending) _trending else _editorial
        val current = state.value.pages[shelf]?.takeIf { it.hasMore } ?: return
        if (!pendingPages.add(shelf)) return
        val genre = _genre.value
        val genres = when {
            !trending -> null
            shelf.mediaType == "movie" -> genre.movies
            else -> genre.series
        }
        viewModelScope.launch {
            try {
                val next = catalog.load(selected, shelf, genres, current.number + 1, current.region)
                val latest = state.value
                if (latest.pages[shelf] === current) {
                    val items = (current.items + next.items).distinctBy(MetaPreview::id)
                    state.value = latest.copy(pages = latest.pages + (shelf to next.copy(items = items)))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the current cards. Refocusing the end of the shelf can retry.
            } finally {
                pendingPages.remove(shelf)
            }
        }
    }
}
