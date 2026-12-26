package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.core.util.episodeLocalPremiereInstant

import com.nuvio.tv.ui.components.verticalFocusScrollAnimation

import com.nuvio.tv.ui.components.LocalKeepShelfFocusInsidePadding
import androidx.compose.ui.graphics.Brush
import com.nuvio.tv.ui.components.LocalPlaybackAvailability
import com.nuvio.tv.ui.navigation.LocalDetailChildClosedEpoch
import com.nuvio.tv.ui.navigation.LocalDetailChildOverlayVisible
import com.nuvio.tv.ui.components.DetailEntryArtwork
import com.nuvio.tv.ui.components.detailArtworkUrl
import com.nuvio.tv.ui.components.rememberDetailArtworkTint
import com.nuvio.tv.ui.navigation.ShelfBackdrop
import com.nuvio.tv.ui.navigation.shelfBackdropRequest
import android.widget.Toast

import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.NuvioMotion

import android.view.KeyEvent
import kotlin.math.roundToInt
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import com.nuvio.tv.core.util.parseRuntimeMinutes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.State
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.nuvio.tv.R
import com.nuvio.tv.LocalBigPicturePastHero
import com.nuvio.tv.ui.util.dpadVerticalFastScroll
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import com.nuvio.tv.ui.util.localizedGenreLabel
import com.nuvio.tv.ui.util.recompositionHighlighter
import com.nuvio.tv.ui.theme.NuvioQualityPolicy
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.HazeState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.tv.material3.Border
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.compose.asPainter
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import com.nuvio.tv.ui.util.BlurTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.EpisodeOptionsOverlayStyle
import com.nuvio.tv.domain.model.LibraryListTab
import com.nuvio.tv.domain.model.localizedMembershipTitle
import com.nuvio.tv.domain.model.LibrarySourceMode
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.data.remote.api.FeaturedDetailAward
import com.nuvio.tv.domain.model.MetaCastMember
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.MetaTrailer
import com.nuvio.tv.domain.model.resolveContentLanguage
import com.nuvio.tv.domain.model.MDBListRatings
import com.nuvio.tv.domain.model.NextToWatch
import com.nuvio.tv.domain.model.TraktCommentReview
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.components.ErrorState
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.components.PlayManualOverrideDialog
import com.nuvio.tv.ui.components.TrailerPlayer
import com.nuvio.tv.ui.components.posteroptions.TrackingRemovalConfirmationDialog
import com.nuvio.tv.core.tracking.LOCAL_LIBRARY_LIST_KEY
import com.nuvio.tv.core.tracking.supportsMembershipFor
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

private enum class RestoreTarget {
    HERO,
    EPISODE,
    CAST_MEMBER,
    MORE_LIKE_THIS,
    TRAILER,
    COLLECTION,
    COMPANY_OR_NETWORK
}


// Start the artwork fade before revealing the hero copy, actions and rows.
private const val DETAIL_ENTRY_BACKDROP_FADE_MS = 300
private const val DETAIL_ENTRY_COLOR_HOLD_MS = 1_000L
private const val DETAIL_ENTRY_ART_HOLD_MS = 1_000L
private const val DETAIL_ENTRY_CONTENT_FADE_MS = 300

private enum class DetailShelf(val key: String) {
    TRAILERS("trailers"),
    COMMENTS("trakt_comments"),
    CAST("cast"),
    COMPANIES("companies"),
    COLLECTION("collection_section"),
    RELATED("more_like_this")
}

private const val DETAIL_CONTENT_HEADER_INDEX = 1

private data class SeasonMenuTarget(val season: Int, val anchor: Rect?, val requester: FocusRequester)

private data class DetailReturnEpisodeFocusRequest(val season: Int?, val episode: Int?)

private fun resolveDetailReturnEpisodeFocusTarget(
    meta: Meta,
    request: DetailReturnEpisodeFocusRequest?
): Video? {
    val requestedSeason = request?.season ?: return null
    val requestedEpisode = request.episode ?: return null

    val orderedEpisodes = meta.videos
        .filter { it.season != null && it.episode != null }
        .sortedWith(compareBy({ it.season }, { it.episode }))
    if (orderedEpisodes.isEmpty()) return null

    val matchedIndex = orderedEpisodes.indexOfFirst {
        it.season == requestedSeason && it.episode == requestedEpisode
    }
    if (matchedIndex < 0) return null

    return orderedEpisodes[matchedIndex]
}

internal fun resolveVisibleEpisodeRestoreId(
    requestedId: String?,
    episodesForSeason: List<Video>,
    nextVideoId: String?
): String? {
    requestedId?.let { id ->
        if (episodesForSeason.any { it.id == id }) return id
    }
    nextVideoId?.let { id ->
        if (episodesForSeason.any { it.id == id }) return id
    }
    return episodesForSeason.firstOrNull()?.id
}

internal fun resolveReturnFocusSeason(
    playedSeason: Int?,
    selectedSeason: Int,
    nextSeason: Int?,
    availableSeasons: Collection<Int>,
    hasWaitedForSeasonAdvance: Boolean = false
): Int? {
    val next = nextSeason?.takeIf { it in availableSeasons }
    val played = playedSeason?.takeIf { it in availableSeasons }
    val selected = selectedSeason.takeIf { it in availableSeasons }
    return when {
        next != null && played != null && next > played -> next
        hasWaitedForSeasonAdvance &&
            selected != null &&
            played != null &&
            selected > played -> selected
        played != null -> played
        next != null -> next
        else -> selected
    }
}

internal fun isLastEpisodeOfSeason(
    allVideos: List<Video>,
    season: Int?,
    episode: Int?
): Boolean {
    if (season == null || episode == null) return false
    val lastEpisode = allVideos
        .filter { it.season == season }
        .mapNotNull { it.episode }
        .maxOrNull() ?: return false
    return episode >= lastEpisode
}

internal fun hasLaterAvailableSeason(
    playedSeason: Int?,
    availableSeasons: Collection<Int>
): Boolean = playedSeason != null && availableSeasons.any { it > playedSeason }

internal fun shouldWaitForReturnFocusSeasonAdvance(
    playedSeason: Int?,
    playedEpisode: Int?,
    nextSeason: Int?,
    allVideos: List<Video>,
    availableSeasons: Collection<Int>
): Boolean {
    if (!isLastEpisodeOfSeason(allVideos, playedSeason, playedEpisode)) return false
    if (!hasLaterAvailableSeason(playedSeason, availableSeasons)) return false
    return nextSeason == null || (playedSeason != null && nextSeason <= playedSeason)
}

internal sealed class ReturnFocusStep {
    data object WaitForSeasonAdvance : ReturnFocusStep()
    data class SelectSeason(val season: Int) : ReturnFocusStep()
    data class RestoreEpisode(val episodeId: String, val consumeRequest: Boolean) : ReturnFocusStep()
    data object Idle : ReturnFocusStep()
}

internal fun resolveImmediateNextEpisodeId(
    allVideos: List<Video>,
    fromEpisodeId: String?,
    nextVideoId: String?
): String? {
    if (fromEpisodeId == null || nextVideoId == null || fromEpisodeId == nextVideoId) return null
    val ordered = allVideos
        .filter { it.season != null && it.episode != null }
        .sortedWith(compareBy({ it.season }, { it.episode }))
    val index = ordered.indexOfFirst { it.id == fromEpisodeId }
    if (index < 0 || index + 1 >= ordered.size) return null
    return ordered[index + 1].id.takeIf { it == nextVideoId }
}

internal fun resolveReturnFocusStep(
    playedSeason: Int?,
    playedEpisode: Int?,
    selectedSeason: Int,
    nextSeason: Int?,
    availableSeasons: Collection<Int>,
    allVideos: List<Video>,
    requestedEpisodeId: String?,
    episodesForSeason: List<Video>,
    nextVideoId: String?,
    alreadyRestoredId: String?,
    hasWaitedForSeasonAdvance: Boolean
): ReturnFocusStep {
    val advancedNextId = resolveImmediateNextEpisodeId(
        allVideos = allVideos,
        fromEpisodeId = requestedEpisodeId,
        nextVideoId = nextVideoId
    )
    val focusEpisodeId = advancedNextId ?: requestedEpisodeId
    val focusVideo = focusEpisodeId?.let { id -> allVideos.firstOrNull { it.id == id } }
    val focusSeason = focusVideo?.season ?: playedSeason
    val focusEpisode = focusVideo?.episode ?: playedEpisode

    val waitingForAdvance = advancedNextId == null &&
        shouldWaitForReturnFocusSeasonAdvance(
            playedSeason = playedSeason,
            playedEpisode = playedEpisode,
            nextSeason = nextSeason,
            allVideos = allVideos,
            availableSeasons = availableSeasons
        )
    val bingeAheadOfProgress = nextSeason != null &&
        playedSeason != null &&
        nextSeason < playedSeason
    if (waitingForAdvance && !hasWaitedForSeasonAdvance && !bingeAheadOfProgress) {
        return ReturnFocusStep.WaitForSeasonAdvance
    }

    val exitIsFinale = isLastEpisodeOfSeason(allVideos, focusSeason, focusEpisode)
    val seasonToShow = when {
        advancedNextId != null ->
            focusSeason?.takeIf { it in availableSeasons }
        requestedEpisodeId != null && !exitIsFinale ->
            playedSeason?.takeIf { it in availableSeasons }
                ?: resolveReturnFocusSeason(
                    playedSeason = playedSeason,
                    selectedSeason = selectedSeason,
                    nextSeason = nextSeason,
                    availableSeasons = availableSeasons,
                    hasWaitedForSeasonAdvance = hasWaitedForSeasonAdvance
                )
        else -> resolveReturnFocusSeason(
            playedSeason = playedSeason,
            selectedSeason = selectedSeason,
            nextSeason = nextSeason,
            availableSeasons = availableSeasons,
            hasWaitedForSeasonAdvance = hasWaitedForSeasonAdvance
        )
    }
    if (seasonToShow != null && seasonToShow != selectedSeason) {
        return ReturnFocusStep.SelectSeason(seasonToShow)
    }

    val restoreEpisodeId = resolveVisibleEpisodeRestoreId(
        requestedId = focusEpisodeId,
        episodesForSeason = episodesForSeason,
        nextVideoId = nextVideoId
    ) ?: return ReturnFocusStep.Idle

    if (restoreEpisodeId == alreadyRestoredId) {
        return ReturnFocusStep.Idle
    }

    return ReturnFocusStep.RestoreEpisode(
        episodeId = restoreEpisodeId,
        consumeRequest = !waitingForAdvance || bingeAheadOfProgress
    )
}

private const val RETURN_FOCUS_SEASON_ADVANCE_WAIT_MS = 400L

private const val USER_INTERACTION_DISPATCH_DEBOUNCE_MS = 120L


private fun formatDetailYearRange(releaseInfo: String?): String? {
    if (releaseInfo.isNullOrBlank()) return null
    return releaseInfo.trim()
}

