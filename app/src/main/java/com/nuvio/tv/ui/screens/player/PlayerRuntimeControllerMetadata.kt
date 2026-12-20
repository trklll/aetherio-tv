package com.nuvio.tv.ui.screens.player

import android.os.SystemClock
import com.nuvio.tv.R
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.tmdb.TmdbPauseSummaryMetadata
import com.nuvio.tv.data.local.AutoSkipSegmentType
import com.nuvio.tv.data.repository.SkipInterval
import com.nuvio.tv.data.repository.segmentCategory
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.resolveContentLanguage
import com.nuvio.tv.domain.model.normalizeLanguageCode
import com.nuvio.tv.data.local.AudioLanguageOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun PlayerRuntimeController.fetchMetaDetails(id: String?, type: String?) {
    if (id.isNullOrBlank() || type.isNullOrBlank()) return

    metaFetchJob = scope.launch {
        when (
            val result = metaRepository.getMetaFromAllAddons(type = type, id = id)
                .first { it !is NetworkResult.Loading }
        ) {
            is NetworkResult.Success -> {
                applyMetaDetails(result.data)
            }
            is NetworkResult.Error -> {
            }
            NetworkResult.Loading -> {
            }
        }
    }

    scope.launch {
        enrichDescriptionFromTmdb(id, type)
    }
}

internal fun PlayerRuntimeController.initializeCloudPlaybackSequence() {
    val playbackContext = cloudPlaybackContext ?: return
    metaVideos = playbackContext.asVideos()
    val currentFile = playbackContext.currentFile ?: return
    currentVideoId = playbackContext.videoId(currentFile)
    currentSeason = 1
    currentEpisode = playbackContext.currentIndex + 1
    currentEpisodeTitle = currentFile.name
    _uiState.update {
        it.copy(
            currentVideoId = currentVideoId,
            currentSeason = currentSeason,
            currentEpisode = currentEpisode,
            currentEpisodeTitle = currentEpisodeTitle
        )
    }
    recomputeNextEpisode(resetVisibility = false)
}

internal fun PlayerRuntimeController.applyMetaDetails(meta: Meta) {
    metaVideos = meta.videos
    metaGenres = meta.genres
    metaCountry = meta.country
    // Fill in content language from meta if not provided via navigation args.
    if (contentLanguage == null) {
        contentLanguage = meta.resolveContentLanguage()
    }
    val description = resolveDescription(meta)
    val currentEpisodeMetadata = if (
        contentType in listOf("series", "tv", "anime") && currentSeason != null && currentEpisode != null
    ) {
        meta.videos.firstOrNull { video ->
            video.season == currentSeason && video.episode == currentEpisode
        }
    } else {
        null
    }

    recomputeNextEpisode(resetVisibility = false)
    _uiState.update { state ->
        state.copy(
            description = description ?: state.description,
            playbackAgeRating = state.playbackAgeRating?.takeUnless { it == "NR" }
                ?: meta.ageRating?.takeIf { it.isNotBlank() }
                ?: state.playbackAgeRating,
            episodeThumbnailUrl = resolvePlayerLoadingBackdropUrl(currentEpisodeMetadata?.thumbnail, state.episodeThumbnailUrl),
            pauseGenres = state.pauseGenres.ifEmpty {
                meta.genres.filter(String::isNotBlank)
            },
            pauseRuntimeMinutes = state.pauseRuntimeMinutes
                ?: currentEpisodeMetadata?.runtime?.takeIf { it > 0 },
            castMembers = if (meta.castMembers.isNotEmpty()) meta.castMembers else state.castMembers,
            isNextEpisodeMetadataResolved = currentEpisodeMetadata != null
        )
    }
}

internal fun PlayerRuntimeController.resolveDescription(meta: Meta): String? {
    val type = contentType
    if (type in listOf("series", "tv") && currentSeason != null && currentEpisode != null) {
        val episodeOverview = meta.videos.firstOrNull { video ->
            video.season == currentSeason && video.episode == currentEpisode
        }?.overview
        if (!episodeOverview.isNullOrBlank()) return episodeOverview
    }

    return meta.description
}

