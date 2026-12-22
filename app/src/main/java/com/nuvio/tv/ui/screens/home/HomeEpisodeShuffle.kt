package com.nuvio.tv.ui.screens.home

import androidx.lifecycle.viewModelScope
import com.nuvio.tv.data.local.EpisodeShuffleProfile
import com.nuvio.tv.domain.model.ContinueWatchingSortMode
import com.nuvio.tv.domain.model.EpisodeShuffle
import com.nuvio.tv.domain.model.ShuffleSurface
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal data class HomeShuffleRefresh(val visit: Long = System.nanoTime(), val metadata: Int = 0)
private data class KidsHomeDisplayProfile(
    val profileId: Int,
    val resolved: Boolean,
    val enabled: Boolean,
    val language: String
)

internal fun HomeViewModel.createShuffleHomeState(): StateFlow<HomeUiState> {
    val finished = finishedShuffleSeeds().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    viewModelScope.launch {
        finished.collectLatest { seeds -> seeds.forEach { resolveCwMeta(it) } }
    }
    return combine(
        _uiState,
        episodeShuffleStore.profiles,
        combine(watchProgressRepository.watchedItems, watchProgressRepository.allProgress) { watched, progress ->
            val keys = watched.mapNotNull { item ->
                item.season?.let { season -> item.episode?.let { item.contentId to (season to it) } }
            } + progress.filter { it.isCompleted() }.mapNotNull { item ->
                item.season?.let { season -> item.episode?.let { item.contentId to (season to it) } }
            }
            keys.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
        }.distinctUntilChanged(),
        combine(shuffleHomeRefresh, finished) { refresh, seeds -> refresh to seeds },
        combine(profileManager.activeProfileId, profileManager.profiles, tmdbSettingsDataStore.settings) { profileId, profiles, settings ->
            val profile = profiles.firstOrNull { it.id == profileId }
            KidsHomeDisplayProfile(
                profileId = profileId,
                resolved = profile != null,
                enabled = profile?.isKids != false,
                language = settings.language
            )
        }.distinctUntilChanged()
    ) { state, shuffleProfile, watched, refreshAndSeeds, displayProfile ->
        val (refresh, seeds) = refreshAndSeeds
        val cards = seeds.mapNotNull { seed -> cachedCwMeta(seed.contentType, seed.contentId)?.let(seed::toShuffleCard) }
        val safeState = if (!displayProfile.enabled) {
            state.copy(kidsProfileEnabled = false)
        } else {
            val safeCurrent = filterKidsContinueWatchingItems(
                state.continueWatchingItems,
                displayProfile.language
            )
            val safeUpcoming = filterKidsContinueWatchingItems(
                state.upcomingItems,
                displayProfile.language
            )
            val localRows = _kidsHomeCatalogRows.value.takeIf {
                kidsHomeCatalogLanguage == displayProfile.language
            }.orEmpty()
            state.withKidsHomeCatalogRows(localRows).copy(
                kidsProfileEnabled = true,
                isLoading = state.isLoading || kidsHomeCatalogLanguage != displayProfile.language,
                continueWatchingItems = safeCurrent,
                upcomingItems = safeUpcoming
            )
        }
        val safeCards = if (displayProfile.enabled) {
            filterKidsContinueWatchingItems(cards, displayProfile.language)
                .filterIsInstance<ContinueWatchingItem.NextUp>()
        } else cards
        val currentProfile = profileManager.profiles.value.firstOrNull { it.id == displayProfile.profileId }
        val profileSnapshotIsCurrent = displayProfile.resolved &&
            profileManager.activeProfileId.value == displayProfile.profileId &&
            currentProfile?.isKids == displayProfile.enabled &&
            tmdbSettingsDataStore.settings.value.language == displayProfile.language
        val presentationState = if (profileSnapshotIsCurrent) {
            safeState
        } else {
            state.withKidsHomeCatalogRows(emptyList()).copy(
                kidsProfileEnabled = true,
                isLoading = true,
                continueWatchingItems = emptyList(),
                upcomingItems = emptyList()
            )
        }
        val presentationCards = if (profileSnapshotIsCurrent) safeCards else emptyList()
        applyHomeShuffle(presentationState, shuffleProfile, watched, episodeShuffle, refresh.visit, continueWatchingSortMode, presentationCards) { id, type ->
            cachedCwMeta(type, id)?.videos?.map { video ->
                Video(video.id, video.title.orEmpty(), video.released, video.thumbnail,
                    season = video.season, episode = video.episode, overview = video.overview, available = video.available)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())
}

private suspend fun HomeViewModel.filterKidsContinueWatchingItems(
    items: List<ContinueWatchingItem>,
    language: String
): List<ContinueWatchingItem> = coroutineScope {
    val semaphore = Semaphore(4)
    items.map { item ->
        async {
            semaphore.withPermit {
                item.takeIf { kidsContentGate.isAllowed(it.contentId(), it.contentType(), language = language) }
            }
        }
    }.awaitAll().filterNotNull()
}

private fun HomeViewModel.finishedShuffleSeeds() = combine(
    watchProgressRepository.observeNextUpSeeds(),
    traktSettingsDataStore.continueWatchingDaysCap,
    traktSettingsDataStore.dismissedNextUpKeys,
    episodeShuffleStore.profiles
) { seeds, daysCap, dismissed, profile ->
    val cutoff = watchProgressRepository.activeProviderContinueWatchingCutoffEpochMs(daysCap, System.currentTimeMillis())
    seeds.filter { seed ->
        profile.settings(seed.contentId, seed.contentType).enabled &&
            (seed.season ?: 0) > 0 && seed.episode != null &&
            (cutoff == null || seed.lastWatched >= cutoff) &&
            seed.contentId.trim() !in dismissed &&
            !watchProgressRepository.isDroppedShow(seed.contentId) &&
            shouldUseAsCompletedSeed(seed)
    }.sortedByDescending { it.lastWatched }.distinctBy { it.contentId }
}.distinctUntilChanged()

private fun HomeViewModel.cachedCwMeta(type: String, id: String) =
    cwMetaCache["$type:$id"] ?: cwMetaCache["series:$id"] ?: cwMetaCache["tv:$id"]

private fun WatchProgress.toShuffleCard(meta: CwMetaSummary) = ContinueWatchingItem.NextUp(NextUpInfo(
    contentId = contentId, contentType = contentType, name = name.ifBlank { meta.name },
    poster = poster ?: meta.poster, backdrop = backdrop ?: meta.backdropUrl, logo = logo ?: meta.logo,
    videoId = videoId, season = season ?: 1, episode = episode ?: 1, episodeTitle = null, thumbnail = null,
    lastWatched = lastWatched, sortTimestamp = lastWatched, seedSeason = season, seedEpisode = episode
))

internal fun applyHomeShuffle(
    state: HomeUiState,
    profile: EpisodeShuffleProfile,
    watched: Map<String, Set<Pair<Int, Int>>>,
    shuffle: EpisodeShuffle,
    visit: Long,
    sortMode: ContinueWatchingSortMode,
    finished: List<ContinueWatchingItem.NextUp> = emptyList(),
    videos: (String, String) -> List<Video>?
): HomeUiState {
    if (!profile.available || profile.shows.values.none { it.enabled }) return state
    val native = state.continueWatchingItems + state.upcomingItems
    val items = native + finished.filter { card ->
        profile.settings(card.info.contentId, card.info.contentType).enabled &&
            native.none { it.contentId() == card.info.contentId }
    }
    val resumable = items.filterIsInstance<ContinueWatchingItem.InProgress>()
        .filter { profile.settings(it.progress.contentId, it.progress.contentType).enabled }
        .groupBy { it.progress.contentId }
        .mapValues { (_, episodes) -> episodes.maxBy { it.progress.lastWatched } }
    val projected = items.mapNotNull { item ->
        when (item) {
            is ContinueWatchingItem.InProgress -> {
                val latest = resumable[item.progress.contentId]
                if (latest != null && latest != item) null else item.copy(shufflePlayback = latest != null)
            }
            is ContinueWatchingItem.NextUp -> {
                val info = item.info
                if (info.contentId in resumable) return@mapNotNull null
                val settings = profile.settings(info.contentId, info.contentType)
                if (!settings.enabled) item else {
                    val catalogue = videos(info.contentId, info.contentType) ?: return@mapNotNull null
                    val selected = shuffle.select(
                        profile.profileId, info.contentId, catalogue, settings.includeWatched,
                        watched[info.contentId].orEmpty(), surface = ShuffleSurface.HOME, visit = visit
                    ) ?: return@mapNotNull null
                    item.copy(shufflePlayback = true, info = info.copy(
                        videoId = selected.id, season = selected.season!!, episode = selected.episode!!,
                        episodeTitle = selected.title, episodeDescription = selected.overview,
                        thumbnail = selected.thumbnail, released = selected.released,
                        hasAired = true, airDateLabel = null, releaseTimestamp = null,
                        isReleaseAlert = false, isNewSeasonRelease = false
                    ))
                }
            }
        }
    }
    val unique = projected.distinctBy { it.shuffleFocusKey ?: continueWatchingItemKey(it) }
    val (current, upcoming) = splitUpcomingItems(unique, sortMode)
    return state.copy(continueWatchingItems = current, upcomingItems = upcoming)
}