@Composable
internal fun MetaDetailsScreen(
    viewModel: MetaDetailsViewModel = hiltViewModel(),
    returnFocusSeason: Int? = null,
    returnFocusEpisode: Int? = null,
    heroRestoreToken: Int = 0,
    heroBackdropUrl: String? = null,
    fromHomeShelf: Boolean = false,
    shelfBrowsing: Boolean = false,
    shelfEntryOutgoing: Boolean = false,
    preparedShelfBackdrop: ShelfBackdrop? = null,
    shelfEntryCovered: Boolean = false,
    onShelfBackdropChanged: (ShelfBackdrop?) -> Unit = {},
    onShelfPageReady: () -> Unit = {},
    sourcePlatform: com.nuvio.tv.domain.model.StreamingPlatform? = null,
    playOnLoad: Boolean = false,
    playOnLoadManually: Boolean = false,
    onBackPress: () -> Unit,
    onReturnFocusConsumed: () -> Unit = {},
    onNavigateToCastDetail: (Int, String, Boolean, String?, String?) -> Unit = { _, _, _, _, _ -> },
    onNavigateToTmdbEntityBrowse: (entityKind: String, entityId: Int, entityName: String, sourceType: String) -> Unit = { _, _, _, _ -> },
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit = { _, _, _ -> },
    onPlayClick: (
        videoId: String,
        contentType: String,
        contentId: String,
        title: String,
        poster: String?,
        backdrop: String?,
        logo: String?,
        season: Int?,
        episode: Int?,
        episodeName: String?,
        genres: String?,
        year: String?,
        runtime: Int?,
        contentLanguage: String?,
        episodeThumbnail: String?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onPlayManuallyClick: (
        videoId: String,
        contentType: String,
        contentId: String,
        title: String,
        poster: String?,
        backdrop: String?,
        logo: String?,
        season: Int?,
        episode: Int?,
        episodeName: String?,
        genres: String?,
        year: String?,
        runtime: Int?,
        contentLanguage: String?,
        episodeThumbnail: String?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onPlayStartFromBeginningClick: (
        videoId: String,
        contentType: String,
        contentId: String,
        title: String,
        poster: String?,
        backdrop: String?,
        logo: String?,
        season: Int?,
        episode: Int?,
        episodeName: String?,
        genres: String?,
        year: String?,
        runtime: Int?,
        contentLanguage: String?,
        episodeThumbnail: String?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
) {
    val playbackAvailability = LocalPlaybackAvailability.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val customization by viewModel.detailCustomization.collectAsStateWithLifecycle()
    val customBackdropUrl = customization?.backdrop.detailArtworkUrl()
    val backdropResolved = customization != null && (customBackdropUrl != null || uiState.backdropResolved)
    val entryBackdropUrl = if (backdropResolved) {
        customBackdropUrl ?: uiState.meta?.backdropUrl.detailArtworkUrl()
    } else null
    // A navigation hint can contribute a color, but never a different image.
    val entryTint = rememberDetailArtworkTint(entryBackdropUrl ?: heroBackdropUrl)
    val artworkContext = LocalContext.current
    val windowSize = LocalWindowInfo.current.containerSize
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val artworkWidth = windowSize.width.takeIf { it > 0 } ?: with(density) { configuration.screenWidthDp.dp.roundToPx() }
    val artworkHeight = windowSize.height.takeIf { it > 0 } ?: with(density) { configuration.screenHeightDp.dp.roundToPx() }
    val prepared = preparedShelfBackdrop?.takeIf { it.url == entryBackdropUrl }
    val backdropRequest = remember(artworkContext, entryBackdropUrl, artworkWidth, artworkHeight, fromHomeShelf, prepared) {
        entryBackdropUrl?.takeIf { prepared == null }?.let {
            if (fromHomeShelf) shelfBackdropRequest(artworkContext, it)
            else ImageRequest.Builder(artworkContext).data(it)
                .size(artworkWidth.coerceAtLeast(1), artworkHeight.coerceAtLeast(1))
                .crossfade(false)
                .build()
        }
    }
    val asyncPainter = key(backdropRequest) {
        backdropRequest?.let { rememberAsyncImagePainter(it, contentScale = ContentScale.Crop) }
    }
    val artworkState = asyncPainter?.state?.collectAsState()?.value
    val decodedImage = prepared?.image ?: (artworkState as? AsyncImagePainter.State.Success)?.result?.image
    val backdropPainter = remember(artworkContext, decodedImage) { decodedImage?.asPainter(artworkContext) }
    val artworkSettled = entryBackdropUrl == null || decodedImage != null || artworkState is AsyncImagePainter.State.Error
    val detailReady = backdropResolved && !uiState.isLoading && uiState.meta != null && artworkSettled
    LaunchedEffect(
        preparedShelfBackdrop, backdropResolved, uiState.error,
        detailReady, decodedImage, entryBackdropUrl, shelfEntryOutgoing
    ) {
        if (fromHomeShelf && !shelfEntryOutgoing) {
            if (detailReady) {
                onShelfBackdropChanged(entryBackdropUrl?.let { url -> decodedImage?.let { ShelfBackdrop(url, it) } })
                onShelfPageReady()
            } else if (uiState.error != null || (backdropResolved && preparedShelfBackdrop?.url != entryBackdropUrl)) {
                onShelfBackdropChanged(null)
            }
        }
    }
    val posterCardCornerRadiusDp by viewModel.posterCardCornerRadiusDp.collectAsStateWithLifecycle()
    val effectiveAutoplayEnabled by viewModel.effectiveAutoplayEnabled.collectAsStateWithLifecycle(
        initialValue = false
    )
    val selectedComment = uiState.selectedComment
    var commentOverlayDirection by remember { mutableIntStateOf(0) }
    var restorePlayFocusAfterTrailerBackToken by rememberSaveable { mutableIntStateOf(0) }
    var restoreSharedTrailerFocusToken by rememberSaveable { mutableIntStateOf(0) }
    var isTrailerPaused by remember { mutableStateOf(false) }
    val playOnLoadConsumed = rememberSaveable { mutableStateOf(false) }
    val playOnLoadHandoffDispatched = rememberSaveable { mutableStateOf(false) }
    val playOnLoadReturnObserved = rememberSaveable { mutableStateOf(false) }
    val suppressInitialPlayOnLoadContent = playOnLoad && !playOnLoadReturnObserved.value
    val playOnLoadReturnContentReady = !uiState.isLoading && uiState.meta != null
    var playOnLoadReturnRevealRequested by remember(playOnLoad) { mutableStateOf(!playOnLoad) }
    var playOnLoadReturnContentRevealed by remember(playOnLoad) { mutableStateOf(!playOnLoad) }
    val timedEntry = !fromHomeShelf && !playOnLoad
    var colorHoldFinished by rememberSaveable { mutableStateOf(!timedEntry) }
    val artworkKey = entryBackdropUrl.orEmpty()
    var revealedArtworkKey by rememberSaveable { mutableStateOf<String?>(null) }
    var entryHoldFinished by remember(entryBackdropUrl) { mutableStateOf(false) }
    val entryReveal = remember(entryBackdropUrl) {
        Animatable(if (revealedArtworkKey == artworkKey) DETAIL_CONTENT_REVEAL_MS.toFloat() else 0f)
    }
    LaunchedEffect(timedEntry) {
        if (!colorHoldFinished) {
            delay(DETAIL_ENTRY_COLOR_HOLD_MS)
            colorHoldFinished = true
        }
    }

    LaunchedEffect(playOnLoad, playOnLoadReturnObserved.value, playOnLoadReturnContentReady) {
        if (!playOnLoad || (playOnLoadReturnObserved.value && playOnLoadReturnContentReady)) {
            playOnLoadReturnRevealRequested = true
        }
    }
    val playOnLoadReturnContentAlpha by animateFloatAsState(
        targetValue = if (playOnLoadReturnRevealRequested) 1f else 0f,
        animationSpec = tween(
            durationMillis = DETAIL_ENTRY_CONTENT_FADE_MS,
            easing = LinearEasing
        ),
        label = "playOnLoadReturnContentAlpha",
        finishedListener = { playOnLoadReturnContentRevealed = it == 1f }
    )
    val detailEntryBackdropAlpha = animateFloatAsState(
        targetValue = if (colorHoldFinished && backdropPainter != null && uiState.meta != null) 1f else 0f,
        animationSpec = tween(
            durationMillis = DETAIL_ENTRY_BACKDROP_FADE_MS,
            easing = FastOutSlowInEasing
        ),
        label = "detailEntryBackdropAlpha"
    )
    val backdropShown by remember(detailEntryBackdropAlpha) {
        derivedStateOf { detailEntryBackdropAlpha.value >= 1f }
    }
    // A warm carousel panel already displays the same decoded image underneath.
    val revealBackdropAlpha = if (prepared != null) null else detailEntryBackdropAlpha
    val readyForContent = detailReady && colorHoldFinished && !shelfEntryCovered && !shelfEntryOutgoing &&
        playOnLoadReturnContentRevealed && (backdropPainter == null || backdropShown || prepared != null)
    LaunchedEffect(entryBackdropUrl, readyForContent) {
        if (readyForContent && !entryHoldFinished) {
            if (timedEntry && revealedArtworkKey != artworkKey) delay(DETAIL_ENTRY_ART_HOLD_MS)
            entryHoldFinished = true
        }
    }
    val showDetailElements = detailReady && entryHoldFinished
    var detailElementsPlaced by remember(entryBackdropUrl, showDetailElements) { mutableStateOf(false) }
    LaunchedEffect(entryReveal, detailElementsPlaced, readyForContent) {
        if (detailElementsPlaced && readyForContent && revealedArtworkKey != artworkKey) {
            // Start on the frame after the hidden content is laid out, when it can actually draw.
            withFrameNanos { }
            val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            entryReveal.animateTo(
                DETAIL_CONTENT_REVEAL_MS.toFloat(),
                tween(
                    durationMillis = (DETAIL_CONTENT_REVEAL_MS / scale.coerceIn(0.25f, 1f)).roundToInt(),
                    easing = LinearEasing
                )
            )
            revealedArtworkKey = artworkKey
        }
    }

    val childOverlayVisible = LocalDetailChildOverlayVisible.current
    BackHandler(enabled = !childOverlayVisible && !shelfEntryOutgoing) {
        if (selectedComment != null) {
            commentOverlayDirection = 0
            viewModel.onEvent(MetaDetailsEvent.OnDismissCommentOverlay)
        } else if (uiState.isSharedTrailerOverlayVisible) {
            restoreSharedTrailerFocusToken += 1
            viewModel.onEvent(MetaDetailsEvent.OnDismissSharedTrailer)
        } else if (uiState.isTrailerPlaying) {
            restorePlayFocusAfterTrailerBackToken += 1
            isTrailerPaused = false
            viewModel.onEvent(MetaDetailsEvent.OnTrailerBackPress)
        } else {
            onBackPress()
        }
    }

    val currentIsTrailerPlaying by rememberUpdatedState(uiState.isTrailerPlaying)
    val currentShowTrailerControls by rememberUpdatedState(uiState.showTrailerControls)
    val trailerControllerFocusRequester = remember { FocusRequester() }
    var trailerSeekOverlayVisible by remember { mutableStateOf(false) }
    val trailerSeekOverlayState = remember { TrailerSeekOverlayState() }
    var trailerSeekToken by remember { mutableIntStateOf(0) }
    var trailerSeekDeltaMs by remember { mutableLongStateOf(0L) }
    var lastUserInteractionDispatchMs by remember { mutableLongStateOf(0L) }
    val onTrailerProgressChanged = remember(trailerSeekOverlayState) {
        { position: Long, duration: Long ->
            trailerSeekOverlayState.positionMs = position
            trailerSeekOverlayState.durationMs = duration
        }
    }

    LaunchedEffect(uiState.isTrailerPlaying, uiState.showTrailerControls) {
        if (uiState.isTrailerPlaying && uiState.showTrailerControls) {
            trailerControllerFocusRequester.requestFocusAfterFrames()
        }
    }

    LaunchedEffect(uiState.userMessage) {
        if (uiState.userMessage != null) {
            delay(2500)
            viewModel.onEvent(MetaDetailsEvent.OnClearMessage)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        if (
            playOnLoad &&
            playOnLoadHandoffDispatched.value &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            playOnLoadReturnObserved.value = true
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onEvent(MetaDetailsEvent.OnLifecyclePause)
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (playOnLoad && playOnLoadHandoffDispatched.value) {
                        playOnLoadReturnObserved.value = true
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                when {
                    fromHomeShelf -> Modifier
                    playOnLoad -> Modifier.background(NuvioTheme.colors.Background)
                    else -> Modifier.drawBehind { drawRect(entryTint.value) }
                }
            )
            .onPreviewKeyEvent { keyEvent ->
                if (currentIsTrailerPlaying) {
                    if (currentShowTrailerControls) {
                        if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) {
                            return@onPreviewKeyEvent false
                        }
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER,
                            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                isTrailerPaused = !isTrailerPaused
                                trailerSeekOverlayVisible = true
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                isTrailerPaused = !isTrailerPaused
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                isTrailerPaused = true
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                isTrailerPaused = false
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_UP -> {
                                trailerSeekOverlayVisible = true
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                trailerSeekOverlayVisible = false
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                val repeatCount = keyEvent.nativeKeyEvent.repeatCount
                                val delta = when {
                                    repeatCount >= 12 -> -12_000L
                                    repeatCount >= 6 -> -8_000L
                                    repeatCount >= 2 -> -5_000L
                                    else -> -3_000L
                                }
                                trailerSeekDeltaMs = delta
                                trailerSeekToken += 1
                                trailerSeekOverlayVisible = true
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                val repeatCount = keyEvent.nativeKeyEvent.repeatCount
                                val delta = when {
                                    repeatCount >= 12 -> 12_000L
                                    repeatCount >= 6 -> 8_000L
                                    repeatCount >= 2 -> 5_000L
                                    else -> 3_000L
                                }
                                trailerSeekDeltaMs = delta
                                trailerSeekToken += 1
                                trailerSeekOverlayVisible = true
                                true
                            }
                            else -> false
                        }
                    }
                    // During auto trailer preview, consume all keys except back/ESC so content doesn't scroll.
                    val keyCode = keyEvent.nativeKeyEvent.keyCode
                    return@onPreviewKeyEvent keyCode != KeyEvent.KEYCODE_BACK &&
                            keyCode != KeyEvent.KEYCODE_ESCAPE
                }
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val nativeEvent = keyEvent.nativeKeyEvent
                    val shouldDispatch =
                        nativeEvent.repeatCount == 0 &&
                            (nativeEvent.eventTime - lastUserInteractionDispatchMs) >=
                            USER_INTERACTION_DISPATCH_DEBOUNCE_MS
                    if (shouldDispatch) {
                        lastUserInteractionDispatchMs = nativeEvent.eventTime
                        viewModel.onEvent(MetaDetailsEvent.OnUserInteraction)
                    }
                }
                false
            }
    ) {
        when {
            uiState.isLoading -> {
                if (playOnLoad && !playOnLoadReturnContentRevealed) {
                    PlaybackHandoffBackdrop(backdropUrl = null)
                }
            }
            uiState.error != null -> {
                ErrorState(
                    message = uiState.error ?: stringResource(R.string.error_generic),
                    onRetry = { viewModel.onEvent(MetaDetailsEvent.OnRetry) }
                )
            }
            uiState.meta != null -> {
                val baseMeta = uiState.meta!!
                val meta = remember(baseMeta, customBackdropUrl, customization?.logo) {
                    baseMeta.copy(
                        background = customBackdropUrl ?: baseMeta.background,
                        logo = when (customization?.logo) {
                            "" -> null
                            null -> baseMeta.logo
                            else -> customization?.logo
                        }
                    )
                }
                val context = LocalContext.current
                val genresString = remember(meta.genres) {
                    meta.genres.takeIf { it.isNotEmpty() }
                        ?.joinToString(" • ") { localizedGenreLabel(context, it) }
                }
                val yearString = remember(meta.releaseInfo) {
                    formatDetailYearRange(meta.releaseInfo)
                }
                val playEpisode: (Video) -> Unit = playEpisode@{ video ->
                    if (!playbackAvailability.canStream(meta.apiType, video.id, meta.id, video)) {
                        Toast.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@playEpisode
                    }
                    val premiere = episodeLocalPremiereInstant(video.released)
                    val openStreams = if (premiere?.isAfter(java.time.Instant.now()) == true) {
                        onPlayManuallyClick
                    } else {
                        onPlayClick
                    }
                    openStreams(
                        video.id,
                        meta.apiType,
                        meta.id,
                        meta.name,
                        video.thumbnail ?: meta.poster,
                        meta.backdropUrl,
                        meta.logo,
                        video.season,
                        video.episode,
                        video.title,
                        genresString,
                        null,
                        video.runtime,
                        meta.resolveContentLanguage(),
                        video.thumbnail
                    )
                }
                val playEpisodeManually: (Video) -> Unit = playEpisodeManually@{ video ->
                    if (!playbackAvailability.canStream(meta.apiType, video.id, meta.id, video)) {
                        Toast.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@playEpisodeManually
                    }
                    onPlayManuallyClick(
                        video.id,
                        meta.apiType,
                        meta.id,
                        meta.name,
                        video.thumbnail ?: meta.poster,
                        meta.backdropUrl,
                        meta.logo,
                        video.season,
                        video.episode,
                        video.title,
                        genresString,
                        null,
                        video.runtime,
                        meta.resolveContentLanguage(),
                        video.thumbnail
                    )
                }
                val playTitle: (String) -> Unit = playTitle@{ videoId ->
                    if (!playbackAvailability.canStream(meta.apiType, videoId, meta.id)) {
                        Toast.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@playTitle
                    }
                    onPlayClick(
                        videoId,
                        meta.apiType,
                        meta.id,
                        meta.name,
                        meta.poster,
                        meta.backdropUrl,
                        meta.logo,
                        null,
                        null,
                        null,
                        genresString,
                        yearString,
                        parseRuntimeMinutes(meta.runtime),
                        meta.resolveContentLanguage(),
                        null
                    )
                }
                val playTitleManually: (String) -> Unit = playTitleManually@{ videoId ->
                    if (!playbackAvailability.canStream(meta.apiType, videoId, meta.id)) {
                        Toast.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@playTitleManually
                    }
                    onPlayManuallyClick(
                        videoId,
                        meta.apiType,
                        meta.id,
                        meta.name,
                        meta.poster,
                        meta.backdropUrl,
                        meta.logo,
                        null,
                        null,
                        null,
                        genresString,
                        yearString,
                        parseRuntimeMinutes(meta.runtime),
                        meta.resolveContentLanguage(),
                        null
                    )
                }
                val isSeries = remember(meta.type, meta.videos) {
                    meta.type == ContentType.SERIES || meta.videos.isNotEmpty()
                }
                val playOnLoadVideo = remember(meta, uiState.nextToWatch, uiState.episodesForSeason) {
                    resolveHeroPlaybackVideo(
                        meta = meta,
                        nextToWatch = uiState.nextToWatch,
                        episodesForSeason = uiState.episodesForSeason
                    )
                }

                LaunchedEffect(
                    playOnLoad,
                    playOnLoadManually,
                    playOnLoadConsumed.value,
                    isSeries,
                    uiState.nextToWatch,
                    playOnLoadVideo?.id,
                    playbackAvailability
                ) {
                    if (!playOnLoad || playOnLoadConsumed.value || (isSeries && uiState.nextToWatch == null)) {
                        return@LaunchedEffect
                    }
                    if (!playbackAvailability.isLoaded) return@LaunchedEffect
                    playOnLoadConsumed.value = true
                    if (uiState.shufflePoolEmpty) {
                        playOnLoadReturnObserved.value = true
                        return@LaunchedEffect
                    }
                    if (!playbackAvailability.canStream(meta.apiType, playOnLoadVideo?.id ?: meta.id, meta.id, playOnLoadVideo)) {
                        playOnLoadReturnObserved.value = true
                        Toast.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@LaunchedEffect
                    }
                    playOnLoadHandoffDispatched.value = true
                    if (playOnLoadVideo != null) {
                        if (playOnLoadManually) {
                            playEpisodeManually(playOnLoadVideo)
                        } else {
                            playEpisode(playOnLoadVideo)
                        }
                    } else if (playOnLoadManually) {
                        playTitleManually(meta.id)
                    } else {
                        playTitle(meta.id)
                    }
                }

                if (suppressInitialPlayOnLoadContent) {
                    PlaybackHandoffBackdrop(backdropUrl = entryBackdropUrl.takeIf { decodedImage != null })
                    return@Box
                }
                if (playOnLoad && !playOnLoadReturnContentRevealed) {
                    PlaybackHandoffBackdrop(backdropUrl = entryBackdropUrl.takeIf { decodedImage != null })
                }
                val featuredAward by produceState<FeaturedDetailAward?>(null, baseMeta.id, baseMeta.apiType) {
                    value = try {
                        viewModel.detailAward(baseMeta)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                }
                if (detailReady) MetaDetailsContent(
                    modifier = Modifier.graphicsLayer {
                        alpha = playOnLoadReturnContentAlpha
                    },
                    entryRevealElapsed = entryReveal.asState(),
                    backdropRevealAlpha = revealBackdropAlpha,
                    showDetailElements = showDetailElements,
                    onDetailElementsPlaced = { detailElementsPlaced = true },
                    backdropPainter = backdropPainter,
                    resolvedBackdropUrl = entryBackdropUrl.takeIf { decodedImage != null },
                    fromHomeShelf = fromHomeShelf,
                    shelfBrowsing = shelfBrowsing,
                    sourcePlatform = sourcePlatform,
                    meta = meta,
                    animeCast = uiState.animeCast,
                    personalRating = customization?.rating,
                    featuredAward = featuredAward,
                    onRate = viewModel::rateDetail,
                    onLoadArtwork = { logo -> viewModel.detailArtwork(baseMeta, logo) },
                    onSetArtwork = viewModel::setDetailArtwork,
                    detailReturnEpisodeFocusRequest = DetailReturnEpisodeFocusRequest(
                        season = returnFocusSeason,
                        episode = returnFocusEpisode
                    ),
                    onDetailReturnEpisodeFocusConsumed = onReturnFocusConsumed,
                    lastFocusedEpisodeIdBySeason = viewModel.lastFocusedEpisodeIdBySeason,
                    heroRestoreToken = heroRestoreToken,
                    seasons = uiState.seasons,
                    selectedSeason = uiState.selectedSeason,
                    episodesForSeason = uiState.episodesForSeason,
                    isInLibrary = uiState.isInLibrary,
                    librarySourceMode = uiState.librarySourceMode,
                    nextToWatch = uiState.nextToWatch,
                    episodeProgressMap = uiState.episodeProgressMap,
                    watchedEpisodes = uiState.watchedEpisodes,
                    episodeWatchedPendingKeys = uiState.episodeWatchedPendingKeys,
                    blurUnwatchedEpisodes = uiState.blurUnwatchedEpisodes,
                    randomEpisodeEnabled = uiState.randomEpisodeEnabled,
                    episodeShuffle = uiState.episodeShuffle,
                    shufflePoolEmpty = uiState.shufflePoolEmpty,
                    onEpisodeShuffleChange = viewModel::setEpisodeShuffle,
                    isMovieWatched = uiState.isMovieWatched,
                    isMovieWatchedPending = uiState.isMovieWatchedPending,
                    moreLikeThis = uiState.moreLikeThis,
                    posterCardCornerRadiusDp = posterCardCornerRadiusDp,
                    collection = uiState.collection,
                    collectionName = uiState.collectionName,
                    relatedWatchedStatus = uiState.relatedWatchedStatus,
                    mdbListRatings = uiState.mdbListRatings,
                    mdbListRatingOrder = uiState.mdbListRatingOrder,
                    isMdbListRatingsActive = uiState.isMdbListRatingsActive,
                    comments = uiState.comments,
                    commentsCurrentPage = uiState.commentsCurrentPage,
                    commentsPageCount = uiState.commentsPageCount,
                    isCommentsLoading = uiState.isCommentsLoading,
                    isCommentsLoadingMore = uiState.isCommentsLoadingMore,
                    commentsError = uiState.commentsError,
                    shouldShowCommentsSection = uiState.shouldShowCommentsSection,
                    commentsMode = uiState.commentsMode,
                    commentsEpisodeTarget = uiState.commentsEpisodeTarget,
                    selectedComment = uiState.selectedComment,
                    onSeasonSelected = { viewModel.onEvent(MetaDetailsEvent.OnSeasonSelected(it)) },
                    onEpisodeClick = playEpisode,
                    onEpisodeManualPlayClick = playEpisodeManually,
                    onPlayClick = playTitle,
                    onPlayManuallyClick = playTitleManually,
                    onEpisodeStartFromBeginningClick = onEpisodeStartFromBeginningClick@{ video ->
                        if (!playbackAvailability.canStream(meta.apiType, video.id, meta.id, video)) {
                            Toast.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                            return@onEpisodeStartFromBeginningClick
                        }
                        onPlayStartFromBeginningClick(
                            video.id,
                            meta.apiType,
                            meta.id,
                            meta.name,
                            video.thumbnail ?: meta.poster,
                            meta.backdropUrl,
                            meta.logo,
                            video.season,
                            video.episode,
                            video.title,
                            genresString,
                            null,
                            video.runtime,
                            meta.resolveContentLanguage(),
                            video.thumbnail
                        )
                    },
                    onPlayStartFromBeginningClick = onPlayStartFromBeginningClick@{ videoId ->
                        if (!playbackAvailability.canStream(meta.apiType, videoId, meta.id)) {
                            Toast.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                            return@onPlayStartFromBeginningClick
                        }
                        onPlayStartFromBeginningClick(
                            videoId,
                            meta.apiType,
                            meta.id,
                            meta.name,
                            meta.poster,
                            meta.backdropUrl,
                            meta.logo,
                            null,
                            null,
                            null,
                            genresString,
                            yearString,
                            null,
                            meta.resolveContentLanguage(),
                            null
                        )
                    },
                    showManualPlayOption = effectiveAutoplayEnabled,
                    onPlayButtonFocused = { viewModel.onEvent(MetaDetailsEvent.OnPlayButtonFocused) },
                    onToggleLibrary = { viewModel.onEvent(MetaDetailsEvent.OnToggleLibrary) },
                    onToggleMovieWatched = { viewModel.onEvent(MetaDetailsEvent.OnToggleMovieWatched) },
                    onToggleWholeSeries = viewModel::setWholeSeriesWatched,
                    onMarkPreviousEpisodesUnwatched = viewModel::markPreviousEpisodesUnwatched,
                    onToggleEpisodeWatched = { video ->
                        viewModel.onEvent(MetaDetailsEvent.OnToggleEpisodeWatched(video))
                    },
                    onMarkSeasonWatched = { season ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkSeasonWatched(season))
                    },
                    onMarkSeasonUnwatched = { season ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkSeasonUnwatched(season))
                    },
                    onMarkPreviousEpisodesWatched = { video ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkPreviousEpisodesWatched(video))
                    },
                    onMarkPreviousSeasonsWatched = { season ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkPreviousSeasonsWatched(season))
                    },
                    isSeasonFullyWatched = { season ->
                        viewModel.isSeasonFullyWatched(season)
                    },
                    trailerUrl = uiState.trailerUrl,
                    trailerAudioUrl = uiState.trailerAudioUrl,
                    isTrailerPlaying = uiState.isTrailerPlaying,
                    isBackgroundTrailerPlaying = uiState.isBackgroundTrailerPlaying,
                    pauseBackgroundTrailerOnScroll = uiState.pauseBackgroundTrailerOnScroll,
                    isTrailerPaused = isTrailerPaused,
                    showTrailerControls = uiState.showTrailerControls,
                    hideLogoDuringTrailer = uiState.hideLogoDuringTrailer,
                    trailerButtonEnabled = uiState.trailerButtonEnabled,
                    isSharedTrailerOverlayVisible = uiState.isSharedTrailerOverlayVisible,
                    isSharedTrailerLoading = uiState.isSharedTrailerLoading,
                    sharedTrailerUrl = uiState.sharedTrailerUrl,
                    sharedTrailerAudioUrl = uiState.sharedTrailerAudioUrl,
                    sharedTrailerErrorMessage = uiState.sharedTrailerErrorMessage,
                    selectedSharedTrailer = uiState.selectedSharedTrailer,
                    trailerSeekToken = trailerSeekToken,
                    trailerSeekDeltaMs = trailerSeekDeltaMs,
                    onTrailerControlKey = { keyCode, action, repeatCount ->
                        if (!uiState.showTrailerControls || !uiState.isTrailerPlaying) {
                            false
                        } else if (action != KeyEvent.ACTION_DOWN) {
                            false
                        } else {
                            val seekStepMs = when {
                                repeatCount >= 12 -> 12_000L
                                repeatCount >= 6 -> 8_000L
                                repeatCount >= 2 -> 5_000L
                                else -> 3_000L
                            }
                            when (keyCode) {
                                KeyEvent.KEYCODE_DPAD_CENTER,
                                KeyEvent.KEYCODE_ENTER,
                                KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                    isTrailerPaused = !isTrailerPaused
                                    trailerSeekOverlayVisible = true
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                    isTrailerPaused = !isTrailerPaused
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                    isTrailerPaused = true
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                    isTrailerPaused = false
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_UP -> {
                                    trailerSeekOverlayVisible = true
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    trailerSeekOverlayVisible = false
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_LEFT -> {
                                    trailerSeekDeltaMs = -seekStepMs
                                    trailerSeekToken += 1
                                    trailerSeekOverlayVisible = true
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    trailerSeekDeltaMs = seekStepMs
                                    trailerSeekToken += 1
                                    trailerSeekOverlayVisible = true
                                    true
                                }
                                else -> false
                            }
                        }
                    },
                    onTrailerProgressChanged = onTrailerProgressChanged,
                    onTrailerEnded = {
                        restorePlayFocusAfterTrailerBackToken += 1
                        isTrailerPaused = false
                        viewModel.onEvent(MetaDetailsEvent.OnTrailerEnded)
                    },
                    onTrailerButtonClick = { viewModel.onEvent(MetaDetailsEvent.OnTrailerButtonClick) },
                    onSharedTrailerSelected = { viewModel.onEvent(MetaDetailsEvent.OnSharedTrailerSelected(it)) },
                    onDismissSharedTrailer = { viewModel.onEvent(MetaDetailsEvent.OnDismissSharedTrailer) },
                    onRetrySharedTrailer = { viewModel.onEvent(MetaDetailsEvent.OnRetrySharedTrailer) },
                    onRetryComments = { viewModel.onEvent(MetaDetailsEvent.OnRetryComments) },
                    onLoadMoreComments = { viewModel.onEvent(MetaDetailsEvent.OnLoadMoreComments) },
                    onCommentsModeSelected = { viewModel.onEvent(MetaDetailsEvent.OnCommentsModeSelected(it)) },
                    onCommentsEpisodeSelected = { viewModel.onEvent(MetaDetailsEvent.OnCommentsEpisodeSelected(it)) },
                    onCommentClick = {
                        commentOverlayDirection = 0
                        viewModel.onEvent(MetaDetailsEvent.OnCommentSelected(it))
                    },
                    onShowPreviousComment = {
                        commentOverlayDirection = -1
                        viewModel.onEvent(MetaDetailsEvent.OnAdvanceCommentOverlay(direction = -1))
                    },
                    onShowNextComment = {
                        commentOverlayDirection = 1
                        viewModel.onEvent(MetaDetailsEvent.OnAdvanceCommentOverlay(direction = 1))
                    },
                    onDismissCommentOverlay = {
                        commentOverlayDirection = 0
                        viewModel.onEvent(MetaDetailsEvent.OnDismissCommentOverlay)
                    },
                    commentOverlayDirection = commentOverlayDirection,
                    restorePlayFocusAfterTrailerBackToken = restorePlayFocusAfterTrailerBackToken,
                    onPlayFocusAfterTrailerRestored = { restorePlayFocusAfterTrailerBackToken = 0 },
                    restoreSharedTrailerFocusToken = restoreSharedTrailerFocusToken,
                    onSharedTrailerFocusRestored = { restoreSharedTrailerFocusToken = 0 },
                    onNavigateToCastDetail = onNavigateToCastDetail,
                    onNavigateToTmdbEntityBrowse = onNavigateToTmdbEntityBrowse,
                    onNavigateToDetail = onNavigateToDetail,
                    onPosterLongPress = { item, anchor -> viewModel.posterOptions.show(item, null, anchor) }
                )
            }
        }

        if (showDetailElements && uiState.showListPicker) {
            val nuvioListTab = LibraryListTab(
                key = LOCAL_LIBRARY_LIST_KEY,
                title = stringResource(R.string.trakt_library_source_nuvio),
                type = LibraryListTab.Type.WATCHLIST
            )
            val contentType = uiState.meta?.apiType?.lowercase().orEmpty()
            val providerTabs = uiState.libraryListTabs.filter { tab ->
                tab.supportsMembershipFor(contentType)
            }
            val combinedTabs = listOf(nuvioListTab) + providerTabs
            LibraryListPickerDialog(
                title = uiState.meta?.name ?: stringResource(R.string.detail_lists_fallback),
                tabs = combinedTabs,
                membership = uiState.pickerMembership,
                isPending = uiState.pickerPending,
                error = uiState.pickerError,
                onToggle = { key ->
                    viewModel.onEvent(MetaDetailsEvent.OnPickerMembershipToggled(key))
                },
                onSave = { viewModel.onEvent(MetaDetailsEvent.OnPickerSave) },
                onDismiss = { viewModel.onEvent(MetaDetailsEvent.OnPickerDismiss) }
            )
        }

        if (showDetailElements && uiState.removalConfirmations.isNotEmpty()) {
            TrackingRemovalConfirmationDialog(
                itemTitle = uiState.meta?.name.orEmpty(),
                confirmations = uiState.removalConfirmations,
                isPending = uiState.pickerPending || uiState.defaultLibraryTogglePending,
                onConfirm = { viewModel.onEvent(MetaDetailsEvent.OnRemovalConfirmed) },
                onDismiss = { viewModel.onEvent(MetaDetailsEvent.OnRemovalCancelled) }
            )
        }

        val message = uiState.userMessage
        if (!message.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = NuvioTheme.spacing.xl)
                    .background(
                        color = if (uiState.userMessageIsError) {
                            Color(0xFF5A1C1C)
                        } else {
                            NuvioTheme.colors.BackgroundElevated
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NuvioTheme.colors.TextPrimary
                )
            }
        }

        if (showDetailElements && uiState.isTrailerPlaying && uiState.showTrailerControls) {
            // This surface exists only to capture remote keys (back/play/pause/seek) while the
            // trailer is playing, so it has no visible label of its own to announce.
            val trailerControlsDescription = stringResource(R.string.cd_trailer_controls)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(trailerControllerFocusRequester)
                    .focusable()
                    .semantics { contentDescription = trailerControlsDescription }
            )
        }

        TrailerSeekOverlayHost(
            visible = showDetailElements && uiState.isTrailerPlaying && uiState.showTrailerControls && trailerSeekOverlayVisible,
            overlayState = trailerSeekOverlayState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    LaunchedEffect(trailerSeekOverlayVisible, uiState.isTrailerPlaying, uiState.showTrailerControls, trailerSeekToken) {
        if (trailerSeekOverlayVisible && uiState.isTrailerPlaying && uiState.showTrailerControls) {
            delay(3000)
            trailerSeekOverlayVisible = false
        }
    }

    LaunchedEffect(uiState.isTrailerPlaying, uiState.showTrailerControls) {
        if (!uiState.isTrailerPlaying || !uiState.showTrailerControls) {
            trailerSeekOverlayVisible = false
        }
    }

    val posterOptionsState by viewModel.posterOptions.state.collectAsStateWithLifecycle()
    com.nuvio.tv.ui.components.posteroptions.PosterOptionsHost(
        state = posterOptionsState,
        controller = viewModel.posterOptions,
        contextual = true,
        onNavigateToDetail = { id, type, addonBaseUrl ->
            onNavigateToDetail(id, type, addonBaseUrl.takeIf { it.isNotBlank() })
        }
    )
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun MetaDetailsContent(
    modifier: Modifier = Modifier,
    entryRevealElapsed: State<Float>,
    backdropRevealAlpha: State<Float>? = null,
    showDetailElements: Boolean,
    onDetailElementsPlaced: () -> Unit,
    backdropPainter: Painter?,
    resolvedBackdropUrl: String?,
    fromHomeShelf: Boolean,
    shelfBrowsing: Boolean,
    sourcePlatform: com.nuvio.tv.domain.model.StreamingPlatform?,
    meta: Meta,
    animeCast: List<MetaCastMember>?,
    personalRating: Int?,
    featuredAward: FeaturedDetailAward?,
    onRate: (Int) -> Unit,
    onLoadArtwork: suspend (Boolean) -> List<String>,
    onSetArtwork: (Boolean, String?) -> Unit,
    detailReturnEpisodeFocusRequest: DetailReturnEpisodeFocusRequest? = null,
    onDetailReturnEpisodeFocusConsumed: () -> Unit,
    lastFocusedEpisodeIdBySeason: MutableMap<Int, String>,
    heroRestoreToken: Int = 0,
    seasons: List<Int>,
    selectedSeason: Int,
    episodesForSeason: List<Video>,
    isInLibrary: Boolean,
    librarySourceMode: LibrarySourceMode,
    nextToWatch: NextToWatch?,
    episodeProgressMap: Map<Pair<Int, Int>, WatchProgress>,
    watchedEpisodes: Set<Pair<Int, Int>>,
    episodeWatchedPendingKeys: Set<String>,
    blurUnwatchedEpisodes: Boolean,
    randomEpisodeEnabled: Boolean,
    episodeShuffle: com.nuvio.tv.domain.model.EpisodeShuffleSettings,
    shufflePoolEmpty: Boolean,
    onEpisodeShuffleChange: suspend (com.nuvio.tv.domain.model.EpisodeShuffleSettings) -> Boolean,
    isMovieWatched: Boolean,
    isMovieWatchedPending: Boolean,
    moreLikeThis: List<MetaPreview>,
    posterCardCornerRadiusDp: Int = 12,
    collection: List<MetaPreview>,
    collectionName: String?,
    relatedWatchedStatus: Map<String, Boolean> = emptyMap(),
    mdbListRatings: MDBListRatings?,
    mdbListRatingOrder: List<String> = com.nuvio.tv.domain.model.MDBListSettings.DEFAULT_RATING_ORDER,
    isMdbListRatingsActive: Boolean,
    comments: List<TraktCommentReview>,
    commentsCurrentPage: Int,
    commentsPageCount: Int,
    isCommentsLoading: Boolean,
    isCommentsLoadingMore: Boolean,
    commentsError: String?,
    shouldShowCommentsSection: Boolean,
    commentsMode: CommentsMode,
    commentsEpisodeTarget: Video?,
    selectedComment: TraktCommentReview?,
    onSeasonSelected: (Int) -> Unit,
    onEpisodeClick: (Video) -> Unit,
    onEpisodeManualPlayClick: (Video) -> Unit,
    onEpisodeStartFromBeginningClick: (Video) -> Unit = {},
    onPlayClick: (String) -> Unit,
    onPlayManuallyClick: (String) -> Unit,
    onPlayStartFromBeginningClick: (String) -> Unit = {},
    showManualPlayOption: Boolean,
    onPlayButtonFocused: () -> Unit,
    onToggleLibrary: () -> Unit,
    onToggleMovieWatched: () -> Unit,
    onToggleWholeSeries: (Boolean) -> Unit,
    onToggleEpisodeWatched: (Video) -> Unit,
    onMarkSeasonWatched: (Int) -> Unit,
    onMarkSeasonUnwatched: (Int) -> Unit,
    onMarkPreviousEpisodesWatched: (Video) -> Unit,
    onMarkPreviousEpisodesUnwatched: (Video) -> Unit,
    onMarkPreviousSeasonsWatched: (Int) -> Unit,
    isSeasonFullyWatched: (Int) -> Boolean,
    trailerUrl: String?,
    trailerAudioUrl: String?,
    isTrailerPlaying: Boolean,
    isBackgroundTrailerPlaying: Boolean,
    pauseBackgroundTrailerOnScroll: Boolean,
    isTrailerPaused: Boolean = false,
    showTrailerControls: Boolean,
    hideLogoDuringTrailer: Boolean,
    trailerButtonEnabled: Boolean,
    isSharedTrailerOverlayVisible: Boolean,
    isSharedTrailerLoading: Boolean,
    sharedTrailerUrl: String?,
    sharedTrailerAudioUrl: String?,
    sharedTrailerErrorMessage: String?,
    selectedSharedTrailer: MetaTrailer?,
    trailerSeekToken: Int,
    trailerSeekDeltaMs: Long,
    onTrailerControlKey: (keyCode: Int, action: Int, repeatCount: Int) -> Boolean,
    onTrailerProgressChanged: (Long, Long) -> Unit,
    onTrailerEnded: () -> Unit,
    onTrailerButtonClick: () -> Unit,
    onSharedTrailerSelected: (MetaTrailer) -> Unit,
    onDismissSharedTrailer: () -> Unit,
    onRetrySharedTrailer: () -> Unit,
    onRetryComments: () -> Unit,
    onLoadMoreComments: () -> Unit,
    onCommentsModeSelected: (CommentsMode) -> Unit,
    onCommentsEpisodeSelected: (Video) -> Unit,
    onCommentClick: (TraktCommentReview) -> Unit,
    onShowPreviousComment: () -> Unit,
    onShowNextComment: () -> Unit,
    onDismissCommentOverlay: () -> Unit,
    commentOverlayDirection: Int,
    restorePlayFocusAfterTrailerBackToken: Int,
    onPlayFocusAfterTrailerRestored: () -> Unit,
    restoreSharedTrailerFocusToken: Int,
    onSharedTrailerFocusRestored: () -> Unit,
    onNavigateToCastDetail: (Int, String, Boolean, String?, String?) -> Unit = { _, _, _, _, _ -> },
    onNavigateToTmdbEntityBrowse: (entityKind: String, entityId: Int, entityName: String, sourceType: String) -> Unit = { _, _, _, _ -> },
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit = { _, _, _ -> },
    onPosterLongPress: (MetaPreview, Rect?) -> Unit = { _, _ -> }
) {
    val playbackAvailability = LocalPlaybackAvailability.current
    val canLoadMoreComments = commentsCurrentPage in 1 until commentsPageCount
    val selectedCommentIndex = remember(comments, selectedComment?.id) {
        selectedComment?.let { review -> comments.indexOfFirst { it.id == review.id } } ?: -1
    }
    val isSeries = remember(meta.type, meta.videos) {
        meta.type == ContentType.SERIES || meta.videos.isNotEmpty()
    }
    val defaultSeriesVideo = remember(meta.behaviorHints?.defaultVideoId, meta.videos) {
        val defaultVideoId = meta.behaviorHints?.defaultVideoId
        meta.videos.firstOrNull { it.id == defaultVideoId && it.available != false }
    }
    val heroVideo = remember(meta, nextToWatch, episodesForSeason) {
        resolveHeroPlaybackVideo(
            meta = meta,
            nextToWatch = nextToWatch,
            episodesForSeason = episodesForSeason
        )
    }
    val isPlayEnabled = playbackAvailability.canStream(meta.apiType, heroVideo?.id ?: meta.id, meta.id, heroVideo)
    val canPlayEpisode = remember(playbackAvailability, meta.apiType, meta.id) {
        { video: Video -> playbackAvailability.canStream(meta.apiType, video.id, meta.id, video) }
    }
    val layout = currentBigPictureDetailLayout()
    val configuration = LocalConfiguration.current
    val localDensity = LocalDensity.current
    val regularSeasons = remember(seasons) { seasons.filter { it > 0 } }
    val mainSeasons = regularSeasons.ifEmpty { seasons }
    val mainSeason = selectedSeason.takeIf { it in mainSeasons } ?: mainSeasons.firstOrNull() ?: selectedSeason
    val showEpisodesRow = isSeries && mainSeasons.isNotEmpty()
    val showSeasonTabs = showEpisodesRow && mainSeasons.size > 1
    val showSingleSeasonTitle = showEpisodesRow && !showSeasonTabs && !meta.apiType.equals("other", ignoreCase = true)
    val episodesItemIndex = if (showSeasonTabs || showSingleSeasonTitle) 3 else 2
    val hasSeparateSpecials = showEpisodesRow && regularSeasons.isNotEmpty() && 0 in seasons
    val visibleEpisodeSeasons = when {
        hasSeparateSpecials -> listOf(mainSeason, 0)
        showEpisodesRow -> listOf(mainSeason)
        else -> emptyList()
    }
    val episodeRows = remember(meta, visibleEpisodeSeasons, selectedSeason, episodesForSeason) {
        visibleEpisodeSeasons.associateWith { season ->
            if (season == selectedSeason) episodesForSeason
            else meta.videos.filter { it.season == season }.sortedBy { it.episode }
        }
    }
    val nestedPrefetchStrategy = remember { LazyListPrefetchStrategy(nestedPrefetchItemCount = 2) }
    val detailCacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.35f, behindFraction = 0.35f)
    }
    val listState = rememberLazyListState(cacheWindow = detailCacheWindow)
    val castRowListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val moreLikeThisListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val trailerListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val collectionListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val commentsListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val networkLogosListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val productionLogosListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    var lastFocusedCastKey by rememberSaveable(meta.id) { mutableStateOf<String?>(null) }
    var lastFocusedMoreLikeItemId by rememberSaveable(meta.id) { mutableStateOf<String?>(null) }
    var lastFocusedTrailerId by rememberSaveable(meta.id) { mutableStateOf<String?>(null) }
    var lastFocusedCollectionItemId by rememberSaveable(meta.id) { mutableStateOf<String?>(null) }
    var focusedDetailRowKey by remember(meta.id) { mutableStateOf<String?>(null) }
    var movingBetweenDetailZones by remember(meta.id) { mutableStateOf(false) }
    var detailZoneMoveJob by remember(meta.id) { mutableStateOf<Job?>(null) }
    var pendingMovieShelfAdvance by remember(meta.id) { mutableStateOf(false) }
    var detailRowMoveJob by remember(meta.id) { mutableStateOf<Job?>(null) }
    var detailRowTarget by remember(meta.id) { mutableStateOf<FocusRequester?>(null) }
    var movieDetailScrollZone by remember(meta.id) { mutableStateOf(DetailScrollZone.HERO) }
    fun updateFocusedDetailRow(key: String, hasFocus: Boolean) {
        if (hasFocus) {
            focusedDetailRowKey = key
            if (!isSeries && movieDetailScrollZone != DetailScrollZone.ENTERING_CONTENT &&
                movieDetailScrollZone != DetailScrollZone.EXITING_TO_HERO
            ) {
                movieDetailScrollZone = DetailScrollZone.CONTENT
            }
        } else if (focusedDetailRowKey == key) {
            focusedDetailRowKey = null
        }
    }
    var lastFocusedNetworkCompanyId by rememberSaveable(meta.id) { mutableStateOf<Int?>(null) }
    var lastFocusedProductionCompanyId by rememberSaveable(meta.id) { mutableStateOf<Int?>(null) }
    var savedRestoreScrollIndex by rememberSaveable(meta.id) { mutableIntStateOf(-1) }
    var savedRestoreScrollOffset by rememberSaveable(meta.id) { mutableIntStateOf(0) }
    var detailFastScrolling by remember { mutableStateOf(false) }
    var detailFastScrollToken by remember { mutableIntStateOf(0) }
    val detailFastScrollingState = rememberUpdatedState(detailFastScrolling)
    // Suppress auto-scroll when hero buttons get focus
    val heroNoScrollResponder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
            override suspend fun bringChildIntoView(localRect: () -> Rect?) { }
        }
    }
    val selectedSeasonFocusRequester = remember { FocusRequester() }
    val heroPlayButtonFocusRequester = remember { FocusRequester() }
    val castSectionFocusRequester = remember { FocusRequester() }
    val moreLikeSectionFocusRequester = remember { FocusRequester() }
    val trailerSectionFocusRequester = remember { FocusRequester() }
    val collectionSectionFocusRequester = remember { FocusRequester() }
    val commentsTitleModeFocusRequester = remember { FocusRequester() }
    val commentsEpisodeModeFocusRequester = remember { FocusRequester() }
    val commentsRowEntryFocusRequester = remember { FocusRequester() }
    val networkSectionFocusRequester = remember { FocusRequester() }
    val productionSectionFocusRequester = remember { FocusRequester() }
    var pendingRestoreType by rememberSaveable { mutableStateOf<RestoreTarget?>(null) }
    var pendingRestoreEpisodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRestoreCastPersonId by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingRestoreMoreLikeItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRestoreCollectionItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRestoreCompanyId by rememberSaveable { mutableStateOf<Int?>(null) }
    var restoreFocusToken by rememberSaveable { mutableIntStateOf(0) }
    var commentsEntryFocusToken by rememberSaveable { mutableIntStateOf(0) }
    var companyRestoreToken by rememberSaveable { mutableIntStateOf(0) }
    var restoreOnNextResume by rememberSaveable { mutableStateOf(false) }
    var consumeReturnEpisodeFocusOnClear by rememberSaveable(meta.id) { mutableStateOf(false) }
    var initialHeroFocusRequested by rememberSaveable(meta.id) { mutableStateOf(false) }
    var showHeroPlayOptionsDialog by rememberSaveable(meta.id) { mutableStateOf(false) }
    var showSynopsisOverlay by rememberSaveable(meta.id) { mutableStateOf(false) }
    var synopsisReturnFocus by remember(meta.id) { mutableStateOf<FocusRequester?>(null) }
    var showRandomEpisodeOverlay by rememberSaveable(meta.id) { mutableStateOf(false) }
    var randomEpisodePlaybackPending by rememberSaveable(meta.id) { mutableStateOf(false) }
    var stoppingShuffle by remember(meta.id) { mutableStateOf(false) }
    val showRandomEpisodeButton = remember(randomEpisodeEnabled, isSeries, meta.videos, episodeShuffle.enabled) {
        randomEpisodeEnabled && isSeries && (episodeShuffle.enabled || meta.videos.any {
            (it.season ?: 0) > 0 && (it.episode ?: 0) > 0
        })
    }
    LaunchedEffect(showRandomEpisodeButton) {
        if (!showRandomEpisodeButton) showRandomEpisodeOverlay = false
    }
    var lastReturnFocusRestoreId by rememberSaveable(
        meta.id,
        detailReturnEpisodeFocusRequest?.season,
        detailReturnEpisodeFocusRequest?.episode
    ) {
        mutableStateOf<String?>(null)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val artworkContext = LocalContext.current
    var artworkPrimeJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val childClosedEpoch = LocalDetailChildClosedEpoch.current
    val suppressRestoreBringIntoView =
        pendingRestoreType == RestoreTarget.EPISODE ||
            pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK ||
            pendingRestoreType == RestoreTarget.CAST_MEMBER ||
            pendingRestoreType == RestoreTarget.MORE_LIKE_THIS ||
            pendingRestoreType == RestoreTarget.COLLECTION
    val restoreNoScrollBringIntoViewSpec = remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float = 0f
        }
    }
    val detailPageBringIntoViewSpec = remember(meta.id) {
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        object : BringIntoViewSpec {
            override val scrollAnimationSpec = verticalFocusScrollAnimation

            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float {
                if (detailFastScrollingState.value || movingBetweenDetailZones ||
                    detailRowMoveJob?.isActive == true
                ) return 0f
                return detailScrollDistanceToFit(offset, size, containerSize)
            }
        }
    }
    var lastDetailDpadKey by rememberSaveable(meta.id) { mutableIntStateOf(0) }
    val detailRowStayVerticalResponder = remember(meta.id) {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect {
                val stayVertical = pendingRestoreType == RestoreTarget.EPISODE ||
                    lastDetailDpadKey == KeyEvent.KEYCODE_DPAD_LEFT ||
                    lastDetailDpadKey == KeyEvent.KEYCODE_DPAD_RIGHT
                return if (stayVertical) {
                    Rect(localRect.left, 0f, localRect.right, 0f)
                } else {
                    localRect
                }
            }

            override suspend fun bringChildIntoView(localRect: () -> Rect?) { }
        }
    }

    fun capturePageScroll() {
        savedRestoreScrollIndex = listState.firstVisibleItemIndex
        savedRestoreScrollOffset = listState.firstVisibleItemScrollOffset
    }

    suspend fun animateDetailScrollTo(index: Int, offset: Int) {
        if (index < 0) return
        val currentIndex = listState.firstVisibleItemIndex
        val currentOffset = listState.firstVisibleItemScrollOffset
        if (currentIndex == index) {
            val delta = (offset - currentOffset).toFloat()
            if (kotlin.math.abs(delta) > 1f) {
                listState.animateScrollBy(delta, NuvioMotion.slowTween())
            }
            return
        }
        listState.animateScrollToItem(index, offset)
    }

    fun clearPendingRestore() {
        savedRestoreScrollIndex = -1
        savedRestoreScrollOffset = 0
        val shouldConsumeReturnFocus = consumeReturnEpisodeFocusOnClear
        pendingRestoreType = null
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
        restoreFocusToken = 0
        companyRestoreToken = 0
        restoreOnNextResume = false
        consumeReturnEpisodeFocusOnClear = false
        if (shouldConsumeReturnFocus) {
            onDetailReturnEpisodeFocusConsumed()
        }
    }

    fun markHeroRestore() {
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        pendingRestoreType = RestoreTarget.HERO
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
    }

    fun markEpisodeRestore(episodeId: String, restoreOnResume: Boolean = true) {
        restoreOnNextResume = restoreOnResume &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        restoreFocusToken = 0
        pendingRestoreType = RestoreTarget.EPISODE
        pendingRestoreEpisodeId = episodeId
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
    }

    fun markCastMemberRestore(personId: Int) {
        capturePageScroll()
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        restoreFocusToken = 0
        pendingRestoreType = RestoreTarget.CAST_MEMBER
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = personId
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
    }

    fun markMoreLikeThisRestore(itemId: String) {
        capturePageScroll()
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        restoreFocusToken = 0
        pendingRestoreType = RestoreTarget.MORE_LIKE_THIS
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = itemId
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
    }

    fun markCollectionRestore(itemId: String) {
        capturePageScroll()
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        restoreFocusToken = 0
        pendingRestoreType = RestoreTarget.COLLECTION
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = itemId
        pendingRestoreCompanyId = null
    }

    fun markCompanyRestore(companyId: Int) {
        capturePageScroll()
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        pendingRestoreType = RestoreTarget.COMPANY_OR_NETWORK
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = companyId
    }

    LaunchedEffect(heroRestoreToken) {
        if (heroRestoreToken > 0) {
            markHeroRestore()
            restoreFocusToken += 1
        }
    }

    val childOverlayVisible = LocalDetailChildOverlayVisible.current
    fun launchPendingFocusRestore() {
        if (childOverlayVisible) return
        if (!restoreOnNextResume || pendingRestoreType == null) return
        restoreOnNextResume = false
        val index = savedRestoreScrollIndex
        val offset = savedRestoreScrollOffset
        val bumpCompany = pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK
        coroutineScope.launch {
            if (index >= 0) {
                animateDetailScrollTo(index, offset)
            }
            if (bumpCompany) {
                companyRestoreToken += 1
            }
            restoreFocusToken += 1
        }
    }

    LaunchedEffect(childClosedEpoch, childOverlayVisible) {
        if (childClosedEpoch > 0 && !childOverlayVisible) {
            launchPendingFocusRestore()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                randomEpisodePlaybackPending = false
                launchPendingFocusRestore()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var lastCastRowMetaId by remember { mutableStateOf(meta.id) }
    LaunchedEffect(meta.id) {
        if (lastCastRowMetaId == meta.id) return@LaunchedEffect
        lastCastRowMetaId = meta.id
        if (castRowListState.firstVisibleItemIndex != 0 ||
            castRowListState.firstVisibleItemScrollOffset != 0
        ) {
            castRowListState.scrollToItem(0)
        }
        if (moreLikeThisListState.firstVisibleItemIndex != 0 ||
            moreLikeThisListState.firstVisibleItemScrollOffset != 0
        ) {
            moreLikeThisListState.scrollToItem(0)
        }
        if (collectionListState.firstVisibleItemIndex != 0 ||
            collectionListState.firstVisibleItemScrollOffset != 0
        ) {
            collectionListState.scrollToItem(0)
        }
        if (commentsListState.firstVisibleItemIndex != 0 ||
            commentsListState.firstVisibleItemScrollOffset != 0
        ) {
            commentsListState.scrollToItem(0)
        }
    }

    LaunchedEffect(
        pendingRestoreType,
        pendingRestoreEpisodeId,
        selectedSeason,
        seasons
    ) {
        if (pendingRestoreType != RestoreTarget.EPISODE) return@LaunchedEffect
        val episodeId = pendingRestoreEpisodeId ?: return@LaunchedEffect
        val targetSeason = meta.videos
            .firstOrNull { it.id == episodeId }
            ?.season
            ?.takeIf { it in seasons }
            ?: return@LaunchedEffect
        if (targetSeason != selectedSeason) {
            onSeasonSelected(targetSeason)
        }
    }

    LaunchedEffect(
        meta.id,
        detailReturnEpisodeFocusRequest?.season,
        detailReturnEpisodeFocusRequest?.episode,
        selectedSeason,
        nextToWatch?.nextSeason,
        nextToWatch?.nextVideoId,
        episodesForSeason.size,
        episodesForSeason.firstOrNull()?.id,
        meta.videos.size
    ) {
        if (!isSeries) {
            return@LaunchedEffect
        }
        val request = detailReturnEpisodeFocusRequest
        if (request?.season == null || request.episode == null) {
            return@LaunchedEffect
        }
        val targetEpisode = resolveDetailReturnEpisodeFocusTarget(
            meta = meta,
            request = request
        )
        if (targetEpisode == null) {
            initialHeroFocusRequested = true
            return@LaunchedEffect
        }
        if (episodesForSeason.isEmpty()) {
            initialHeroFocusRequested = true
            return@LaunchedEffect
        }

        suspend fun applyReturnFocusStep(step: ReturnFocusStep) {
            when (step) {
                ReturnFocusStep.WaitForSeasonAdvance -> {
                    delay(RETURN_FOCUS_SEASON_ADVANCE_WAIT_MS)
                    // If nextToWatch advanced, this effect is cancelled and restarted.
                    // Otherwise fall through with the same snapshot as a fallback restore.
                    applyReturnFocusStep(
                        resolveReturnFocusStep(
                            playedSeason = targetEpisode.season,
                            playedEpisode = targetEpisode.episode,
                            selectedSeason = selectedSeason,
                            nextSeason = nextToWatch?.nextSeason,
                            availableSeasons = seasons,
                            allVideos = meta.videos,
                            requestedEpisodeId = targetEpisode.id,
                            episodesForSeason = episodesForSeason,
                            nextVideoId = nextToWatch?.nextVideoId,
                            alreadyRestoredId = lastReturnFocusRestoreId,
                            hasWaitedForSeasonAdvance = true
                        )
                    )
                }
                is ReturnFocusStep.SelectSeason -> {
                    onSeasonSelected(step.season)
                }
                is ReturnFocusStep.RestoreEpisode -> {
                    lastReturnFocusRestoreId = step.episodeId
                    // Prevent the default hero autofocus from stealing focus after the episode restore completes.
                    initialHeroFocusRequested = true
                    consumeReturnEpisodeFocusOnClear = step.consumeRequest
                    markEpisodeRestore(step.episodeId, restoreOnResume = false)
                    if (seasons.isNotEmpty()) {
                        // Ensure the episodes row is composed before requesting focus on a card.
                        val targetIndex = if (targetEpisode.season == 0 && hasSeparateSpecials) {
                            episodesItemIndex + 1
                        } else {
                            DETAIL_CONTENT_HEADER_INDEX
                        }
                        listState.scrollToItem(targetIndex)
                    }
                    restoreFocusToken += 1
                }
                ReturnFocusStep.Idle -> Unit
            }
        }

        applyReturnFocusStep(
            resolveReturnFocusStep(
                playedSeason = targetEpisode.season,
                playedEpisode = targetEpisode.episode,
                selectedSeason = selectedSeason,
                nextSeason = nextToWatch?.nextSeason,
                availableSeasons = seasons,
                allVideos = meta.videos,
                requestedEpisodeId = targetEpisode.id,
                episodesForSeason = episodesForSeason,
                nextVideoId = nextToWatch?.nextVideoId,
                alreadyRestoredId = lastReturnFocusRestoreId,
                hasWaitedForSeasonAdvance = false
            )
        )
    }

    // Track if scrolled past hero (first item)
    val isScrolledPastHero by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
            (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset > 200)
        }
    }

    val belowHeroAlpha = animateFloatAsState(
        targetValue = if (isTrailerPlaying) 0f else 1f,
        animationSpec = tween(NuvioMotion.tokens.durations.overlay),
        label = "belowHeroFade"
    )

    // Pre-compute cast members to avoid recomputation in lazy scope
    fun isLeadCreditRole(role: String?): Boolean {
        val r = role?.trim().orEmpty()
        return r.equals("Creator", ignoreCase = true) ||
            r.equals("Director", ignoreCase = true) ||
            r.equals("Writer", ignoreCase = true)
    }

    val castMembersToShow = remember(animeCast, meta.castMembers, meta.cast) {
        animeCast ?: meta.castMembers.takeIf { it.isNotEmpty() }
            ?.sortedBy { isLeadCreditRole(it.character) }
            ?: meta.cast.map { name -> MetaCastMember(name = name) }
    }
    val seriesMarkedWatched = isSeries && regularSeasons.isNotEmpty() && regularSeasons.all(isSeasonFullyWatched)
    val hasCastSection = castMembersToShow.isNotEmpty()
    val hasMoreLikeThisSection = moreLikeThis.isNotEmpty()
    val hasTrailerSection = !isSeries && meta.trailers.any { !it.ytId.isNullOrBlank() }
    val visibleMdbListRatings = mdbListRatings.takeIf { isMdbListRatingsActive }
    val shelves = buildList {
        if (hasTrailerSection) add(DetailShelf.TRAILERS)
        if (shouldShowCommentsSection) add(DetailShelf.COMMENTS)
        if (hasMoreLikeThisSection) add(DetailShelf.RELATED)
        if (hasCastSection) add(DetailShelf.CAST)
        if (meta.networks.isNotEmpty() || meta.productionCompanies.isNotEmpty()) add(DetailShelf.COMPANIES)
        if (collection.isNotEmpty()) add(DetailShelf.COLLECTION)
    }
    val firstShelfKey = shelves.firstOrNull()?.key
    val firstMovieContentRowKey = firstShelfKey
    val showContent = showEpisodesRow || shelves.isNotEmpty()
    val commentsItemIndex = (if (showEpisodesRow) episodesItemIndex + visibleEpisodeSeasons.size else 2) +
        shelves.indexOf(DetailShelf.COMMENTS).coerceAtLeast(0)
    var seasonMenuTarget by remember(meta.id) { mutableStateOf<SeasonMenuTarget?>(null) }
    var openEpisodeDescription by remember(meta.id) { mutableStateOf<Pair<Video, FocusRequester>?>(null) }
    var focusSeasonAfterSwitch by remember(meta.id) { mutableStateOf<Int?>(null) }
    var nextSeasonRepeat by remember(meta.id) { mutableLongStateOf(0L) }
    // Tracks whether the initial auto-scroll to the "next to play" episode has fired.
    // Once it fires, no more auto-scrolls happen for the lifetime of this detail screen.
    var initialEpisodeScrollDone by remember(meta.id) { mutableStateOf(false) }
    val episodeFocusRequestersBySeason = remember(meta.id) { mutableMapOf<Int, MutableMap<String, FocusRequester>>() }
    val episodeRequesters = remember(episodeRows) {
        episodeRows.mapValues { (season, videos) ->
            val requesters = episodeFocusRequestersBySeason.getOrPut(season) { mutableMapOf() }
            videos.forEach { requesters.getOrPut(it.id) { FocusRequester() } }
            requesters.keys.retainAll(videos.mapTo(mutableSetOf()) { it.id })
            requesters
        }
    }
    fun episodeRowEntry(season: Int): FocusRequester? {
        val videos = episodeRows[season].orEmpty()
        val requesters = episodeRequesters[season].orEmpty()
        val preferred = lastFocusedEpisodeIdBySeason[season] ?: nextToWatch?.nextVideoId
            ?: defaultSeriesVideo?.id
        return requesters[preferred] ?: videos.firstOrNull()?.id?.let { requesters[it] }
    }
    val descriptionRequesters = remember(episodeRows) {
        episodeRows.mapValues { (_, videos) -> videos.associate { it.id to FocusRequester() } }
    }
    fun descriptionRowEntry(season: Int): FocusRequester? {
        val videos = episodeRows[season].orEmpty()
        val requesters = descriptionRequesters[season].orEmpty()
        return requesters[lastFocusedEpisodeIdBySeason[season]]
            ?: videos.firstOrNull()?.id?.let { requesters[it] }
    }
    val seasonDownFocusRequester = episodeRowEntry(mainSeason)

    val canToggleEpisodeComments = isSeries && episodesForSeason.isNotEmpty()
    val commentsSelectedModeFocusRequester =
        if (commentsMode == CommentsMode.EPISODE) commentsEpisodeModeFocusRequester else commentsTitleModeFocusRequester
    val commentsEntryFocus = if (canToggleEpisodeComments) commentsSelectedModeFocusRequester else commentsRowEntryFocusRequester

    fun shelfFocus(shelf: DetailShelf): FocusRequester = when (shelf) {
        DetailShelf.TRAILERS -> trailerSectionFocusRequester
        DetailShelf.COMMENTS -> commentsEntryFocus
        DetailShelf.CAST -> castSectionFocusRequester
        DetailShelf.COMPANIES -> if (meta.networks.isNotEmpty()) networkSectionFocusRequester else productionSectionFocusRequester
        DetailShelf.COLLECTION -> collectionSectionFocusRequester
        DetailShelf.RELATED -> moreLikeSectionFocusRequester
    }

    val episodesDownFocusRequester = shelves.firstOrNull()?.let(::shelfFocus)
    val lastEpisodeRowRequester = visibleEpisodeSeasons.lastOrNull()?.let(::descriptionRowEntry)
    val firstShelfIndex = if (showEpisodesRow) episodesItemIndex + visibleEpisodeSeasons.size else 2
    val rowHeights = remember(meta.id, mainSeason, visibleEpisodeSeasons, firstShelfIndex, shelves) { mutableMapOf<Int, Int>() }
    var lastShelfHeight by remember(meta.id, shelves) { mutableIntStateOf(0) }
    val fullContentHeaderHeight = layout.dp(if (isSeries) 132 else 159)
    var seasonRowHeight by remember(meta.id, showSeasonTabs, showSingleSeasonTitle) { mutableIntStateOf(0) }

    val viewportHeight = detailViewportHeight()
    val heroHeightPx = with(localDensity) {
        (if (isSeries) layout.seriesHeroHeight(viewportHeight) else layout.heroHeight(viewportHeight)).toPx()
    }

    fun detailRowOffset(index: Int): Int? {
        val rows = listState.layoutInfo.visibleItemsInfo
        rows.firstOrNull { it.index == index }?.let { return it.offset }
        if (index == DETAIL_CONTENT_HEADER_INDEX) {
            // At rest the logo can have zero height and be absent from visibleItemsInfo.
            rows.firstOrNull { it.index == 0 }?.let { return it.offset + it.size }
        }
        rows.lastOrNull()?.takeIf { it.index == index - 1 }?.let { return it.offset + it.size }
        val first = rows.firstOrNull() ?: return null
        if (index >= first.index) return null
        var offset = first.offset
        for (previous in index until first.index) {
            val height = when {
                previous == 0 -> heroHeightPx.roundToInt()
                previous == DETAIL_CONTENT_HEADER_INDEX -> with(localDensity) { fullContentHeaderHeight.roundToPx() }
                previous == episodesItemIndex - 1 && (showSeasonTabs || showSingleSeasonTitle) ->
                    seasonRowHeight.takeIf { it > 0 }
                else -> rowHeights[previous]
            } ?: return null
            offset -= height
        }
        return offset
    }

    suspend fun frameDetailRow(
        index: Int,
        alignTop: Boolean = false,
        preferBottom: Boolean = false,
        animationSpec: AnimationSpec<Float> = verticalFocusScrollAnimation
    ) {
        val layoutInfo = listState.layoutInfo
        val row = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        val rowOffset = row?.offset ?: detailRowOffset(index)
        val rowSize = row?.size ?: rowHeights[index] ?: 0
        val viewportSize = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        val shelfIndex = index - firstShelfIndex
        val shelf = shelves.getOrNull(shelfIndex)
        val gap = if (shelfIndex > 0 || showEpisodesRow) with(localDensity) { layout.rowGap.toPx() } else 0f
        val target = if (!alignTop && shelf != null) {
            detailShelfTop(viewportSize.toFloat(), rowSize.toFloat(), gap)
        } else {
            0f
        }
        if (rowOffset == null) {
            listState.animateScrollToItem(index, scrollOffset = -target.roundToInt())
            return
        }
        val offset = rowOffset - layoutInfo.viewportStartOffset
        val distance = when {
            alignTop || shelf != null -> offset - target
            preferBottom && rowSize > viewportSize -> (offset + rowSize - viewportSize).toFloat()
            else -> detailScrollDistanceToFit(offset.toFloat(), rowSize.toFloat(), viewportSize.toFloat())
        }
        if (distance.roundToInt() != 0) listState.animateScrollBy(distance, animationSpec)
    }

    suspend fun scrollWithDetailFocus(
        targetIndex: Int,
        requester: FocusRequester,
        minVisiblePx: Int = 1,
        scroll: suspend () -> Unit
    ): Unit = kotlinx.coroutines.coroutineScope {
        var focused = false
        val focusJob = launch(start = CoroutineStart.UNDISPATCHED) {
            while (!focused) {
                val viewport = listState.layoutInfo
                val item = viewport.visibleItemsInfo.firstOrNull { it.index == targetIndex }
                if (item != null) {
                    val visiblePx = minOf(item.offset + item.size, viewport.viewportEndOffset) -
                        maxOf(item.offset, viewport.viewportStartOffset)
                    if (visiblePx >= minOf(item.size, minVisiblePx) && visiblePx > 0) {
                        focused = runCatching { requester.requestFocus(FocusDirection.Enter) }.getOrDefault(false)
                    }
                }
                if (!focused) withFrameNanos { }
            }
        }
        try {
            scroll()
        } finally {
            focusJob.cancel()
        }
        if (!focused) requester.requestFocusAfterFrames(frames = 0)
    }

    fun focusDetailRow(
        index: Int,
        requester: FocusRequester,
        showContentHeader: Boolean = false,
        preferBottom: Boolean = false
    ) {
        if (movingBetweenDetailZones) return
        if (detailRowMoveJob?.isActive == true && detailRowTarget == requester) return
        detailRowMoveJob?.cancel()
        val move = coroutineScope.launch(start = CoroutineStart.LAZY) {
            val focusInset = with(localDensity) { layout.dp(96).roundToPx() }
            scrollWithDetailFocus(index, requester, minVisiblePx = focusInset) {
                val anchor = if (showContentHeader) DETAIL_CONTENT_HEADER_INDEX else index
                frameDetailRow(anchor, alignTop = showContentHeader || anchor == 0, preferBottom = preferBottom)
            }
        }
        detailRowTarget = requester
        detailRowMoveJob = move
        move.start()
    }

    fun isInSeriesEpisodeBlock(row: String?): Boolean =
        row == "season_tabs" || row?.startsWith("episodes_") == true || row?.startsWith("descriptions_") == true

    fun switchDetailSeason(step: Int) {
        if (regularSeasons.size < 2) return
        val index = regularSeasons.indexOf(mainSeason) + step
        val next = regularSeasons[index.mod(regularSeasons.size)]
        focusSeasonAfterSwitch = next
        onSeasonSelected(next)
        coroutineScope.launch { frameDetailRow(DETAIL_CONTENT_HEADER_INDEX, alignTop = true) }
    }

    suspend fun scrollToDetailZone(enteringContent: Boolean) =
        frameDetailRow(
            if (enteringContent) DETAIL_CONTENT_HEADER_INDEX else 0,
            alignTop = true,
            animationSpec = detailZoneScrollAnimation
        )

    fun cancelDetailZoneMove() {
        val move = detailZoneMoveJob
        detailZoneMoveJob = null
        movingBetweenDetailZones = false
        move?.cancel()
    }

    fun moveBetweenDetailZones(enteringContent: Boolean, targetIndex: Int, requester: FocusRequester) {
        if (movingBetweenDetailZones) return
        detailRowMoveJob?.cancel()
        pendingMovieShelfAdvance = false
        movingBetweenDetailZones = true
        if (!isSeries) {
            movieDetailScrollZone = if (enteringContent) DetailScrollZone.ENTERING_CONTENT
                else DetailScrollZone.EXITING_TO_HERO
        }
        val move = coroutineScope.launch(start = CoroutineStart.LAZY) {
            try {
                if (isSeries || !enteringContent) withFrameNanos { }
                val focusInset = with(localDensity) { layout.dp(96).roundToPx() }
                // Bring-into-view remains suppressed while the detail scroll owns the list.
                scrollWithDetailFocus(targetIndex, requester, minVisiblePx = focusInset) {
                    scrollToDetailZone(enteringContent)
                }
            } finally {
                if (detailZoneMoveJob === coroutineContext[Job]) {
                    detailZoneMoveJob = null
                    movingBetweenDetailZones = false
                    if (!isSeries) {
                        movieDetailScrollZone = if (focusedDetailRowKey == null) DetailScrollZone.HERO
                            else DetailScrollZone.CONTENT
                    }
                }
            }
        }
        detailZoneMoveJob = move
        move.start()
    }

    fun focusDetailHero() = moveBetweenDetailZones(
        enteringContent = false, targetIndex = 0, requester = heroPlayButtonFocusRequester
    )

    fun enterDetailContent(): Boolean {
        val requester = seasonDownFocusRequester ?: episodesDownFocusRequester ?: return false
        val targetIndex = if (seasonDownFocusRequester != null) episodesItemIndex else firstShelfIndex
        moveBetweenDetailZones(enteringContent = true, targetIndex = targetIndex, requester = requester)
        return true
    }

    val nextMovieShelf = shelves.getOrNull(1)?.takeIf {
        !isSeries && when (shelves.firstOrNull()) {
            DetailShelf.TRAILERS, DetailShelf.RELATED, DetailShelf.CAST,
            DetailShelf.COLLECTION, DetailShelf.COMPANIES -> true
            else -> false
        }
    }
    LaunchedEffect(pendingMovieShelfAdvance, focusedDetailRowKey, movingBetweenDetailZones, nextMovieShelf) {
        if (!pendingMovieShelfAdvance) return@LaunchedEffect
        if (nextMovieShelf != null && focusedDetailRowKey == firstMovieContentRowKey) {
            pendingMovieShelfAdvance = false
            cancelDetailZoneMove()
            movieDetailScrollZone = DetailScrollZone.CONTENT
            focusDetailRow(
                firstShelfIndex + 1,
                shelfFocus(nextMovieShelf)
            )
        } else if (!movingBetweenDetailZones) {
            pendingMovieShelfAdvance = false
        }
    }

    // Match PC's CONTENT_LOGO_REVEAL_DISTANCE: reveal while the hero is still
    // leaving the viewport, so the logo is in place before focus reaches rows.
    val revealDistancePx = with(localDensity) { layout.dp(520).toPx() }
    val contentVisible by remember(listState, heroHeightPx, revealDistancePx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
                listState.firstVisibleItemScrollOffset > heroHeightPx - revealDistancePx
        }
    }
    val collapseSeriesSeasonHeader = shouldCollapseSeriesSeasonHeader(
        isSeries = isSeries,
        isContentVisible = contentVisible,
        isTrailerPlaying = isTrailerPlaying
    )
    val reportPastHero = LocalBigPicturePastHero.current
    LaunchedEffect(contentVisible, childOverlayVisible) {
        if (!childOverlayVisible) reportPastHero(contentVisible)
    }
    val contentRevealProgress by remember(listState, heroHeightPx, revealDistancePx, isTrailerPlaying) {
        derivedStateOf {
            if (isTrailerPlaying) 0f
            else if (listState.firstVisibleItemIndex > 0) 1f
            else (1f - (heroHeightPx - listState.firstVisibleItemScrollOffset) / revealDistancePx).coerceIn(0f, 1f)
        }
    }
    val contentHeaderAlpha by animateFloatAsState(
        if (contentVisible && !isTrailerPlaying) 1f else 0f, tween(340), label = "detailContentHeaderAlpha"
    )
    fun exitMovieDetailContent(): Boolean {
        val action = resolveDetailZoneAction(
            zone = movieDetailScrollZone,
            direction = DetailZoneDirection.UP,
            isSeries = isSeries,
            isFirstContentRowFocused = focusedDetailRowKey == firstMovieContentRowKey
        )
        if (action != DetailZoneAction.EXIT_TO_HERO_ZONE) return action == DetailZoneAction.CONSUME_DPAD

        focusDetailHero()
        return true
    }
    val scrollCssPx: () -> Float = {
        if (listState.firstVisibleItemIndex > 0) 400f
        else listState.firstVisibleItemScrollOffset / with(localDensity) { layout.dp(1).toPx() }
    }
    val heroScrollFade: () -> Float = {
        val distance = if (listState.firstVisibleItemIndex > 0) 0f
        else heroHeightPx - listState.firstVisibleItemScrollOffset
        (1f - distance / revealDistancePx).coerceIn(0f, 1f)
    }

    // Stable hero play callback
    val heroPlayClick = remember(heroVideo, meta.id, onEpisodeClick, onPlayClick, isPlayEnabled) {
        {
            if (isPlayEnabled) markHeroRestore()
            if (heroVideo != null) {
                onEpisodeClick(heroVideo)
            } else {
                onPlayClick(meta.id)
            }
        }
    }
    val heroPlayManualClick = remember(heroVideo, meta.id, onEpisodeManualPlayClick, onPlayManuallyClick, isPlayEnabled) {
        {
            if (isPlayEnabled) markHeroRestore()
            if (heroVideo != null) {
                onEpisodeManualPlayClick(heroVideo)
            } else {
                onPlayManuallyClick(meta.id)
            }
        }
    }
    val heroPlayStartFromBeginningClick = remember(heroVideo, meta.id, onEpisodeStartFromBeginningClick, onPlayStartFromBeginningClick, isPlayEnabled) {
        {
            if (isPlayEnabled) markHeroRestore()
            if (heroVideo != null) {
                onEpisodeStartFromBeginningClick(heroVideo)
            } else {
                onPlayStartFromBeginningClick(meta.id)
            }
        }
    }
    val episodeClick = remember(onEpisodeClick, canPlayEpisode) {
        { video: Video ->
            if (canPlayEpisode(video)) markEpisodeRestore(video.id)
            onEpisodeClick(video)
        }
    }
    val episodeManualClick = remember(onEpisodeManualPlayClick, canPlayEpisode) {
        { video: Video ->
            if (canPlayEpisode(video)) markEpisodeRestore(video.id)
            onEpisodeManualPlayClick(video)
        }
    }
    val episodeCommentsClick = remember(
        onCommentsEpisodeSelected,
        shouldShowCommentsSection
    ) {
        { video: Video ->
            if (shouldShowCommentsSection) {
                onCommentsEpisodeSelected(video)
                commentsEntryFocusToken += 1
            }
            Unit
        }
    }

    LaunchedEffect(commentsEntryFocusToken, shouldShowCommentsSection, commentsItemIndex) {
        if (commentsEntryFocusToken <= 0 || !shouldShowCommentsSection) return@LaunchedEffect
        frameDetailRow(commentsItemIndex)
    }

    val entryActionsVisible by remember(entryRevealElapsed) {
        derivedStateOf { entryRevealElapsed.value >= DETAIL_ACTION_REVEAL_DELAY_MS + 70 }
    }
    val entryAnimationFinished by remember(entryRevealElapsed) {
        derivedStateOf { entryRevealElapsed.value >= DETAIL_CONTENT_REVEAL_MS }
    }
    val showBackgroundTrailer = showDetailElements && entryAnimationFinished && isBackgroundTrailerPlaying
    LaunchedEffect(shelfBrowsing) {
        if (shelfBrowsing) initialHeroFocusRequested = false
    }
    LaunchedEffect(
        shelfBrowsing,
        entryActionsVisible,
        pendingRestoreType,
        pendingRestoreEpisodeId,
        initialHeroFocusRequested,
        isTrailerPlaying,
        detailReturnEpisodeFocusRequest?.season,
        detailReturnEpisodeFocusRequest?.episode
    ) {
        if (
            entryActionsVisible && !shelfBrowsing && !initialHeroFocusRequested &&
            pendingRestoreType == null &&
            pendingRestoreEpisodeId == null &&
            detailReturnEpisodeFocusRequest?.season == null &&
            detailReturnEpisodeFocusRequest?.episode == null &&
            !isTrailerPlaying
        ) {
            repeat(3) {
                if (initialHeroFocusRequested) return@repeat
                heroPlayButtonFocusRequester.requestFocusAfterFrames()
                delay(80)
            }
        }
    }

    val localContext = LocalContext.current
    val windowSize = LocalWindowInfo.current.containerSize
    val backdropWidthPx = windowSize.width.takeIf { it > 0 }
        ?: with(localDensity) { configuration.screenWidthDp.dp.roundToPx().coerceAtLeast(1) }
    val backdropHeightPx = windowSize.height.takeIf { it > 0 }
        ?: with(localDensity) { configuration.screenHeightDp.dp.roundToPx().coerceAtLeast(1) }
    val softenedBackdropRequest = remember(localContext, resolvedBackdropUrl, backdropWidthPx, backdropHeightPx) {
        resolvedBackdropUrl?.takeIf(String::isNotBlank)?.let { url ->
            ImageRequest.Builder(localContext)
                .data(url)
                .size((backdropWidthPx / 4).coerceAtLeast(1), (backdropHeightPx / 4).coerceAtLeast(1))
                .transformations(BlurTransformation(radius = 7))
                .crossfade(false)
                .build()
        }
    }

    val detailGlassHaze = remember { HazeState() }
    val heroGlassHaze = remember { HazeState() }
    val glassOverlayRegistry = remember { DetailGlassOverlayRegistry() }
    val supportsDetailGlass = NuvioQualityPolicy.supportsBlur(Build.VERSION.SDK_INT)
    val descriptionVisible = openEpisodeDescription != null || showSynopsisOverlay
    val detailGlassVisible = descriptionVisible || glassOverlayRegistry.hasActiveOverlay
    val detailGlassHazeForOverlay = detailGlassHaze.takeIf { supportsDetailGlass && detailGlassVisible }
    val detailHeroHaze = heroGlassHaze.takeIf {
        supportsDetailGlass && !isScrolledPastHero && !isTrailerPlaying && !listState.isScrollInProgress
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .contextMenuScrim(glassOverlayRegistry.menuAnchor)
            .onPreviewKeyEvent { randomEpisodePlaybackPending }
    ) {
        CompositionLocalProvider(
            LocalDetailGlassHazeState provides detailGlassHazeForOverlay,
            LocalDetailHeroHazeState provides detailHeroHaze,
            LocalDetailGlassOverlayRegistry provides glassOverlayRegistry
        ) {
        Box(
            Modifier.fillMaxSize()
                .then(if (detailGlassHazeForOverlay != null) Modifier.hazeSource(detailGlassHaze) else Modifier)
                .then(if (descriptionVisible) Modifier.clearAndSetSemantics {} else Modifier)
                .onPreviewKeyEvent { event ->
                    descriptionVisible && event.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_BACK
                }
        ) {
        // Sticky background — backdrop or trailer
        BackdropLayer(
            backdropPainter = backdropPainter,
            softenedBackdropRequest = softenedBackdropRequest,
            trailerUrl = trailerUrl,
            trailerAudioUrl = trailerAudioUrl,
            isTrailerPlaying = isTrailerPlaying,
            isBackgroundTrailerPlaying = showBackgroundTrailer,
            pauseBackgroundTrailerOnScroll = pauseBackgroundTrailerOnScroll,
            isTrailerPaused = isTrailerPaused,
            showTrailerControls = showTrailerControls,
            trailerSeekToken = trailerSeekToken,
            trailerSeekDeltaMs = trailerSeekDeltaMs,
            onTrailerControlKey = onTrailerControlKey,
            onTrailerProgressChanged = onTrailerProgressChanged,
            onTrailerEnded = onTrailerEnded,
            isScrolledPastHero = isScrolledPastHero,
            scrollCssPx = scrollCssPx,
            entryRevealElapsed = entryRevealElapsed,
            backdropRevealAlpha = backdropRevealAlpha,
            modifier = if (detailHeroHaze != null) Modifier.hazeSource(detailHeroHaze) else Modifier,
        )

        // Mount content and focus targets only when their reveal starts.
        if (showDetailElements) CompositionLocalProvider(
            // The hero grows to full height during a trailer; keep the list from
            // scrolling to follow the focused hero while it resizes.
            LocalKeepShelfFocusInsidePadding provides true,
            LocalBringIntoViewSpec provides if (
                suppressRestoreBringIntoView || isTrailerPlaying || movingBetweenDetailZones
            ) {
                restoreNoScrollBringIntoViewSpec
            } else {
                detailPageBringIntoViewSpec
            }
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .onPlaced { onDetailElementsPlaced() }
                .recompositionHighlighter()
                .fadeBelowHero(listState, belowHeroAlpha, entryRevealElapsed, layout.dp(12))
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    if (native.action == KeyEvent.ACTION_DOWN) {
                        val seasonStep = when (native.keyCode) {
                            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_PAGE_UP -> -1
                            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_PAGE_DOWN -> 1
                            else -> 0
                        }
                        if (seasonStep != 0 && showSeasonTabs) {
                            val now = SystemClock.uptimeMillis()
                            if (native.repeatCount == 0 || now >= nextSeasonRepeat) {
                                switchDetailSeason(seasonStep)
                                nextSeasonRepeat = now + if (native.repeatCount == 0) 400L else 140L
                            }
                            return@onPreviewKeyEvent true
                        }
                        when (native.keyCode) {
                            KeyEvent.KEYCODE_DPAD_UP,
                            KeyEvent.KEYCODE_DPAD_DOWN,
                            KeyEvent.KEYCODE_DPAD_LEFT,
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                lastDetailDpadKey = native.keyCode
                            }
                        }
                        if (!isSeries && (native.keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                                native.keyCode == KeyEvent.KEYCODE_DPAD_DOWN)
                        ) {
                            val direction = if (native.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                                DetailZoneDirection.UP
                            } else {
                                DetailZoneDirection.DOWN
                            }
                            if (native.repeatCount == 0 && movieDetailScrollZone == DetailScrollZone.ENTERING_CONTENT) {
                                if (direction == DetailZoneDirection.UP) {
                                    cancelDetailZoneMove()
                                    focusDetailHero()
                                    return@onPreviewKeyEvent true
                                }
                                if (nextMovieShelf != null) pendingMovieShelfAdvance = true
                            }
                            val zoneAction = resolveDetailZoneAction(
                                zone = movieDetailScrollZone,
                                direction = direction,
                                isSeries = false,
                                isFirstContentRowFocused = focusedDetailRowKey == firstMovieContentRowKey
                            )
                            if (zoneAction == DetailZoneAction.CONSUME_DPAD) {
                                return@onPreviewKeyEvent true
                            }
                            if (zoneAction == DetailZoneAction.EXIT_TO_HERO_ZONE) {
                                return@onPreviewKeyEvent exitMovieDetailContent()
                            }
                        }
                        val isVertical = native.keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                            native.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                        if (isVertical && movingBetweenDetailZones) return@onPreviewKeyEvent true
                        if (isVertical && native.repeatCount == 0 && !detailFastScrolling) {
                            val shelfIndex = shelves.indexOfFirst { it.key == focusedDetailRowKey }
                            val currentShelf = shelves.getOrNull(shelfIndex)
                            val singleRow = when (currentShelf) {
                                DetailShelf.CAST, DetailShelf.RELATED, DetailShelf.COLLECTION,
                                DetailShelf.TRAILERS, DetailShelf.COMPANIES -> true
                                else -> false
                            }
                            val up = native.keyCode == KeyEvent.KEYCODE_DPAD_UP
                            val targetIndex = shelfIndex + if (up) -1 else 1
                            val target = shelves.getOrNull(targetIndex)
                            if (!showEpisodesRow && up && shelfIndex == 1 && target != null) {
                                focusDetailRow(
                                    firstShelfIndex,
                                    shelfFocus(target),
                                    showContentHeader = true
                                )
                                return@onPreviewKeyEvent true
                            }
                            if (singleRow && target != null) {
                                focusDetailRow(
                                    firstShelfIndex + targetIndex,
                                    shelfFocus(target)
                                )
                                return@onPreviewKeyEvent true
                            }
                        }
                        if (showEpisodesRow && isVertical) {
                            val row = focusedDetailRowKey
                            val up = native.keyCode == KeyEvent.KEYCODE_DPAD_UP
                            if (up && row != null && row == firstShelfKey && lastEpisodeRowRequester != null) {
                                val lastEpisodeIndex = episodesItemIndex + visibleEpisodeSeasons.lastIndex
                                focusDetailRow(
                                    lastEpisodeIndex,
                                    lastEpisodeRowRequester,
                                    showContentHeader = !hasSeparateSpecials,
                                    preferBottom = hasSeparateSpecials
                                )
                                return@onPreviewKeyEvent true
                            }
                            if (isInSeriesEpisodeBlock(row)) {
                                if (native.repeatCount > 0) return@onPreviewKeyEvent true
                                if (!up && row == "season_tabs" && seasonDownFocusRequester != null) {
                                    focusDetailRow(episodesItemIndex, seasonDownFocusRequester, showContentHeader = true)
                                    return@onPreviewKeyEvent true
                                }
                                if (row == "descriptions_${visibleEpisodeSeasons.lastOrNull()}" &&
                                    !up && episodesDownFocusRequester != null
                                ) {
                                    focusDetailRow(firstShelfIndex, episodesDownFocusRequester)
                                    return@onPreviewKeyEvent true
                                }
                                if (hasSeparateSpecials) {
                                    if (!up && row == "descriptions_$mainSeason") {
                                        episodeRowEntry(0)?.let { focusDetailRow(episodesItemIndex + 1, it) }
                                        return@onPreviewKeyEvent true
                                    }
                                    if (up && row == "episodes_0") {
                                        descriptionRowEntry(mainSeason)?.let {
                                            focusDetailRow(episodesItemIndex, it, showContentHeader = true)
                                        }
                                        return@onPreviewKeyEvent true
                                    }
                                    if (!up && row == "episodes_0") {
                                        descriptionRowEntry(0)?.let {
                                            focusDetailRow(episodesItemIndex + 1, it, preferBottom = true)
                                        }
                                        return@onPreviewKeyEvent true
                                    }
                                }
                                if (up && row == "episodes_$mainSeason" && showSeasonTabs) {
                                    focusDetailRow(episodesItemIndex - 1, selectedSeasonFocusRequester, showContentHeader = true)
                                    return@onPreviewKeyEvent true
                                }
                                if (up && row == "descriptions_$mainSeason") {
                                    episodeRowEntry(mainSeason)?.let {
                                        focusDetailRow(episodesItemIndex, it, showContentHeader = true)
                                    }
                                    return@onPreviewKeyEvent true
                                }
                                return@onPreviewKeyEvent false
                            }
                        }
                    }
                    false
                }
                .dpadVerticalFastScroll(
                    scrollableState = listState,
                    throttleHorizontalRepeats = false,
                    onFastScrollingChanged = { active ->
                        if (active) {
                            detailRowMoveJob?.cancel()
                            detailFastScrollToken += 1
                            detailFastScrolling = true
                        }
                    },
                    shouldHaltForward = {
                        val info = listState.layoutInfo
                        val lastIdx = info.totalItemsCount - 1
                        val lastVisible = info.visibleItemsInfo.lastOrNull { it.index == lastIdx }
                        lastIdx >= 0 && lastVisible != null &&
                            lastVisible.offset + lastVisible.size <= info.viewportEndOffset
                    },
                    resolveVerticalLanding = { sign ->
                        val layoutInfo = listState.layoutInfo
                        val visibleItems = layoutInfo.visibleItemsInfo
                        val lastIdx = layoutInfo.totalItemsCount - 1
                        val viewportEnd = layoutInfo.viewportEndOffset
                        val lastItemAtBottom = lastIdx >= 0 &&
                            visibleItems.lastOrNull { it.index == lastIdx }?.let {
                                it.offset + it.size <= viewportEnd
                            } == true
                        val upwardTopItem = if (sign < 0) {
                            visibleItems.firstOrNull()?.takeIf { it.offset > -it.size / 2 }
                        } else {
                            null
                        }
                        val target = when {
                            lastItemAtBottom -> visibleItems.lastOrNull { it.index == lastIdx }
                            upwardTopItem != null -> upwardTopItem
                            else -> visibleItems.firstOrNull { it.offset >= 0 }
                                ?: visibleItems.firstOrNull()
                        }
                        fun requesterForKey(key: Any?): FocusRequester? {
                            val name = key as? String ?: return null
                            return when {
                                name == "hero" -> heroPlayButtonFocusRequester
                                name == "season_tabs" -> selectedSeasonFocusRequester
                                name == "season_title" -> seasonDownFocusRequester
                                name.startsWith("episodes_") ->
                                    name.substringAfter('_').toIntOrNull()?.let(::episodeRowEntry)
                                else -> shelves.firstOrNull { it.key == name }?.let(::shelfFocus)
                            }
                        }
                        val primary = if (lastItemAtBottom) {
                            visibleItems.asReversed().firstNotNullOfOrNull { requesterForKey(it.key) }
                        } else {
                            requesterForKey(target?.key)
                        }
                        val fallback = visibleItems.firstNotNullOfOrNull { item ->
                            requesterForKey(item.key)?.takeIf { it != primary }
                        }
                        val landingToken = detailFastScrollToken
                        coroutineScope.launch {
                            try {
                                val candidates = listOfNotNull(primary, fallback)
                                repeat(6) {
                                    for (requester in candidates) {
                                        val focused = runCatching {
                                            requester.requestFocus(FocusDirection.Enter)
                                        }.getOrDefault(false)
                                        if (focused) return@launch
                                    }
                                    withFrameNanos { }
                                }
                            } finally {
                                if (detailFastScrollToken == landingToken) {
                                    detailFastScrolling = false
                                }
                            }
                        }
                        null
                    }
                ),
            state = listState
        ) {
            // Hero as first item in the lazy column
            item(key = "hero", contentType = "hero") {
                Box(modifier = Modifier.bringIntoViewResponder(heroNoScrollResponder)) {
                    HeroContentSection(
                        meta = meta,
                        sourcePlatform = sourcePlatform,
                        isSeries = isSeries,
                        nextToWatch = nextToWatch,
                        onPlayClick = { if (shufflePoolEmpty) showRandomEpisodeOverlay = true else heroPlayClick() },
                        isPlayEnabled = shufflePoolEmpty || isPlayEnabled,
                        onPlayLongPress = if (!shufflePoolEmpty && isPlayEnabled && (showManualPlayOption || nextToWatch?.isResume == true)) {
                            { showHeroPlayOptionsDialog = true }
                        } else {
                            null
                        },
                        onPlayManually = if (!shufflePoolEmpty && isPlayEnabled) heroPlayManualClick else null,
                        isInLibrary = isInLibrary,
                        onToggleLibrary = onToggleLibrary,
                        isMovieWatched = isMovieWatched,
                        isMovieWatchedPending = isMovieWatchedPending,
                        onToggleMovieWatched = onToggleMovieWatched,
                        seriesMarkedWatched = seriesMarkedWatched,
                        onToggleWholeSeries = onToggleWholeSeries.takeIf { isSeries && regularSeasons.isNotEmpty() },
                        mdbListRatings = visibleMdbListRatings,
                        mdbListRatingOrder = mdbListRatingOrder,
                        personalRating = personalRating,
                        featuredAward = featuredAward,
                        onRate = onRate,
                        onLoadArtwork = onLoadArtwork,
                        onSetArtwork = onSetArtwork,
                        trailerAvailable = trailerButtonEnabled && !trailerUrl.isNullOrBlank(),
                        onTrailerClick = onTrailerButtonClick,
                        showRandomEpisodeButton = showRandomEpisodeButton,
                        onRandomEpisodeClick = {
                            if (!episodeShuffle.enabled) {
                                showRandomEpisodeOverlay = true
                            } else if (!stoppingShuffle) {
                                stoppingShuffle = true
                                coroutineScope.launch {
                                    try {
                                        onEpisodeShuffleChange(episodeShuffle.copy(enabled = false))
                                    } finally {
                                        stoppingShuffle = false
                                    }
                                }
                            }
                        },
                        episodeShuffle = episodeShuffle,
                        shuffleActionPending = stoppingShuffle,
                        hideLogoDuringTrailer = hideLogoDuringTrailer,
                        isTrailerPlaying = isTrailerPlaying,
                        isBackgroundTrailerPlaying = showBackgroundTrailer,
                        entryRevealElapsed = entryRevealElapsed,
                        playButtonFocusRequester = heroPlayButtonFocusRequester,
                        onHeroActionFocused = {
                            focusedDetailRowKey = null
                            if (!isSeries && movieDetailScrollZone != DetailScrollZone.ENTERING_CONTENT &&
                                movieDetailScrollZone != DetailScrollZone.EXITING_TO_HERO
                            ) {
                                movieDetailScrollZone = DetailScrollZone.HERO
                            }
                            if (!movingBetweenDetailZones &&
                                detailRowMoveJob?.isActive != true &&
                                (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)
                            ) {
                                coroutineScope.launch { scrollToDetailZone(enteringContent = false) }
                            }
                            initialHeroFocusRequested = true
                            if (pendingRestoreType != RestoreTarget.HERO) {
                                clearPendingRestore()
                            }
                        },
                        restorePlayFocusToken = (if (pendingRestoreType == RestoreTarget.HERO) restoreFocusToken else 0) +
                                restorePlayFocusAfterTrailerBackToken,
                        onPlayFocusRestored = {
                            focusedDetailRowKey = null
                            onPlayButtonFocused()
                            initialHeroFocusRequested = true
                            if (restorePlayFocusAfterTrailerBackToken > 0) onPlayFocusAfterTrailerRestored()
                            clearPendingRestore()
                        },
                        onShowFullDescription = { requester ->
                            synopsisReturnFocus = requester
                            showSynopsisOverlay = true
                        },
                        scrollFade = heroScrollFade,
                        onEnterContent = ::enterDetailContent
                    )
                }
            }

            if (showContent) {
                item(key = "content_logo", contentType = "content_logo") {
                    Box(
                        Modifier.fillMaxWidth().layout { measurable, constraints ->
                            // Reveal the reserved logo space as we leave the hero. Read the
                            // progress in layout so scrolling doesn't recompose the shelves.
                            val fullHeight = fullContentHeaderHeight.roundToPx()
                            val logo = measurable.measure(
                                constraints.copy(minHeight = fullHeight, maxHeight = fullHeight)
                            )
                            layout(logo.width, (fullHeight * contentRevealProgress).roundToInt()) {
                                logo.placeRelative(0, 0)
                            }
                        },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        DetailHeroArtworkTitle(
                            meta.name, meta.logo,
                            Modifier.wrapContentHeight(Alignment.Top, unbounded = true)
                                .graphicsLayer { alpha = contentRevealProgress }
                                .padding(top = layout.dp(if (isSeries) 32 else 40)),
                            contentHeader = true
                        )
                    }
                }
            }

            if (showSingleSeasonTitle) {
                item(key = "season_title", contentType = "season_tabs") {
                    if (collapseSeriesSeasonHeader) {
                        Spacer(Modifier.height(layout.dp(SERIES_HERO_COLLAPSED_SEASON_HEADER_HEIGHT_CSS_PX)))
                    } else {
                        DetailRowTitle(
                            if (mainSeason == 0) stringResource(R.string.big_picture_detail_specials)
                            else stringResource(R.string.big_picture_detail_season, mainSeason),
                            modifier = Modifier.onSizeChanged { seasonRowHeight = it.height }
                                .padding(top = layout.dp(2), bottom = layout.dp(24))
                                .graphicsLayer { alpha = contentHeaderAlpha },
                            focused = focusedDetailRowKey == "episodes_$mainSeason"
                        )
                    }
                }
            }
            if (showSeasonTabs) {
                item(key = "season_tabs", contentType = "season_tabs") {
                    if (collapseSeriesSeasonHeader) {
                        Spacer(Modifier.height(layout.dp(SERIES_HERO_COLLAPSED_SEASON_HEADER_HEIGHT_CSS_PX)))
                    } else {
                        Box(Modifier.bringIntoViewResponder(heroNoScrollResponder)
                            .onSizeChanged { seasonRowHeight = it.height }
                            .graphicsLayer { alpha = contentHeaderAlpha }) {
                            SeasonTabs(
                                seasons = mainSeasons,
                                selectedSeason = mainSeason,
                                onSeasonSelected = onSeasonSelected,
                                onSeasonLongPress = { season, anchor, requester ->
                                    seasonMenuTarget = SeasonMenuTarget(season, anchor, requester)
                                },
                                selectedTabFocusRequester = selectedSeasonFocusRequester,
                                onNavigateUp = ::focusDetailHero,
                                downFocusRequester = seasonDownFocusRequester,
                                isFocusEnabled = pendingRestoreType != RestoreTarget.EPISODE,
                                onTabFocused = {
                                    updateFocusedDetailRow("season_tabs", true)
                                }
                            )
                        }
                    }
                }
            }
            visibleEpisodeSeasons.forEachIndexed { episodeRowIndex, rowSeason ->
                item(key = "episodes_$rowSeason", contentType = "episodes") {
                    val rowEpisodes = episodeRows[rowSeason].orEmpty()
                    val isSpecials = rowSeason == 0 && hasSeparateSpecials
                    val crossSeasonTarget = if (focusSeasonAfterSwitch == rowSeason) {
                        rowEpisodes.firstOrNull { it.available != false }?.id ?: rowEpisodes.firstOrNull()?.id
                    } else {
                        null
                    }
                    val visibleEpisodeRestoreId = if (pendingRestoreType == RestoreTarget.EPISODE && rowSeason == selectedSeason) {
                        resolveVisibleEpisodeRestoreId(
                            requestedId = pendingRestoreEpisodeId,
                            episodesForSeason = rowEpisodes,
                            nextVideoId = nextToWatch?.nextVideoId
                        )
                    } else {
                        null
                    }
                    Column(
                        Modifier.onSizeChanged { rowHeights[episodesItemIndex + episodeRowIndex] = it.height }
                            .bringIntoViewResponder(heroNoScrollResponder)
                            .padding(top = if (isSpecials) layout.rowGap else 0.dp)
                    ) {
                        if (isSpecials) {
                            DetailRowTitle(
                                stringResource(R.string.big_picture_detail_specials),
                                modifier = Modifier.padding(bottom = layout.dp(28)),
                                focused = focusedDetailRowKey == "episodes_0"
                            )
                        }
                        EpisodesRow(
                            bigPictureLayout = layout,
                            fallbackImage = meta.backdropUrl,
                            episodes = rowEpisodes,
                            episodeProgressMap = episodeProgressMap,
                            watchedEpisodes = watchedEpisodes,
                            episodeWatchedPendingKeys = episodeWatchedPendingKeys,
                            blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                            onEpisodeClick = episodeClick,
                            canPlayEpisode = canPlayEpisode,
                            onEpisodeManualPlayClick = episodeManualClick,
                            onEpisodeStartFromBeginningClick = { video ->
                                if (canPlayEpisode(video)) markEpisodeRestore(video.id)
                                onEpisodeStartFromBeginningClick(video)
                            },
                            showManualPlayOption = showManualPlayOption,
                            onToggleEpisodeWatched = onToggleEpisodeWatched,
                            onMarkSeasonWatched = onMarkSeasonWatched,
                            onMarkSeasonUnwatched = onMarkSeasonUnwatched,
                            isSeasonFullyWatched = isSeasonFullyWatched(rowSeason),
                            selectedSeason = rowSeason,
                            onOpenEpisodeComments = episodeCommentsClick,
                            showOpenEpisodeComments = shouldShowCommentsSection,
                            onMarkPreviousEpisodesWatched = onMarkPreviousEpisodesWatched,
                            onMarkPreviousEpisodesUnwatched = onMarkPreviousEpisodesUnwatched,
                            upFocusRequester = when {
                                isSpecials -> descriptionRowEntry(mainSeason)
                                showSeasonTabs -> selectedSeasonFocusRequester
                                else -> null
                            },
                            onNavigateUp = if (!isSpecials && !showSeasonTabs) ::focusDetailHero else null,
                            downFocusRequester = if (hasSeparateSpecials && !isSpecials) episodeRowEntry(0)
                            else episodesDownFocusRequester,
                            episodeFocusRequesters = episodeRequesters.getValue(rowSeason),
                            descriptionFocusRequesters = descriptionRequesters.getValue(rowSeason),
                            ageRating = meta.ageRating,
                            onDescriptionClick = { video, requester -> openEpisodeDescription = video to requester },
                            onDescriptionFocused = { episodeId ->
                                updateFocusedDetailRow("descriptions_$rowSeason", true)
                                lastFocusedEpisodeIdBySeason[rowSeason] = episodeId
                            },
                            restoreEpisodeId = visibleEpisodeRestoreId,
                            restoreFocusToken = if (pendingRestoreType == RestoreTarget.EPISODE) restoreFocusToken else 0,
                            onRestoreFocusHandled = {
                                val isStaleEpisodeRestore =
                                    pendingRestoreType == RestoreTarget.EPISODE &&
                                        pendingRestoreEpisodeId != null &&
                                        visibleEpisodeRestoreId != null &&
                                        pendingRestoreEpisodeId != visibleEpisodeRestoreId
                                if (!isStaleEpisodeRestore) {
                                    if (pendingRestoreType == RestoreTarget.EPISODE && !isSpecials) {
                                        // Restore the episode and the logo as a single frame.
                                        listState.requestScrollToItem(DETAIL_CONTENT_HEADER_INDEX)
                                    }
                                    clearPendingRestore()
                                }
                            },
                            onEpisodeFocused = { episodeId ->
                                updateFocusedDetailRow("episodes_$rowSeason", true)
                                lastFocusedEpisodeIdBySeason[rowSeason] = episodeId
                            },
                            onRowFocusChanged = { hasFocus ->
                                if (!hasFocus) {
                                    updateFocusedDetailRow("episodes_$rowSeason", false)
                                    updateFocusedDetailRow("descriptions_$rowSeason", false)
                                }
                            },
                            scrollToEpisodeId = if (lastFocusedEpisodeIdBySeason[selectedSeason] != null) {
                                null
                            } else if (!initialEpisodeScrollDone && pendingRestoreType != RestoreTarget.EPISODE) {
                                val ntwId = nextToWatch?.nextVideoId
                                    ?: nextToWatch?.let { ntw -> rowEpisodes.firstOrNull { it.season == ntw.nextSeason && it.episode == ntw.nextEpisode }?.id }
                                if (ntwId != null) {
                                    ntwId
                                } else if (nextToWatch != null) {
                                    // nextToWatch resolved but target is in a different season — mark done and fall through.
                                    initialEpisodeScrollDone = true
                                    defaultSeriesVideo?.id?.takeIf { defaultId -> rowEpisodes.any { it.id == defaultId } }
                                } else {
                                    // nextToWatch not yet calculated — emit null so LaunchedEffect waits.
                                    null
                                }
                            } else if (lastFocusedEpisodeIdBySeason[selectedSeason] == null && !initialEpisodeScrollDone && pendingRestoreType != RestoreTarget.EPISODE) {
                                // Initial scroll not yet done; fall back to default only if user hasn't focused anything yet.
                                defaultSeriesVideo?.id?.takeIf { defaultId -> rowEpisodes.any { it.id == defaultId } }
                            } else null,
                            onScrollToEpisodeHandled = {
                                initialEpisodeScrollDone = true
                            },
                            anchorEpisodeId = lastFocusedEpisodeIdBySeason[rowSeason],
                            crossSeasonTarget = crossSeasonTarget,
                            onCrossSeasonFocusSettled = {
                                if (focusSeasonAfterSwitch == rowSeason) focusSeasonAfterSwitch = null
                            },
                            windowResetKey = meta.id
                        )
                    }
            }
        }

            shelves.forEachIndexed { index, shelf ->
                item(key = shelf.key, contentType = shelf.key) {
                    val pageIndex = firstShelfIndex + index
                    val shelfResponder = remember(detailRowStayVerticalResponder, rowHeights, pageIndex, shelf) {
                        object : BringIntoViewResponder by detailRowStayVerticalResponder {
                            override fun calculateRectForParent(localRect: Rect): Rect {
                                val rect = detailRowStayVerticalResponder.calculateRectForParent(localRect)
                                val height = rowHeights[pageIndex] ?: return rect
                                return if (rect.height > 0f) {
                                    Rect(rect.left, 0f, rect.right, height.toFloat())
                                } else {
                                    rect
                                }
                            }
                        }
                    }
                    val previousFocus = shelves.getOrNull(index - 1)?.let(::shelfFocus)
                        ?: lastEpisodeRowRequester
                    val nextFocus = shelves.getOrNull(index + 1)?.let(::shelfFocus)
                    Column(
                        Modifier.onSizeChanged {
                            rowHeights[pageIndex] = it.height
                            if (index == shelves.lastIndex) lastShelfHeight = it.height
                        }
                            .bringIntoViewResponder(
                                when (shelf) {
                                    DetailShelf.RELATED, DetailShelf.TRAILERS, DetailShelf.CAST,
                                    DetailShelf.COMPANIES -> shelfResponder
                                    else -> detailRowStayVerticalResponder
                                }
                            )
                            .padding(top = if (index > 0 || showEpisodesRow) layout.rowGap else 0.dp)
                    ) {
                        when (shelf) {
                            DetailShelf.TRAILERS -> {
                                DetailRowTitle(
                                    stringResource(R.string.big_picture_detail_trailers),
                                    modifier = Modifier.padding(bottom = layout.dp(12))
                                        .graphicsLayer { alpha = contentHeaderAlpha },
                                    focused = focusedDetailRowKey == shelf.key
                                )
                                TrailerSection(
                                    trailers = meta.trailers,
                                    listState = trailerListState,
                                    posterCardCornerRadius = layout.dp(14),
                                    upFocusRequester = previousFocus,
                                    downFocusRequester = nextFocus,
                                    sectionFocusRequester = trailerSectionFocusRequester,
                                    restoreTrailerId = if (restoreSharedTrailerFocusToken > 0) selectedSharedTrailer?.ytId else null,
                                    restoreFocusToken = restoreSharedTrailerFocusToken,
                                    lastFocusedTrailerId = lastFocusedTrailerId,
                                    onLastFocusedTrailerIdChange = { lastFocusedTrailerId = it },
                                    onRestoreFocusHandled = onSharedTrailerFocusRestored,
                                    onRowFocusChanged = { updateFocusedDetailRow(shelf.key, it) },
                                    onTrailerFocused = { updateFocusedDetailRow(shelf.key, true) },
                                    windowResetKey = meta.id,
                                    onTrailerClick = { trailer ->
                                        onSharedTrailerSelected(trailer)
                                    }
                                )
                            }
                            DetailShelf.CAST -> {
                                DetailRowTitle(
                                    stringResource(R.string.big_picture_detail_cast),
                                    modifier = Modifier.padding(bottom = layout.dp(12))
                                        .graphicsLayer { alpha = contentHeaderAlpha },
                                    focused = focusedDetailRowKey == shelf.key
                                )
                                CastSection(
                                    cast = castMembersToShow,
                                    listState = castRowListState,
                                    isCharacterCast = animeCast != null,
                                    upFocusRequester = previousFocus,
                                    downFocusRequester = nextFocus,
                                    sectionFocusRequester = castSectionFocusRequester,
                                    restorePersonId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.CAST_MEMBER) pendingRestoreCastPersonId else null,
                                    restoreFocusToken = if (pendingRestoreType == RestoreTarget.CAST_MEMBER) restoreFocusToken else 0,
                                    blockDefaultRestore = pendingRestoreType != null && pendingRestoreType != RestoreTarget.CAST_MEMBER,
                                    lastFocusedPersonKey = lastFocusedCastKey,
                                    onLastFocusedPersonKeyChange = { lastFocusedCastKey = it },
                                    onRestoreFocusHandled = {
                                        clearPendingRestore()
                                    },
                                    onRowFocusChanged = { updateFocusedDetailRow(shelf.key, it) },
                                    onCastMemberFocused = {
                                        updateFocusedDetailRow(shelf.key, true)
                                    },
                                    windowResetKey = meta.id,
                                    onCastMemberClick = { member ->
                                        val actorName = if (animeCast != null) member.character else member.name
                                        if (!actorName.isNullOrBlank() && (member.tmdbId != null || animeCast != null)) {
                                            member.tmdbId?.let(::markCastMemberRestore)
                                            onNavigateToCastDetail(
                                                member.tmdbId ?: 0, actorName, animeCast == null && isLeadCreditRole(member.character),
                                                member.name.takeIf { animeCast != null },
                                                member.photo.takeIf { animeCast != null }
                                            )
                                        }
                                    }
                                )
                            }
                            DetailShelf.RELATED -> {
                                DetailRowTitle(
                                    stringResource(R.string.detail_tab_more_like_this),
                                    modifier = Modifier.padding(bottom = layout.dp(12))
                                        .graphicsLayer { alpha = contentHeaderAlpha },
                                    focused = focusedDetailRowKey == shelf.key
                                )
                                MoreLikeThisSection(
                                    items = moreLikeThis,
                                    listState = moreLikeThisListState,
                                    posterCardCornerRadius = layout.dp(14),
                                    upFocusRequester = previousFocus,
                                    downFocusRequester = nextFocus,
                                    sectionFocusRequester = moreLikeSectionFocusRequester,
                                    restoreItemId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.MORE_LIKE_THIS) pendingRestoreMoreLikeItemId else null,
                                    restoreFocusToken = if (pendingRestoreType == RestoreTarget.MORE_LIKE_THIS) restoreFocusToken else 0,
                                    blockDefaultRestore = pendingRestoreType != null && pendingRestoreType != RestoreTarget.MORE_LIKE_THIS,
                                    lastFocusedItemId = lastFocusedMoreLikeItemId,
                                    onLastFocusedItemIdChange = { lastFocusedMoreLikeItemId = it },
                                    onRestoreFocusHandled = {
                                        clearPendingRestore()
                                    },
                                    onRowFocusChanged = { updateFocusedDetailRow(shelf.key, it) },
                                    isItemWatched = { item -> relatedWatchedStatus["${item.id}|${item.apiType}"] == true },
                                    onItemFocused = { item ->
                                        updateFocusedDetailRow(shelf.key, true)
                                        DetailEntryArtwork.remember(item)
                                        artworkPrimeJob?.cancel()
                                        artworkPrimeJob = coroutineScope.launch {
                                            delay(120)
                                            DetailEntryArtwork.prepare(artworkContext, item.backdropUrl ?: item.poster)
                                        }
                                    },
                                    onItemClick = { item ->
                                        markMoreLikeThisRestore(item.id)
                                        DetailEntryArtwork.remember(item)
                                        onNavigateToDetail(item.id, item.apiType, null)
                                    },
                                    windowResetKey = meta.id,
                                    onItemLongPress = onPosterLongPress
                                )
                            }
                            DetailShelf.COLLECTION -> {
                                DetailRowTitle(
                                    collectionName ?: stringResource(R.string.tmdb_collections_title),
                                    modifier = Modifier.padding(bottom = layout.dp(12))
                                        .graphicsLayer { alpha = contentHeaderAlpha },
                                    focused = focusedDetailRowKey == shelf.key
                                )
                                CollectionSection(
                                    items = collection,
                                    listState = collectionListState,
                                    posterCardCornerRadius = layout.dp(14),
                                    upFocusRequester = previousFocus,
                                    downFocusRequester = nextFocus,
                                    sectionFocusRequester = collectionSectionFocusRequester,
                                    restoreItemId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COLLECTION) pendingRestoreCollectionItemId else null,
                                    restoreFocusToken = if (pendingRestoreType == RestoreTarget.COLLECTION) restoreFocusToken else 0,
                                    blockDefaultRestore = pendingRestoreType != null && pendingRestoreType != RestoreTarget.COLLECTION,
                                    lastFocusedItemId = lastFocusedCollectionItemId,
                                    onLastFocusedItemIdChange = { lastFocusedCollectionItemId = it },
                                    onRestoreFocusHandled = {
                                        clearPendingRestore()
                                    },
                                    onRowFocusChanged = { updateFocusedDetailRow(shelf.key, it) },
                                    isItemWatched = { item -> relatedWatchedStatus["${item.id}|${item.apiType}"] == true },
                                    onItemFocused = {
                                        updateFocusedDetailRow(shelf.key, true)
                                    },
                                    onItemClick = { item ->
                                        markCollectionRestore(item.id)
                                        DetailEntryArtwork.remember(item)
                                        onNavigateToDetail(item.id, item.apiType, null)
                                    },
                                    windowResetKey = meta.id,
                                    onItemLongPress = { item -> onPosterLongPress(item, null) }
                                )
                            }
                            DetailShelf.COMMENTS -> {
                                CommentsSection(
                                    comments = comments,
                                    commentsMode = commentsMode,
                                    canToggleEpisodeComments = canToggleEpisodeComments,
                                    titleModeFocusRequester = commentsTitleModeFocusRequester,
                                    episodeModeFocusRequester = commentsEpisodeModeFocusRequester,
                                    selectedEpisode = commentsEpisodeTarget,
                                    allEpisodes = meta.videos.filter { it.season != null && it.episode != null },
                                    selectedSeason = selectedSeason,
                                    availableSeasons = seasons,
                                    isLoading = isCommentsLoading,
                                    isLoadingMore = isCommentsLoadingMore,
                                    canLoadMore = canLoadMoreComments,
                                    error = commentsError,
                                    upFocusRequester = previousFocus,
                                    entryFocusToken = commentsEntryFocusToken,
                                    onEntryFocusHandled = {
                                        commentsEntryFocusToken = 0
                                    },
                                    onRetry = onRetryComments,
                                    onLoadMore = onLoadMoreComments,
                                    onCommentsModeSelected = onCommentsModeSelected,
                                    onEpisodeSelected = onCommentsEpisodeSelected,
                                    onCommentClick = onCommentClick,
                                    listState = commentsListState,
                                    windowResetKey = meta.id,
                                    rowEntryFocusRequester = commentsRowEntryFocusRequester,
                                    onRowFocusChanged = { updateFocusedDetailRow(shelf.key, it) },
                                    modifier = Modifier
                                )
                            }
                            DetailShelf.COMPANIES -> {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = layout.shelfGutter)
                                        .detailRowNavigation()
                                        .onFocusChanged { updateFocusedDetailRow(shelf.key, it.hasFocus) }
                                        .focusGroup(),
                                    horizontalArrangement = Arrangement.spacedBy(layout.shelfItemGap)
                                ) {
                                    if (meta.networks.isNotEmpty()) {
                                        CompanyLogosSection(
                                            modifier = Modifier.weight(1f),
                                            allowHorizontalExit = true,
                                            downFocusRequester = nextFocus,
                                            headerAlpha = { contentHeaderAlpha },
                                            title = stringResource(R.string.detail_section_network),
                                            companies = meta.networks,
                                            listState = networkLogosListState,
                                            restoreCompanyId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) pendingRestoreCompanyId else null,
                                            restoreFocusToken = if (pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) restoreFocusToken else 0,
                                            lastFocusedCompanyId = lastFocusedNetworkCompanyId,
                                            onLastFocusedCompanyIdChange = { lastFocusedNetworkCompanyId = it },
                                            onRestoreFocusHandled = { clearPendingRestore() },
                                            upFocusRequester = previousFocus,
                                            sectionFocusRequester = networkSectionFocusRequester,
                                            windowResetKey = meta.id,
                                            onCompanyClick = { company ->
                                                company.tmdbId?.let { entityId ->
                                                    markCompanyRestore(entityId)
                                                    onNavigateToTmdbEntityBrowse("network", entityId, company.name, meta.apiType)
                                                }
                                            }
                                        )
                                    }
                                    if (meta.productionCompanies.isNotEmpty()) {
                                        CompanyLogosSection(
                                            modifier = Modifier.weight(1f),
                                            allowHorizontalExit = true,
                                            downFocusRequester = nextFocus,
                                            headerAlpha = { contentHeaderAlpha },
                                            title = stringResource(R.string.detail_section_production),
                                            companies = meta.productionCompanies,
                                            listState = productionLogosListState,
                                            restoreCompanyId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) pendingRestoreCompanyId else null,
                                            restoreFocusToken = if (pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) restoreFocusToken else 0,
                                            lastFocusedCompanyId = lastFocusedProductionCompanyId,
                                            onLastFocusedCompanyIdChange = { lastFocusedProductionCompanyId = it },
                                            onRestoreFocusHandled = { clearPendingRestore() },
                                            upFocusRequester = previousFocus,
                                            sectionFocusRequester = productionSectionFocusRequester,
                                            windowResetKey = meta.id,
                                            onCompanyClick = { company ->
                                                company.tmdbId?.let { entityId ->
                                                    markCompanyRestore(entityId)
                                                    onNavigateToTmdbEntityBrowse("company", entityId, company.name, meta.apiType)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (showContent) {
                item(key = "detail_end") {
                    val minimum = layout.dp(if (showEpisodesRow && shelves.isEmpty()) 250 else 48)
                    val tail = with(localDensity) {
                        val viewport = configuration.screenHeightDp.dp.toPx()
                        val gap = if (shelves.size > 1 || showEpisodesRow) layout.rowGap.toPx() else 0f
                        val height = lastShelfHeight.toFloat()
                        if (height == 0f) minimum else {
                            val top = detailShelfTop(viewport, height, gap)
                            (viewport - top - height).toDp().coerceAtLeast(minimum)
                        }
                    }
                    Spacer(Modifier.height(tail))
                }
            }
        }
        }

        } // End of the backdrop source; the overlay samples it as a sibling.

        BackHandler(
            enabled = fromHomeShelf && !shelfBrowsing && isScrolledPastHero && !detailGlassVisible && !childOverlayVisible &&
                !isTrailerPlaying && selectedComment == null && !isSharedTrailerOverlayVisible &&
                !showHeroPlayOptionsDialog && !showRandomEpisodeOverlay && !randomEpisodePlaybackPending
        ) { focusDetailHero() }

        openEpisodeDescription?.let { (openedEpisode, requester) ->
            val episode = meta.videos.firstOrNull { it.id == openedEpisode.id } ?: openedEpisode
            EpisodeDescriptionOverlay(episode, meta, detailGlassHazeForOverlay) {
                openEpisodeDescription = null
                coroutineScope.launch { requester.requestFocusAfterFrames() }
            }
        }

        seasonMenuTarget?.let { target ->
            val season = target.season
            val fullyWatched = isSeasonFullyWatched(season)
            SeasonContextMenu(
                anchor = target.anchor,
                isFullyWatched = fullyWatched,
                onDismiss = {
                    seasonMenuTarget = null
                    coroutineScope.launch { target.requester.requestFocusAfterFrames() }
                },
                onToggleWatched = {
                    if (fullyWatched) onMarkSeasonUnwatched(season) else onMarkSeasonWatched(season)
                },
                onMarkPreviousSeasonsWatched = if (season > 0 && seasons.any { it in 1 until season }) {
                    { onMarkPreviousSeasonsWatched(season) }
                } else null
            )
        }

        if (showHeroPlayOptionsDialog && isPlayEnabled) {
            PlayManualOverrideDialog(
                title = meta.name,
                subtitle = nextToWatch?.displayText ?: stringResource(R.string.hero_play),
                onDismiss = { showHeroPlayOptionsDialog = false },
                showPlayManually = showManualPlayOption,
                onPlayManually = {
                    showHeroPlayOptionsDialog = false
                    heroPlayManualClick()
                },
                showStartFromBeginning = nextToWatch?.isResume == true,
                onStartFromBeginning = {
                    showHeroPlayOptionsDialog = false
                    heroPlayStartFromBeginningClick()
                }
            )
        }

        if (showRandomEpisodeOverlay && showRandomEpisodeButton) {
            EpisodeShuffleDialog(
                meta = meta,
                shuffleSettings = episodeShuffle,
                onSaveSettings = onEpisodeShuffleChange,
                watchedEpisodes = watchedEpisodes,
                episodeProgress = episodeProgressMap,
                blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                showManualPlayOption = showManualPlayOption,
                onDismiss = {
                    showRandomEpisodeOverlay = false
                    coroutineScope.launch { heroPlayButtonFocusRequester.requestFocusAfterFrames() }
                },
                onPlay = { video ->
                    if (canPlayEpisode(video)) {
                        randomEpisodePlaybackPending = true
                        showRandomEpisodeOverlay = false
                        video.season?.let(onSeasonSelected)
                    }
                    episodeClick(video)
                },
                onPlayManually = { video ->
                    if (canPlayEpisode(video)) {
                        randomEpisodePlaybackPending = true
                        showRandomEpisodeOverlay = false
                        video.season?.let(onSeasonSelected)
                    }
                    episodeManualClick(video)
                },
                onStartFromBeginning = { video ->
                    if (canPlayEpisode(video)) {
                        randomEpisodePlaybackPending = true
                        showRandomEpisodeOverlay = false
                        video.season?.let(onSeasonSelected)
                        markEpisodeRestore(video.id)
                    }
                    onEpisodeStartFromBeginningClick(video)
                }
            )
        }

        selectedComment?.let { review ->
            CommentOverlay(
                review = review,
                episode = if (commentsMode == CommentsMode.EPISODE) commentsEpisodeTarget else null,
                canNavigatePrevious = selectedCommentIndex > 0,
                canNavigateNext = selectedCommentIndex >= 0 && (
                    selectedCommentIndex < comments.lastIndex || canLoadMoreComments || isCommentsLoadingMore
                ),
                isLoadingNext = isCommentsLoadingMore,
                transitionDirection = commentOverlayDirection,
                onPrevious = onShowPreviousComment,
                onNext = onShowNextComment,
                onDismiss = onDismissCommentOverlay
            )
        }

        if (isSharedTrailerOverlayVisible) {
            SharedTrailerOverlay(
                trailerUrl = sharedTrailerUrl,
                trailerAudioUrl = sharedTrailerAudioUrl,
                isLoading = isSharedTrailerLoading,
                errorMessage = sharedTrailerErrorMessage,
                onDismiss = onDismissSharedTrailer,
                onRetry = onRetrySharedTrailer
            )
        }

        if (showSynopsisOverlay && !meta.description.isNullOrBlank()) {
            EpisodeDescriptionOverlay(null, meta, detailGlassHazeForOverlay) {
                showSynopsisOverlay = false
                val requester = synopsisReturnFocus ?: heroPlayButtonFocusRequester
                coroutineScope.launch { requester.requestFocusAfterFrames() }
            }
        }
        if (randomEpisodePlaybackPending) {
            PlaybackHandoffBackdrop(backdropUrl = resolvedBackdropUrl)
        }
        }
    }
}