internal fun PlayerRuntimeController.updateEpisodeDescription() {
    val currentEpisodeMetadata = metaVideos.firstOrNull { video ->
        video.season == currentSeason && video.episode == currentEpisode
    }
    val overview = currentEpisodeMetadata?.overview

    // Always update description when switching episodes - clear stale description
    _uiState.update {
        it.copy(
            description = overview,
            tmdbDescription = null,
            episodeThumbnailUrl = currentEpisodeMetadata?.thumbnail,
            tmdbEpisodeThumbnailUrl = null,
            pauseRuntimeMinutes = currentEpisodeMetadata?.runtime?.takeIf { runtime -> runtime > 0 }
        )
    }

    // Push episode metadata to the MediaSession so Google Home shows the new episode.
    updateMediaSessionMetadata()

    // Cloud library IDs belong to the provider, not TMDB.
    if (!contentType.equals("cloud", ignoreCase = true)) {
        scope.launch {
            enrichDescriptionFromTmdb(contentId, contentType)
        }
    }
}

private suspend fun PlayerRuntimeController.enrichDescriptionFromTmdb(id: String?, type: String?) {
    if (id.isNullOrBlank() || type.isNullOrBlank()) return
    val settings = tmdbSettingsDataStore.settings.first()

    val tmdbId = runCatching { tmdbService.ensureTmdbId(id, type) }.getOrNull() ?: return
    val contentType = when (type.lowercase()) {
        "series", "tv" -> ContentType.SERIES
        else -> ContentType.MOVIE
    }
    val isSeries = type.lowercase() in listOf("series", "tv")
    val enrichment = if (settings.enabled) {
        runCatching {
            tmdbMetadataService.fetchEnrichment(
                tmdbId = tmdbId,
                contentType = contentType,
                language = settings.language
            )
        }.getOrNull()
    } else {
        null
    }
    val pauseSummary = enrichment?.let {
        TmdbPauseSummaryMetadata(
            description = it.description,
            posterUrl = it.poster,
            genres = it.genres
        )
    } ?: runCatching {
        tmdbMetadataService.fetchPauseSummaryMetadata(
            tmdbId = tmdbId,
            contentType = contentType,
            language = settings.language
        )
    }.getOrNull() ?: return

    val season = currentSeason
    val episode = currentEpisode

    // For series, try to get episode-level overview and title from TMDB.
    val episodeEnrichment = if (isSeries && season != null && episode != null) {
        runCatching {
            tmdbMetadataService.fetchEpisodeEnrichment(
                tmdbId = tmdbId,
                seasonNumbers = listOf(season),
                language = settings.language
            )
        }.getOrNull()
    } else null

    if (contentId != id || this.contentType != type) return
    if (isSeries && (season != currentSeason || episode != currentEpisode)) return

    val currentEpisodeEnrichment = if (season != null && episode != null) {
        episodeEnrichment?.get(season to episode)
    } else {
        null
    }
    val playerMetadata = resolvePlayerTmdbMediaMetadata(
        contentType = type,
        movieOverview = pauseSummary.description,
        episodeOverview = currentEpisodeEnrichment?.overview,
        tmdbPosterUrl = pauseSummary.posterUrl
    )
    val tmdbGenres = pauseSummary.genres.takeIf { it.isNotEmpty() }
    val tmdbRuntimeMinutes = currentEpisodeEnrichment?.runtimeMinutes?.takeIf { it > 0 }
        ?: if (!isSeries) enrichment?.runtimeMinutes?.takeIf { it > 0 } else null
    _uiState.update { state ->
        state.copy(
            tmdbDescription = playerMetadata.description,
            tmdbPosterUrl = playerMetadata.posterUrl ?: state.tmdbPosterUrl,
            tmdbEpisodeThumbnailUrl = currentEpisodeEnrichment?.thumbnail,
            tmdbEpisodeEnrichments = if (isSeries && episodeEnrichment != null) {
                state.tmdbEpisodeEnrichments + episodeEnrichment
            } else {
                state.tmdbEpisodeEnrichments
            },
            pauseGenres = tmdbGenres ?: state.pauseGenres,
            pauseRuntimeMinutes = tmdbRuntimeMinutes ?: state.pauseRuntimeMinutes,
            description = if (settings.enabled && settings.useBasicInfo &&
                !playerMetadata.description.isNullOrBlank()
            ) {
                playerMetadata.description
            } else {
                state.description
            }
        )
    }

    // The pause card always gets TMDB synopsis/poster. Other player metadata continues to
    // respect the global TMDB integration toggle.
    if (!settings.enabled || enrichment == null) return

    // Enrich title from TMDB (localized).
    if (settings.useBasicInfo) {
        val tmdbTitle = enrichment.localizedTitle
        if (!tmdbTitle.isNullOrBlank()) {
            _uiState.update { it.copy(title = tmdbTitle) }
        }
    }

    // Enrich logo from TMDB if artwork is enabled.
    if (settings.useArtwork) {
        val tmdbLogo = enrichment.logo
        if (!tmdbLogo.isNullOrBlank()) {
            _uiState.update { it.copy(logo = tmdbLogo) }
        }
    }

    // Also enrich episode title from TMDB if available.
    if (settings.useBasicInfo) {
        val tmdbEpisodeTitle = currentEpisodeEnrichment?.title
        if (!tmdbEpisodeTitle.isNullOrBlank()) {
            _uiState.update { it.copy(currentEpisodeTitle = tmdbEpisodeTitle) }
        }
    }

    // Enrich cast from TMDB if addon didn't provide any.
    if (settings.useBasicInfo && enrichment.castMembers.isNotEmpty()) {
        _uiState.update { state ->
            if (state.castMembers.isEmpty()) state.copy(castMembers = enrichment.castMembers)
            else state
        }
    }

    // Fill in content language from TMDB if still unknown, so "original
    // audio" can resolve correctly even when the addon meta lacks it.
    if (contentLanguage == null) {
        val tmdbLang = normalizeLanguageCode(enrichment.language)
        if (tmdbLang != null) {
            contentLanguage = tmdbLang
            val hasUserAudioSelection = persistedTrackPreference?.audio != null
            if (!hasUserAudioSelection) {
                val playerSettings = playerSettingsDataStore.playerSettings.first()
                if (playerSettings.preferredAudioLanguage == AudioLanguageOption.ORIGINAL) {
                    val resolved = resolvePreferredAudioLanguages(
                        preferredAudioLanguage = playerSettings.preferredAudioLanguage,
                        secondaryPreferredAudioLanguage = playerSettings.secondaryPreferredAudioLanguage,
                        deviceLanguages = resolveDeviceAudioLanguages(),
                        contentOriginalLanguage = tmdbLang
                    )
                    if (resolved.isNotEmpty()) {
                        _exoPlayer?.let { player ->
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setPreferredAudioLanguages(*resolved.toTypedArray())
                                .build()
                        }
                        if (isUsingMpvEngine()) {
                            mpvPreferredAudioLanguages = resolved
                            mpvView?.applyAudioLanguagePreferences(resolved)
                        }
                    }
                }
            }
        }
    }

    // Refresh MediaSession metadata with TMDB-enriched title / artwork.
    updateMediaSessionMetadata()
}

internal fun PlayerRuntimeController.enrichEpisodeRowSeason(season: Int) {
    val id = contentId?.takeIf(String::isNotBlank) ?: return
    val type = contentType?.takeIf { it.equals("series", ignoreCase = true) || it.equals("tv", ignoreCase = true) }
        ?: return

    scope.launch {
        val settings = tmdbSettingsDataStore.settings.first()
        val tmdbId = runCatching { tmdbService.ensureTmdbId(id, type) }.getOrNull() ?: return@launch
        val episodeMetadata = runCatching {
            tmdbMetadataService.fetchEpisodeEnrichment(
                tmdbId = tmdbId,
                seasonNumbers = listOf(season),
                language = settings.language,
            )
        }.getOrNull().orEmpty()

        if (episodeMetadata.isEmpty() || contentId != id || contentType != type) return@launch
        _uiState.update { state ->
            if (state.episodesSelectedSeason != season && state.currentSeason != season) {
                state
            } else {
                state.copy(tmdbEpisodeEnrichments = state.tmdbEpisodeEnrichments + episodeMetadata)
            }
        }
    }
}

internal fun PlayerRuntimeController.recomputeNextEpisode(resetVisibility: Boolean) {
    val normalizedType = contentType?.lowercase()
    if (normalizedType !in listOf("series", "tv", "other", "cloud")) {
        nextEpisodeVideo = null
        clearNextEpisodeAndCancelPostPlay()
        return
    }

    if (normalizedType == "other" || normalizedType == "cloud") {
        val currentId = currentVideoId
        val idx = if (currentId != null) metaVideos.indexOfFirst { it.id == currentId } else -1
        val resolvedNext = if (idx >= 0 && idx < metaVideos.size - 1) metaVideos[idx + 1] else null
        nextEpisodeVideo = resolvedNext
        if (resolvedNext == null) {
            clearNextEpisodeAndCancelPostPlay()
            return
        }
        val nextInfo = NextEpisodeInfo(
            videoId = resolvedNext.id,
            season = resolvedNext.season ?: 1,
            episode = resolvedNext.episode ?: (idx + 2),
            title = resolvedNext.title,
            thumbnail = resolvedNext.thumbnail,
            overview = resolvedNext.overview,
            released = resolvedNext.released,
            hasAired = true,
            unairedMessage = null,
            isOtherType = normalizedType == "other" || normalizedType == "cloud"
        )
        applyRecomputedNextEpisode(nextInfo, resetVisibility)
        return
    }

    val season = currentSeason
    val episode = currentEpisode
    if (season == null || episode == null) {
        nextEpisodeVideo = null
        clearNextEpisodeAndCancelPostPlay()
        return
    }

    val shuffleState = playbackShuffleState ?: run {
        clearNextEpisodeAndCancelPostPlay()
        return
    }
    val resolvedNext = episodeShufflePlayback.nextEpisode(
        profileId, contentId.orEmpty(), metaVideos, season, episode, shuffleState
    )

    nextEpisodeVideo = resolvedNext
    if (resolvedNext == null) {
        clearNextEpisodeAndCancelPostPlay()
        return
    }

    val hasAired = PlayerNextEpisodeRules.hasEpisodeAired(resolvedNext.released)
    val nextInfo = NextEpisodeInfo(
        videoId = resolvedNext.id,
        season = resolvedNext.season ?: return,
        episode = resolvedNext.episode ?: return,
        title = resolvedNext.title,
        thumbnail = resolvedNext.thumbnail,
        overview = resolvedNext.overview,
        released = resolvedNext.released,
        hasAired = hasAired,
        available = resolvedNext.available,
        unairedMessage = if (hasAired) {
            null
        } else {
            context.getString(com.nuvio.tv.R.string.next_episode_not_aired_yet)
        }
    )
    applyRecomputedNextEpisode(nextInfo, resetVisibility)
}