@Composable
private fun PlaybackHandoffBackdrop(backdropUrl: String?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (!backdropUrl.isNullOrBlank()) {
            val context = LocalContext.current
            val density = LocalDensity.current
            val configuration = LocalConfiguration.current
            val widthPx = remember(configuration, density) {
                with(density) { configuration.screenWidthDp.dp.roundToPx() }
            }
            val heightPx = remember(configuration, density) {
                with(density) { configuration.screenHeightDp.dp.roundToPx() }
            }
            val request = remember(context, backdropUrl, widthPx, heightPx) {
                ImageRequest.Builder(context)
                    .data(backdropUrl)
                    .crossfade(false)
                    .size(width = widthPx, height = heightPx)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center
            )
        }
    }
}

/**
 * Reveals the rows after the hero copy and hides them while a full-screen trailer
 * plays. On taller screens the next row would otherwise sit over the trailer.
 */
private fun Modifier.fadeBelowHero(
    listState: LazyListState,
    trailerAlpha: State<Float>,
    entryRevealElapsed: State<Float>,
    entryLift: Dp
): Modifier = drawWithCache {
    val layerPaint = Paint()
    onDrawWithContent {
        val entry = detailEntryFraction(entryRevealElapsed.value, DETAIL_ROWS_REVEAL_DELAY_MS)
        val belowHeroAlpha = trailerAlpha.value * entry
        if (belowHeroAlpha >= 1f) {
            drawContent()
            return@onDrawWithContent
        }
        val heroBottom = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == "hero" }
            ?.let { (it.offset + it.size).toFloat().coerceIn(0f, size.height) }
            ?: 0f
        clipRect(bottom = heroBottom) { this@onDrawWithContent.drawContent() }
        if (belowHeroAlpha > 0f && heroBottom < size.height) {
            layerPaint.alpha = belowHeroAlpha
            drawContext.canvas.saveLayer(Rect(0f, heroBottom, size.width, size.height), layerPaint)
            clipRect(top = heroBottom) {
                translate(top = (1f - entry) * entryLift.toPx()) {
                    this@onDrawWithContent.drawContent()
                }
            }
            drawContext.canvas.restore()
        }
    }
}