private fun PlayerRuntimeController.clearNextEpisodeAndCancelPostPlay() {
    val mode = _uiState.value.postPlayMode
    if (mode != null) {
        resetPostPlayOverlayState(clearEpisode = true)
        return
    }
    _uiState.update {
        it.copy(
            nextEpisode = null,
            postPlayDismissedForCurrentEpisode = false,
        )
    }
}

private fun PlayerRuntimeController.applyRecomputedNextEpisode(
    nextInfo: NextEpisodeInfo,
    resetVisibility: Boolean,
) {
    val previousState = _uiState.value
    val previousNextEpisode = previousState.nextEpisode
    val previousMode = previousState.postPlayMode
    if (previousMode is PostPlayMode.StillWatching &&
        previousNextEpisode != null &&
        previousNextEpisode.videoId != nextInfo.videoId
    ) {
        resetPostPlayOverlayState(clearEpisode = true)
        return
    }
    _uiState.update { state ->
        val sameEpisode = state.nextEpisode?.videoId == nextInfo.videoId
        val shouldResetVisibility = resetVisibility || !sameEpisode
        val updatedMode = if (shouldResetVisibility) {
            null
        } else {
            state.postPlayMode?.copyWithNextEpisode(nextInfo)
        }
        state.copy(
            nextEpisode = nextInfo,
            postPlayMode = updatedMode,
            postPlayDismissedForCurrentEpisode =
                if (shouldResetVisibility && !state.postPlayDismissedForCurrentEpisode) false
                else state.postPlayDismissedForCurrentEpisode,
        )
    }
}

internal fun PlayerRuntimeController.resetPostPlayOverlayState(clearEpisode: Boolean = false) {
    nextEpisodeAutoPlayJob?.cancel()
    nextEpisodeAutoPlayJob = null
    stillWatchingPromptJob?.cancel()
    stillWatchingPromptJob = null
    _uiState.update { state ->
        state.copy(
            nextEpisode = if (clearEpisode) null else state.nextEpisode,
            postPlayMode = null,
            postPlayDismissedForCurrentEpisode = false,
        )
    }
    if (clearEpisode) {
        nextEpisodeVideo = null
    }
}

internal fun PlayerRuntimeController.evaluatePostPlayOverlayVisibility(positionMs: Long, durationMs: Long) {
    if (_playbackTimeline.value.isLive) return
    if (!hasRenderedFirstFrame) return
    // Match Big Picture's minimum duration; transient player readings can drop.
    val effectiveDurationEarly = maxOf(durationMs, lastKnownDuration)
    if (effectiveDurationEarly < 60_000L || positionMs <= 0L) return
    // Act only after this stream has reported a position away from its end.
    if (!endDetectionArmed) {
        if (!PlayerNextEpisodeRules.isAwayFromEnd(
                positionMs = positionMs,
                durationMs = effectiveDurationEarly,
                skipIntervals = skipIntervals,
                thresholdMode = nextEpisodeThresholdModeSetting,
                thresholdPercent = nextEpisodeThresholdPercentSetting,
                thresholdMinutesBeforeEnd = nextEpisodeThresholdMinutesBeforeEndSetting
            )
        ) return
        endDetectionArmed = true
    }
    if (!_uiState.value.error.isNullOrBlank()) return

    val state = _uiState.value
    if (state.nextEpisode == null || nextEpisodeVideo == null) {
        if (state.postPlayMode != null) {
            _uiState.update { it.copy(postPlayMode = null) }
        }
        return
    }
    val activePrompt = state.postPlayMode as? PostPlayMode.AutoPlay
    if ((state.postPlayMode != null && activePrompt == null) ||
        activePrompt?.searching == true || activePrompt?.countdownSec != null ||
        state.postPlayDismissedForCurrentEpisode
    ) return

    val effectiveDuration = effectiveDurationEarly

    // Preload: start fetching sources for next episode before the button appears.
    if (preloadNextEpisodeSourcesSetting && !nextEpisodePreloadTriggered && state.nextEpisode != null) {
        val preloadLeadMs = maxOf(streamAutoPlayTimeoutSecondsSetting.toLong() * 1_000L, 10_000L)
            .coerceAtMost(30_000L)
        val shouldPreloadByCard = PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
            positionMs = positionMs + preloadLeadMs,
            durationMs = effectiveDuration,
            skipIntervals = skipIntervals,
            thresholdMode = nextEpisodeThresholdModeSetting,
            thresholdPercent = nextEpisodeThresholdPercentSetting,
            thresholdMinutesBeforeEnd = nextEpisodeThresholdMinutesBeforeEndSetting
        )
        val shouldPreloadByEnd = effectiveDuration > 0L &&
            (effectiveDuration - positionMs) <= preloadLeadMs
        if (shouldPreloadByCard || shouldPreloadByEnd) {
            preloadNextEpisodeSources()
        }
    }

    val shouldShow = PlayerNextEpisodeRules.shouldShowBigPictureNextEpisode(
        positionMs = positionMs,
        durationMs = effectiveDuration,
        skipIntervals = skipIntervals,
        thresholdMode = nextEpisodeThresholdModeSetting,
        thresholdPercent = nextEpisodeThresholdPercentSetting,
        thresholdMinutesBeforeEnd = nextEpisodeThresholdMinutesBeforeEndSetting
    )

    if (!shouldShow) {
        if (activePrompt != null) _uiState.update { it.copy(postPlayMode = null) }
        return
    }
    if (!state.nextEpisode.canShowBigPictureNextEpisode()) return
    if (activePrompt != null) return

    if (_uiState.value.postPlayDismissedForCurrentEpisode) return

    val shouldEnterStillWatching = shouldEnterStillWatchingPrompt(
        stillWatchingEnabled = stillWatchingEnabledSetting,
        autoPlayNextEpisodeEnabled = streamAutoPlayNextEpisodeEnabledSetting,
        nextEpisodeHasAired = state.nextEpisode.hasAired,
        consecutiveAutoPlayCount = consecutiveAutoPlayCount,
        threshold = stillWatchingEpisodeThresholdSetting,
    )

    if (shouldEnterStillWatching) {
        enterStillWatchingPromptMode()
    } else {
        _uiState.update {
            it.copy(postPlayMode = PostPlayMode.AutoPlay(nextEpisode = state.nextEpisode))
        }
    }
}