@Composable
private fun BackdropLayer(
    backdropPainter: Painter?,
    softenedBackdropRequest: ImageRequest?,
    trailerUrl: String?,
    trailerAudioUrl: String?,
    isTrailerPlaying: Boolean,
    isBackgroundTrailerPlaying: Boolean,
    pauseBackgroundTrailerOnScroll: Boolean,
    isTrailerPaused: Boolean = false,
    showTrailerControls: Boolean,
    trailerSeekToken: Int,
    trailerSeekDeltaMs: Long,
    onTrailerControlKey: (keyCode: Int, action: Int, repeatCount: Int) -> Boolean,
    onTrailerProgressChanged: (Long, Long) -> Unit,
    onTrailerEnded: () -> Unit,
    isScrolledPastHero: Boolean,
    scrollCssPx: () -> Float,
    entryRevealElapsed: State<Float>,
    backdropRevealAlpha: State<Float>? = null,
    modifier: Modifier = Modifier,
) {
    val isBackgroundTrailerPaused =
        isBackgroundTrailerPlaying && pauseBackgroundTrailerOnScroll && isScrolledPastHero
    val isBackgroundTrailerVisible = isBackgroundTrailerPlaying && !isBackgroundTrailerPaused
    // Keep the backdrop until the trailer has a frame to show; the request alone can be many
    // seconds ahead of it while the stream is fetched and buffered.
    // Keyed on "any trailer playing" rather than the individual modes: switching between the
    // background and full-screen trailer keeps the same player running, so no new first frame
    // arrives and resetting here would leave the gradient and backdrop stuck on screen.
    val isAnyTrailerPlaying = isTrailerPlaying || isBackgroundTrailerPlaying
    var isTrailerRendered by remember(isAnyTrailerPlaying, trailerUrl) { mutableStateOf(false) }
    val backdropAlphaState = animateFloatAsState(
        targetValue = when {
            isTrailerPlaying && isTrailerRendered -> 0f
            isBackgroundTrailerVisible && isTrailerRendered -> 0f
            else -> 1f
        },
        animationSpec = tween(durationMillis = if (isScrolledPastHero) 300 else 800),
        label = "backdropFade"
    )
    val trailerAlphaState = animateFloatAsState(
        targetValue = when {
            isTrailerPlaying -> 1f
            !isBackgroundTrailerVisible -> 0f
            else -> 1f
        },
        animationSpec = tween(durationMillis = if (isScrolledPastHero) 300 else 800),
        label = "trailerFade"
    )
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = backdropRevealAlpha?.value ?: 1f }
        ) {
            DetailBackdropArtwork(
                backdropPainter = backdropPainter,
                softenedBackdropRequest = softenedBackdropRequest,
                opacity = backdropAlphaState,
                scrollCssPx = scrollCssPx
            )
        }
        TrailerPlayer(
            trailerUrl = trailerUrl,
            trailerAudioUrl = trailerAudioUrl,
            isPlaying = isTrailerPlaying || isBackgroundTrailerPlaying,
            isPaused = isTrailerPaused || isBackgroundTrailerPaused,
            seekRequestToken = if (showTrailerControls) trailerSeekToken else 0,
            seekDeltaMs = if (showTrailerControls) trailerSeekDeltaMs else 0L,
            onRemoteKey = onTrailerControlKey,
            onProgressChanged = onTrailerProgressChanged,
            onEnded = onTrailerEnded,
            onError = onTrailerEnded,
            onFirstFrameRendered = { isTrailerRendered = true },
            cropToFill = isBackgroundTrailerPlaying,
            autoCropLetterbox = isBackgroundTrailerPlaying,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (isAnyTrailerPlaying) trailerAlphaState.value else 1f
                }
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = detailEntryFraction(entryRevealElapsed.value) }
                .drawWithCache {
                    val heroShade = Brush.verticalGradient(
                        0.34f to Color.Transparent,
                        0.64f to Color.Black.copy(alpha = 0.28f),
                        1f to Color.Black.copy(alpha = 0.94f)
                    )
                    onDrawBehind {
                        if (!isTrailerPlaying || !isTrailerRendered) {
                            val scroll = scrollCssPx()
                            drawRect(heroShade, alpha = (1f - scroll / 240f).coerceIn(0f, 1f))
                            drawRect(Color.Black.copy(alpha = (scroll / 400f).coerceIn(0f, 0.55f)))
                        }
                    }
                }
        )
    }
}

@Composable
private fun DetailBackdropArtwork(
    backdropPainter: Painter?,
    softenedBackdropRequest: ImageRequest?,
    opacity: State<Float>,
    scrollCssPx: () -> Float
) {
    var softenedReady by remember(softenedBackdropRequest) { mutableStateOf(false) }
    val reveal by remember(scrollCssPx) {
        derivedStateOf { (scrollCssPx() / 336f).coerceIn(0f, 1f) }
    }

    if (backdropPainter != null) {
        androidx.compose.foundation.Image(
            painter = backdropPainter,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            alpha = if (softenedReady && reveal >= 1f) 0f else opacity.value,
            contentScale = ContentScale.Crop
        )
    }
    if (backdropPainter != null && softenedBackdropRequest != null) {
        // Reuse a small pre-blurred image instead of changing a full-screen GPU blur on scroll.
        AsyncImage(
            model = softenedBackdropRequest,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            alpha = if (softenedReady) reveal * opacity.value else 0f,
            onSuccess = { softenedReady = true },
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun LibraryListPickerDialog(
    title: String,
    tabs: List<LibraryListTab>,
    membership: Map<String, Boolean>,
    isPending: Boolean,
    error: String?,
    onToggle: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = title,
        subtitle = stringResource(R.string.detail_lists_subtitle),
        width = 500.dp
    ) {
        if (!error.isNullOrBlank()) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFFFB6B6)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tabs, key = { it.key }) { tab ->
                val selected = membership[tab.key] == true
                // The membership state is exposed through semantics below instead of a leading
                // glyph in the label, so screen readers hear one clean name plus the state.
                val titleText = tab.localizedMembershipTitle()
                val rowModifier = if (tab.key == tabs.firstOrNull()?.key) {
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(primaryFocusRequester)
                } else {
                    Modifier.fillMaxWidth()
                }
                Button(
                    onClick = { onToggle(tab.key) },
                    enabled = !isPending,
                    modifier = rowModifier.semantics {
                        role = Role.Checkbox
                        toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
                    },
                    colors = ButtonDefaults.colors(
                        containerColor = if (selected) NuvioTheme.colors.FocusBackground else NuvioTheme.colors.BackgroundCard,
                        contentColor = NuvioTheme.colors.TextPrimary
                    )
                ) {
                    Text(
                        text = titleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(color = NuvioTheme.colors.Border, thickness = NuvioTheme.spacing.hairline)

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Button(
                onClick = onSave,
                enabled = !isPending,
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary
                )
            ) {
                Text(if (isPending) stringResource(R.string.action_saving) else stringResource(R.string.action_save))
            }
        }
    }
}