internal fun PlayerRuntimeController.showStreamSourceIndicator(stream: Stream) {
    val chosenSource = (stream.name?.takeIf { it.isNotBlank() } ?: stream.addonName).trim()
    if (chosenSource.isBlank()) return

    hideStreamSourceIndicatorJob?.cancel()
    _uiState.update {
        it.copy(
            showStreamSourceIndicator = true,
            streamSourceIndicatorText = "Source: $chosenSource"
        )
    }
    hideStreamSourceIndicatorJob = scope.launch {
        delay(2200)
        _uiState.update { it.copy(showStreamSourceIndicator = false) }
    }
}

internal fun PlayerRuntimeController.updateActiveSkipInterval(positionMs: Long) {
    if (skipIntervals.isEmpty()) {
        if (_uiState.value.activeSkipInterval != null) {
            _uiState.update { it.copy(activeSkipInterval = null, skipIntervalDismissed = false) }
        }
        return
    }

    // Don't evaluate skip intervals until player settings are loaded from DataStore.
    // Without this, autoSkipSegmentTypes is empty on first iterations, causing the
    // skip button to appear instead of auto-skipping.
    if (!playerSettingsInitialized) return

    val active = findBigPictureSkipInterval(skipIntervals, positionMs)
    val currentActive = _uiState.value.activeSkipInterval

    if (active != null) {
        val targetsPostCredits = active.followingPostCreditsScene(skipIntervals, currentPlaybackDurationMs()) != null
        if (currentActive != active || targetsPostCredits != _uiState.value.activeSkipTargetsPostCredits) {
            val keepDismissed = currentActive != null &&
                segmentCategory(currentActive.type) == segmentCategory(active.type)
            lastActiveSkipType = active.type
            _uiState.update { it.copy(
                activeSkipInterval = active,
                activeSkipTargetsPostCredits = targetsPostCredits,
                skipIntervalDismissed = if (keepDismissed) it.skipIntervalDismissed else false
            ) }
        }
        // The visible prompt can lead the chapter; configured auto-skip still starts inside it.
        val automatic = findActiveSkipInterval(skipIntervals, positionMs)
        val segmentType = automatic?.let { AutoSkipSegmentType.fromSkipIntervalType(it.type) }
        val activeKey = automatic?.autoSkipKey()
        if (
            automatic != null && activeKey != null &&
            segmentType != null &&
            segmentType in autoSkipSegmentTypes &&
            activeKey !in autoSkippedIntervalKeys &&
            !isPartyControlLocked
        ) {
            autoSkippedIntervalKeys.add(activeKey)
            skipInterval(automatic)
        }
    } else if (currentActive != null) {
        _uiState.update { it.copy(activeSkipInterval = null, skipIntervalDismissed = false) }
    }
}

private fun SkipInterval.autoSkipKey(): String =
    "$provider:$type:$startTime:$endTime"

internal fun PlayerRuntimeController.tryShowParentalGuide() {
    val state = _uiState.value
    if (!hasRenderedFirstFrame || !state.isPlaying || state.isBuffering || state.isLive ||
        state.error != null || state.playbackEnded || state.parentalGuideHasShown
    ) return

    val now = SystemClock.elapsedRealtime()
    val startedAt = parentalGuidePlaybackStartedAtMs ?: now.also {
        parentalGuidePlaybackStartedAtMs = it
    }
    if (parentalGuideEnabled && now - startedAt >= 3_000L &&
        (state.playbackAgeRating != null || state.parentalWarnings.isNotEmpty())
    ) {
        _uiState.update { it.copy(showParentalGuide = true, parentalGuideHasShown = true) }
    }
}

internal fun PlayerRuntimeController.fetchParentalGuide(id: String?, type: String?, season: Int?, episode: Int?) {
    parentalGuideFetchJob?.cancel()
    parentalGuideFetchJob = null
    _uiState.update { it.copy(playbackAgeRating = null, parentalWarnings = emptyList(), showParentalGuide = false) }
    if (id.isNullOrBlank() || type.isNullOrBlank() || _uiState.value.isLive) return

    parentalGuideFetchJob = scope.launch {
        val cachedMeta = metaRepository.getCachedMeta(type, id)
        val imdbId = id.substringBefore(':').takeIf { it.startsWith("tt") }
            ?: cachedMeta?.imdbId?.takeIf { it.startsWith("tt") }
        val tmdbId = async {
            tmdbService.ensureTmdbId(id, type, fallbackImdbId = imdbId)?.toIntOrNull()
        }
        val ageRating = async {
            val settings = tmdbSettingsDataStore.settings.first()
            val sourceRating = cachedMeta?.ageRating?.takeIf { it.isNotBlank() }
            if (sourceRating != null && (!settings.enabled || !settings.useDetails)) return@async sourceRating
            try {
                tmdbId.await()?.let { tmdbMetadataService.fetchPlaybackAgeRating(it, type, settings.language) }
                    ?: sourceRating
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                sourceRating
            }
        }
        val guide = if (parentalGuideEnabled) {
            val guideId = imdbId ?: tmdbId.await()?.let { tmdbService.tmdbToImdb(it, type) }
            guideId?.let { parentalGuideRepository.getParentalGuide(it) }
        } else null

        val labels = mapOf(
            "nudity" to context.getString(R.string.parental_nudity),
            "violence" to context.getString(R.string.parental_violence),
            "profanity" to context.getString(R.string.parental_profanity),
            "alcohol" to context.getString(R.string.parental_alcohol),
            "frightening" to context.getString(R.string.parental_frightening)
        )
        val severityOrder = mapOf(
            "severe" to 0, "moderate" to 1, "mild" to 2
        )

        val entries = listOfNotNull(
            guide?.nudity?.let { "nudity" to it },
            guide?.violence?.let { "violence" to it },
            guide?.profanity?.let { "profanity" to it },
            guide?.alcohol?.let { "alcohol" to it },
            guide?.frightening?.let { "frightening" to it }
        )

        val warnings = entries
            .sortedBy { severityOrder[it.second.lowercase()] ?: 3 }
            .map {
                val localizedSeverity = when (it.second.lowercase()) {
                    "severe" -> context.getString(R.string.parental_severity_severe)
                    "moderate" -> context.getString(R.string.parental_severity_moderate)
                    "mild" -> context.getString(R.string.parental_severity_mild)
                    else -> it.second
                }
                ParentalWarning(label = labels[it.first] ?: it.first, severity = localizedSeverity)
            }
            .take(5)

        val resolvedAge = ageRating.await()
        ensureActive()
        if (id == contentId && type == contentType && season == currentSeason && episode == currentEpisode) {
            _uiState.update { it.copy(playbackAgeRating = resolvedAge ?: it.playbackAgeRating ?: "NR", parentalWarnings = warnings) }
        }
    }
}
