@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.stream

import com.nuvio.tv.ui.theme.responsiveBigPictureScale

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import com.nuvio.tv.ui.components.NuvioScrollDefaults
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.nuvio.tv.core.party.PartySource
import com.nuvio.tv.core.party.matches
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.util.toAbsoluteAlignment
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.core.streams.StreamBadgePlacement
import com.nuvio.tv.core.streams.StreamBadgeSettings
import com.nuvio.tv.core.streams.StreamFormatBadgeCatalog
import com.nuvio.tv.core.streams.StreamSourceCardPresentation
import com.nuvio.tv.data.local.PlayerPreference
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.AddonStreams
import com.nuvio.tv.domain.model.StreamBadge
import com.nuvio.tv.ui.components.SourceChipItem
import com.nuvio.tv.ui.components.SourceChipStatus
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.screens.player.LoadingOverlay
import com.nuvio.tv.ui.screens.player.AddonFilterChips
import com.nuvio.tv.ui.screens.player.focusChip
import com.nuvio.tv.ui.screens.player.PlayerContextGlassBlurRadius
import com.nuvio.tv.ui.screens.player.playerVideoGlassSurface
import com.nuvio.tv.ui.theme.NuvioQualityPolicy
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.navigation.sourceSelectionRestoreTarget
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay as coroutineDelay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch as coroutineLaunch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.LocalBigPictureOpenRail
import com.nuvio.tv.LocalSidebarExpanded
import android.util.Log
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource


@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun StreamScreen(
    viewModel: StreamScreenViewModel = hiltViewModel(),
    startFromBeginning: Boolean = false,
    restoreSourceSelection: Boolean = false,
    onSourceSelectionRestoreHandled: () -> Unit = {},
    onBackPress: () -> Unit,
    onStreamSelected: (StreamPlaybackInfo) -> Unit,
    onAutoPlayResolved: (StreamPlaybackInfo) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val customBackdrop by viewModel.customBackdrop.collectAsStateWithLifecycle()
    val watchProgress by viewModel.watchProgress.collectAsStateWithLifecycle()
    val resumeProgress = streamResumeProgress(watchProgress, startFromBeginning)
    val resumePositionMs = resumeProgress?.position?.takeIf { it > 0L }
    val resumePercent = resumeProgress?.progressPercentage?.takeIf { it > 0f }
    val resumeText = when {
        resumePositionMs != null -> stringResource(
            R.string.stream_resume_from_time,
            com.nuvio.tv.ui.screens.detail.formatPlaybackTime(resumePositionMs)
        )
        resumePercent != null -> stringResource(R.string.stream_resume_from_percent, (resumePercent * 100).toInt())
        else -> null
    }
    val sharedStream by viewModel.sharedStream.collectAsStateWithLifecycle()
    val partySource by viewModel.partySource.collectAsStateWithLifecycle()
    val playerPreference by viewModel.playerPreference.collectAsStateWithLifecycle(
        initialValue = null
    )
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    var focusedStreamIndex by rememberSaveable { mutableStateOf(0) }
    var restoreFocusedStream by rememberSaveable { mutableStateOf(false) }
    var pendingRestoreOnResume by rememberSaveable { mutableStateOf(false) }
    var showPlayerChoiceDialog by remember { mutableStateOf(false) }
    var pendingPlaybackInfo by remember { mutableStateOf<StreamPlaybackInfo?>(null) }
    val streamBadgeSettings by viewModel.streamBadgeSettings.collectAsStateWithLifecycle(
        initialValue = StreamBadgeSettings()
    )
    val scope = rememberCoroutineScope()
    val streamHazeState = remember {
        if (NuvioQualityPolicy.supportsBlur(Build.VERSION.SDK_INT)) HazeState() else null
    }

    LaunchedEffect(restoreSourceSelection) {
        if (restoreSourceSelection) {
            pendingRestoreOnResume = false
            restoreFocusedStream = true
        }
    }

    fun launchExternalPlayer(playbackInfo: StreamPlaybackInfo) {
        val url = playbackInfo.url ?: if (playbackInfo.isTorrent) "torrent://${playbackInfo.infoHash}" else return
        scope.coroutineLaunch {
            viewModel.launchExternalPlayer(
                playbackInfo = playbackInfo,
                url = url,
                startFromBeginning = startFromBeginning,
                context = context
            )
        }
    }

    fun openExternalInBrowser(playbackInfo: StreamPlaybackInfo): Boolean {
        if (!playbackInfo.isExternal) return false
        val url = playbackInfo.url?.takeIf { it.isNotBlank() } ?: return false
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        val openedInBrowser = runCatching {
            context.startActivity(browserIntent)
        }.isSuccess
        if (!openedInBrowser) {
            // The external player records the provider after its own launch succeeds.
            launchExternalPlayer(playbackInfo)
            return true
        }
        viewModel.rememberPlayedPlugin(playbackInfo.bingeGroup)
        return true
    }

    fun launchInternalPlayer(playbackInfo: StreamPlaybackInfo) {
        viewModel.onInternalPlayerLaunching()
        onStreamSelected(playbackInfo.copy(episodeThumbnail = uiState.episodeThumbnail ?: playbackInfo.episodeThumbnail))
    }

    fun routePlayback(playbackInfo: StreamPlaybackInfo) {
        val playbackWithCurrentArtwork = playbackInfo.withCurrentArtworkFrom(
            poster = uiState.poster,
            backdrop = uiState.backdrop,
            logo = uiState.logo
        )
        if (openExternalInBrowser(playbackWithCurrentArtwork)) {
            return
        }
        val preference = if (playbackWithCurrentArtwork.isServerStream) PlayerPreference.INTERNAL else playerPreference ?: return
        when (preference) {
            PlayerPreference.INTERNAL -> {
                launchInternalPlayer(playbackWithCurrentArtwork)
            }
            PlayerPreference.EXTERNAL -> {
                if (playbackWithCurrentArtwork.url != null || playbackWithCurrentArtwork.isTorrent) {
                    launchExternalPlayer(playbackWithCurrentArtwork)
                }
            }
            PlayerPreference.ASK_EVERY_TIME -> {
                pendingPlaybackInfo = playbackWithCurrentArtwork
                showPlayerChoiceDialog = true
            }
        }
    }

    fun routeAutoPlay(playbackInfo: StreamPlaybackInfo) {
        if (openExternalInBrowser(playbackInfo)) {
            viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
            return
        }
        val preference = if (playbackInfo.isServerStream) PlayerPreference.INTERNAL else playerPreference ?: return
        if (uiState.isDirectAutoPlayFlow) {
            // Respect player preference even in direct autoplay flow
            when (preference) {
                PlayerPreference.EXTERNAL -> {
                    val url = playbackInfo.url ?: if (playbackInfo.isTorrent) "torrent://${playbackInfo.infoHash}" else null
                    url?.let { urlString ->
                        scope.coroutineLaunch {
                            viewModel.launchExternalPlayer(
                                playbackInfo = playbackInfo,
                                url = urlString,
                                startFromBeginning = startFromBeginning,
                                autoLaunch = true,
                                context = context
                            )
                            // Delay pop so external player appears on top
                            coroutineDelay(1000)
                            viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
                            onBackPress()
                        }
                    }
                }
                PlayerPreference.ASK_EVERY_TIME -> {
                    pendingPlaybackInfo = playbackInfo
                    showPlayerChoiceDialog = true
                    viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
                }
                else -> {
                    viewModel.onInternalPlayerLaunching()
                    onAutoPlayResolved(playbackInfo.copy(episodeThumbnail = uiState.episodeThumbnail ?: playbackInfo.episodeThumbnail))
                }
            }
            return
        } else {
            pendingRestoreOnResume = true
            routePlayback(playbackInfo)
            viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
        }
    }

    BackHandler(enabled = !LocalSidebarExpanded.current) {
        onBackPress()
    }

    LaunchedEffect(uiState.autoPlayStream) {
        val stream = uiState.autoPlayStream ?: return@LaunchedEffect
        // User aborted the auto-next chain that navigated here — don't auto-launch; show the list.
        if (viewModel.isAutoNextContinuationAborted()) {
            viewModel.consumeAbortedAutoNextContinuation()
            viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
            return@LaunchedEffect
        }
        val playbackInfo = viewModel.resolveStreamForPlayback(stream)
        if (playbackInfo == null) {
            viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
            return@LaunchedEffect
        }
        // Torrent streams have url == null but carry an infoHash; navigation
        // builds a torrent:// sentinel URL downstream.
        if (playbackInfo.url != null || (playbackInfo.isTorrent && playbackInfo.infoHash != null)) {
            viewModel.awaitStreamLinkCacheSave()
            routeAutoPlay(playbackInfo)
        }
    }

    LaunchedEffect(uiState.playbackErrorMessage) {
        val message = uiState.playbackErrorMessage ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        viewModel.onPlaybackErrorShown()
    }

    // Once streams are resolved, release the MainActivity auto-next loader so it doesn't
    // mask this screen (whether it auto-launches a player or shows the manual list).
    LaunchedEffect(uiState.isLoading) {
        if (!uiState.isLoading) {
            viewModel.dismissExternalAutoNextOverlay(
                forceRelease = !uiState.isDirectAutoPlayFlow ||
                    playerPreference != PlayerPreference.EXTERNAL
            )
        }
    }

    LaunchedEffect(uiState.autoPlayPlaybackInfo) {
        val playbackInfo = uiState.autoPlayPlaybackInfo ?: return@LaunchedEffect
        val currentPlaybackInfo = playbackInfo.withCurrentArtworkFrom(
            poster = uiState.poster,
            backdrop = uiState.backdrop,
            logo = uiState.logo
        )
        // User aborted the auto-next chain that navigated here — don't auto-launch; show the list.
        if (viewModel.isAutoNextContinuationAborted()) {
            viewModel.consumeAbortedAutoNextContinuation()
            viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
            return@LaunchedEffect
        }
        if (currentPlaybackInfo.url != null || (currentPlaybackInfo.isTorrent && currentPlaybackInfo.infoHash != null)) {
            // Respect player preference for cached links too
            when (playerPreference ?: return@LaunchedEffect) {
                PlayerPreference.EXTERNAL -> {
                    val url = currentPlaybackInfo.url ?: if (currentPlaybackInfo.isTorrent) "torrent://${currentPlaybackInfo.infoHash}" else null
                    url?.let { urlString ->
                        Log.d("StreamScreen", "autoPlayPlaybackInfo EXTERNAL: launching player, will pop after 800ms")
                        viewModel.launchExternalPlayer(
                            playbackInfo = currentPlaybackInfo,
                            url = urlString,
                            startFromBeginning = startFromBeginning,
                            autoLaunch = true,
                            context = context
                        )
                    }
                    // Delay pop so external player appears on top, keep overlay visible
                    coroutineDelay(1000)
                    Log.d("StreamScreen", "autoPlayPlaybackInfo EXTERNAL: popping now")
                    viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
                    onBackPress()
                }
                PlayerPreference.ASK_EVERY_TIME -> {
                    pendingPlaybackInfo = currentPlaybackInfo
                    showPlayerChoiceDialog = true
                    viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
                }
                else -> {
                    viewModel.onInternalPlayerLaunching()
                    onAutoPlayResolved(currentPlaybackInfo.copy(episodeThumbnail = uiState.episodeThumbnail ?: currentPlaybackInfo.episodeThumbnail))
                    viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // Always dismiss overlay and stop tracking on resume
                // covers both ActivityResult path and fire-and-forget path.
                viewModel.stopExternalPlayerTracking()
                viewModel.onEvent(StreamScreenEvent.OnResume)
                if (pendingRestoreOnResume) {
                    restoreFocusedStream = true
                    pendingRestoreOnResume = false
                }
            } else if (event == Lifecycle.Event.ON_STOP) {
                // Backgrounded by the external player: playback behind it is healthy,
                // so the stuck-loader timeout must not treat it as stuck.
                viewModel.onHostStopped()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val showOverlay = uiState.showDirectAutoPlayOverlay || uiState.externalPlayerOverlayVisible
    val backdrop = customBackdrop ?: uiState.backdrop ?: uiState.poster
    val pickerHaze = streamHazeState.takeIf { backdrop != null && uiState.autoPlayDecided && !showOverlay }

    Box(
        modifier = Modifier.fillMaxSize().background(NuvioTheme.colors.Background)
    ) {
        // Full screen backdrop
        StreamBackdrop(
            backdrop = backdrop,
            hazeState = pickerHaze
        )

        if (!uiState.autoPlayDecided) {
            LoadingOverlay(
                visible = true,
                backdropUrl = backdrop,
                logoUrl = uiState.logo,
                title = uiState.title,
                message = stringResource(R.string.stream_finding_source),
                modifier = Modifier.fillMaxSize()
            )
        } else if (showOverlay) {
            LoadingOverlay(
                visible = true,
                backdropUrl = backdrop,
                logoUrl = uiState.logo,
                title = uiState.title,
                message = if (uiState.directAutoPlayMessage != null) {
                    uiState.directAutoPlayMessage
                } else {
                    null
                },
                progress = uiState.directAutoPlayProgress,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val nativeDensity = LocalDensity.current
                // PC renders the 1536 × 864 layout at 1.25× in a 1920 × 1080 viewport.
                val scale = minOf(
                    responsiveBigPictureScale(maxWidth, 1536.dp),
                    responsiveBigPictureScale(maxHeight, 864.dp)
                )
                CompositionLocalProvider(
                    LocalDensity provides Density(nativeDensity.density * scale, nativeDensity.fontScale)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize()
                            .padding(start = 32.dp, end = 32.dp, top = 88.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(48.dp)
                    ) {
                        StreamPickerPreview(
                            state = uiState,
                            onResolveTrailer = viewModel::resolvePickerTrailer,
                            modifier = Modifier.weight(0.82f).fillMaxHeight()
                        )

                        RightStreamSection(
                            isLoading = uiState.isLoading,
                            mediaRuntime = uiState.runtime,
                            resumeText = resumeText,
                            error = uiState.error,
                            streams = uiState.filteredStreams,
                            addonStreams = uiState.addonStreams,
                            streamCounts = remember(uiState.addonStreams) {
                                uiState.addonStreams.associate { it.addonName to it.streams.size }
                            },
                            availableAddons = uiState.availableAddons,
                            sourceChips = uiState.sourceChips,
                            selectedAddonFilter = uiState.selectedAddonFilter,
                            showFileSizeBadges = streamBadgeSettings.showFileSizeBadges,
                            showAddonLogo = streamBadgeSettings.showAddonLogo,
                            badgePlacement = streamBadgeSettings.badgePlacement,
                            hasBadgeRules = streamBadgeSettings.rules.hasImport,
                            onAddonFilterSelected = { viewModel.onEvent(StreamScreenEvent.OnAddonFilterSelected(it)) },
                            onRefresh = { viewModel.onEvent(StreamScreenEvent.OnRefresh) },
                            sharedStream = sharedStream,
                            partySource = partySource,
                            onSharedStreamSelected = { stream ->
                                scope.coroutineLaunch {
                                    val playbackInfo = viewModel.resolveStreamForPlayback(stream, saveLastLink = false)
                                    if (playbackInfo != null) {
                                        pendingRestoreOnResume = true
                                        routePlayback(playbackInfo)
                                        viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
                                    }
                                }
                            },
                            onStreamSelected = { stream ->
                                val currentIndex = uiState.filteredStreams.indexOfFirst {
                                    it.url == stream.url &&
                                        it.infoHash == stream.infoHash &&
                                        it.ytId == stream.ytId &&
                                        it.serverTarget == stream.serverTarget &&
                                        it.addonName == stream.addonName
                                }
                                if (currentIndex >= 0) {
                                    focusedStreamIndex = currentIndex
                                }
                                scope.coroutineLaunch {
                                    val playbackInfo = viewModel.resolveStreamForPlayback(stream)
                                    if (playbackInfo != null) {
                                        viewModel.persistBingeGroupForStream(stream)
                                        pendingRestoreOnResume = true
                                        routePlayback(playbackInfo)
                                        viewModel.onEvent(StreamScreenEvent.OnAutoPlayConsumed)
                                    }
                                }
                            },
                            focusedStreamIndex = focusedStreamIndex,
                            shouldRestoreFocusedStream = restoreFocusedStream,
                            onRestoreFocusedStreamHandled = {
                                restoreFocusedStream = false
                                if (restoreSourceSelection) {
                                    onSourceSelectionRestoreHandled()
                                }
                            },
                            onRetry = { viewModel.onEvent(StreamScreenEvent.OnRetry) },
                            onExpandStreams = { viewModel.expandFilteredStreamsIfNeeded() },
                            hazeState = pickerHaze,
                            imageBlurRadius = PlayerContextGlassBlurRadius / scale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Player choice dialog for "Ask every time" preference
        if (showPlayerChoiceDialog && pendingPlaybackInfo != null) {
            PlayerChoiceDialog(
                onInternalSelected = {
                    showPlayerChoiceDialog = false
                    pendingPlaybackInfo?.let { launchInternalPlayer(it) }
                    pendingPlaybackInfo = null
                },
                onExternalSelected = {
                    showPlayerChoiceDialog = false
                    pendingPlaybackInfo?.let { info ->
                        if (info.url != null || info.isTorrent) {
                            launchExternalPlayer(info)
                        }
                    }
                    pendingPlaybackInfo = null
                },
                onDismiss = {
                    showPlayerChoiceDialog = false
                    pendingPlaybackInfo = null
                }
            )
        }

    }
}

@Composable
internal fun StreamBackdrop(
    backdrop: String?,
    hazeState: HazeState? = null,
    imageAlpha: Float = 0.7f
) {
    val context = LocalContext.current
    val backgroundColor = NuvioTheme.colors.Background
    val backdropModel = remember(context, backdrop) {
        backdrop?.let { image ->
            ImageRequest.Builder(context)
                .data(image)
                .crossfade(false)
                .build()
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop image
        if (backdropModel != null) {
            AsyncImage(
                model = backdropModel,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
                alpha = imageAlpha,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopEnd
            )
        }

        StreamGradientLayer(
            bgColor = backgroundColor,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun StreamGradientLayer(
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .drawWithCache {
                val combinedGradient = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to bgColor,
                        0.15f to bgColor.copy(alpha = 0.85f),
                        0.30f to bgColor.copy(alpha = 0.40f),
                        0.50f to bgColor.copy(alpha = 0.15f),
                        0.70f to bgColor.copy(alpha = 0.40f),
                        0.85f to bgColor.copy(alpha = 0.85f),
                        1.0f to bgColor
                    ),
                    startX = 0f,
                    endX = size.width
                )
                onDrawBehind {
                    drawRect(brush = combinedGradient)
                }
            }
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun RightStreamSection(
    isLoading: Boolean,
    mediaRuntime: Int?,
    resumeText: String?,
    error: String?,
    streams: List<Stream>,
    streamCounts: Map<String, Int>,
    addonStreams: List<AddonStreams>,
    availableAddons: List<String>,
    sourceChips: List<SourceChipItem>,
    selectedAddonFilter: String?,
    showFileSizeBadges: Boolean,
    showAddonLogo: Boolean,
    badgePlacement: StreamBadgePlacement,
    hasBadgeRules: Boolean = false,
    onAddonFilterSelected: (String?) -> Unit,
    onRefresh: () -> Unit,
    sharedStream: SharedStream?,
    partySource: PartySource?,
    onSharedStreamSelected: (Stream) -> Unit,
    onStreamSelected: (Stream) -> Unit,
    focusedStreamIndex: Int,
    shouldRestoreFocusedStream: Boolean,
    onRestoreFocusedStreamHandled: () -> Unit,
    onRetry: () -> Unit,
    onExpandStreams: () -> Unit = {},
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    imageBlurRadius: Dp = PlayerContextGlassBlurRadius,
    onBack: (() -> Unit)? = null,
    showPartialResults: Boolean = false
) {
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    var enter by remember { mutableStateOf(false) }
    var firstStreamFocusRequestId by remember { mutableStateOf(0) }
    var listHasFocus by remember { mutableStateOf(false) }
    var focusedStreamKeyInList by remember { mutableStateOf<String?>(null) }
    var userMovedFromFirstResult by remember { mutableStateOf(shouldRestoreFocusedStream) }
    var firstResultFocusAssigned by remember { mutableStateOf(shouldRestoreFocusedStream) }
    val scope = rememberCoroutineScope()
    var focusJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val orderedAddonNames = remember(availableAddons, sourceChips) {
        buildList {
            addAll(availableAddons)
            sourceChips.forEach { if (it.name !in this) add(it.name) }
        }
    }
    val firstStreamKey = streams.firstOrNull()?.stableKey(0)
    val allFocusRequester = remember { FocusRequester() }
    val addonFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val chipFocusRequesters = remember(orderedAddonNames) {
        // Remove stale entries for addons that no longer exist
        addonFocusRequesters.keys.retainAll(orderedAddonNames.toSet())
        buildList {
            add(allFocusRequester)
            orderedAddonNames.forEach { addon ->
                add(addonFocusRequesters.getOrPut(addon) { FocusRequester() })
            }
        }
    }
    val chipListState = rememberLazyListState()
    val sourceLogos = remember(addonStreams, streams) {
        streams.associate { it.addonName to it.addonLogo } +
            addonStreams.associate { it.addonName to it.addonLogo }
    }
    val backFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        enter = true
    }
    LaunchedEffect(enter) {
        if (enter && onBack != null) {
            withFrameNanos { }
            runCatching { backFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(shouldRestoreFocusedStream) {
        if (shouldRestoreFocusedStream) {
            userMovedFromFirstResult = true
        }
    }
    LaunchedEffect(isLoading, firstStreamKey, userMovedFromFirstResult, firstResultFocusAssigned) {
        if ((!isLoading || showPartialResults) && firstStreamKey != null &&
            !userMovedFromFirstResult && !firstResultFocusAssigned
        ) {
            firstResultFocusAssigned = true
            firstStreamFocusRequestId += 1
        }
    }
    var trackedFirstStreamKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(firstStreamKey, selectedAddonFilter, listHasFocus) {
        if (selectedAddonFilter != null) {
            trackedFirstStreamKey = firstStreamKey
            return@LaunchedEffect
        }
        val focusWasOnFirst = trackedFirstStreamKey != null &&
            focusedStreamKeyInList == trackedFirstStreamKey
        if (firstStreamKey != null && trackedFirstStreamKey != null &&
            firstStreamKey != trackedFirstStreamKey &&
            listHasFocus && focusWasOnFirst
        ) {
            firstStreamFocusRequestId += 1
        }
        trackedFirstStreamKey = firstStreamKey
    }
    fun requestChipFocus(index: Int) {
        if (index !in chipFocusRequesters.indices) return
        userMovedFromFirstResult = true
        focusJob?.cancel()
        focusJob = scope.coroutineLaunch {
            withFrameNanos { }
            chipListState.focusChip(index, chipFocusRequesters)
        }
    }

    Column(modifier = modifier) {
        androidx.compose.animation.AnimatedVisibility(
            visible = enter,
            enter = fadeIn(animationSpec = tween(260)) +
                slideInHorizontally(
                    animationSpec = tween(260),
                    initialOffsetX = { fullWidth -> (fullWidth * 0.06f).toInt() }
                ),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            // Content area – resume pill, addon chips and streams all inside one card
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .playerVideoGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        scale = 1f, // Both pickers already scale their local density.
                        shadowElevation = 8.dp,
                        borderWidth = 1.dp,
                        borderColor = Color.White.copy(alpha = 0.09f),
                        imageBackdrop = hazeState,
                        imageBlurRadius = imageBlurRadius
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (onBack != null) {
                        PickerIconButton(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            stringResource(R.string.episodes_panel_back),
                            modifier = Modifier.focusRequester(backFocusRequester),
                            onClick = onBack
                        )
                    }
                    Text(
                        stringResource(R.string.picker_select_source),
                        modifier = Modifier.weight(1f),
                        style = pickerText(16, 750),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    resumeText?.let {
                        Text(it, style = pickerText(12), color = Color.White.copy(alpha = 0.72f))
                    }
                    PickerIconButton(Icons.Default.Refresh, stringResource(R.string.sources_reload)) {
                        userMovedFromFirstResult = false
                        firstResultFocusAssigned = false
                        onRefresh()
                    }
                }
                PickerDivider()
                Box(modifier = Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterStart) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = sourceChips.isNotEmpty() || (!isLoading && availableAddons.isNotEmpty()),
                        enter = fadeIn(animationSpec = tween(300)),
                        exit = fadeOut(animationSpec = tween(300))
                    ) {
                        AddonFilterChips(
                            addons = availableAddons,
                            sourceChips = sourceChips,
                            streamCounts = streamCounts,
                            selectedAddon = selectedAddonFilter,
                            isStillFetching = sourceChips.any { it.status == SourceChipStatus.LOADING },
                            onAddonSelected = { onAddonFilterSelected(it) },
                            externalFocusRequesters = chipFocusRequesters,
                            externalOrderedNames = orderedAddonNames,
                            chipListState = chipListState,
                            debugTag = "StreamScreen",
                            pickerStyle = true,
                            sourceLogos = sourceLogos
                        )
                    }
                }

                PickerDivider()
                // Streams / loading / error / empty
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        sharedStream == null && isLoading && (!showPartialResults || streams.isEmpty()) -> {
                            LoadingState(showAddonLogo = showAddonLogo)
                        }
                        sharedStream == null && error != null -> {
                            ErrorState(
                                message = error,
                                onRetry = onRetry
                            )
                        }
                        sharedStream == null && streams.isEmpty() -> {
                            EmptyState()
                        }
                        else -> {
                            StreamsList(
                                streams = streams,
                                mediaRuntime = mediaRuntime,
                                sharedStream = sharedStream,
                                partySource = partySource,
                                onSharedStreamSelected = onSharedStreamSelected,
                                onStreamSelected = onStreamSelected,
                                focusedStreamIndex = focusedStreamIndex,
                                shouldRestoreFocusedStream = shouldRestoreFocusedStream,
                                onRestoreFocusedStreamHandled = onRestoreFocusedStreamHandled,
                                firstStreamFocusRequestId = firstStreamFocusRequestId,
                                availableAddons = availableAddons,
                                selectedAddonFilter = selectedAddonFilter,
                                showFileSizeBadges = showFileSizeBadges,
                                showAddonLogo = showAddonLogo,
                                badgePlacement = badgePlacement,
                                hasBadgeRules = hasBadgeRules,
                                orderedAddonNames = orderedAddonNames,
                                onRequestChipFocus = { requestChipFocus(it) },
                                onUserNavigatedFromFirstResult = {
                                    userMovedFromFirstResult = true
                                },
                                onFocusedStreamKeyChanged = { focusedStreamKeyInList = it },
                                onFocusChanged = { listHasFocus = it },
                                onExpandStreams = onExpandStreams,
                                canOpenSidebar = onBack == null
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun LoadingState(showAddonLogo: Boolean = true) {
    LoadingIndicator()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(NuvioTheme.spacing.xxl)
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            modifier = Modifier.size(NuvioTheme.spacing.xxxl),
            tint = NuvioTheme.colors.Error
        )

        Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = NuvioTheme.extendedColors.textSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(NuvioTheme.spacing.xl))

        var isFocused by remember { mutableStateOf(false) }
        Card(
            onClick = onRetry,
            modifier = Modifier.onFocusChanged { isFocused = it.isFocused },
            colors = CardDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundCard,
                focusedContainerColor = NuvioTheme.colors.Secondary
            ),
            border = CardDefaults.border(
                focusedBorder = Border(
                    border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                    shape = RoundedCornerShape(NuvioTheme.radii.sm)
                )
            ),
            shape = CardDefaults.shape(shape = RoundedCornerShape(NuvioTheme.radii.sm)),
            scale = CardDefaults.scale(focusedScale = 1.02f)
        ) {
            Text(
                text = stringResource(R.string.stream_retry),
                style = MaterialTheme.typography.labelLarge,
                color = if (isFocused) NuvioTheme.colors.OnSecondary else NuvioTheme.colors.TextPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(NuvioTheme.spacing.xxl)
    ) {
        Text(
            text = stringResource(R.string.stream_no_streams),
            style = MaterialTheme.typography.bodyLarge,
            color = NuvioTheme.extendedColors.textSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))

        Text(
            text = stringResource(R.string.stream_no_streams_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = NuvioTheme.extendedColors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun StreamsList(
    streams: List<Stream>,
    mediaRuntime: Int?,
    sharedStream: SharedStream?,
    partySource: PartySource?,
    onSharedStreamSelected: (Stream) -> Unit,
    onStreamSelected: (Stream) -> Unit,
    focusedStreamIndex: Int = 0,
    shouldRestoreFocusedStream: Boolean = false,
    onRestoreFocusedStreamHandled: () -> Unit = {},
    firstStreamFocusRequestId: Int = 0,
    availableAddons: List<String> = emptyList(),
    selectedAddonFilter: String? = null,
    showFileSizeBadges: Boolean = true,
    showAddonLogo: Boolean = true,
    badgePlacement: StreamBadgePlacement = StreamBadgePlacement.BOTTOM,
    hasBadgeRules: Boolean = false,
    orderedAddonNames: List<String> = emptyList(),
    onRequestChipFocus: (Int) -> Unit = {},
    onUserNavigatedFromFirstResult: () -> Unit = {},
    onFocusedStreamKeyChanged: (String?) -> Unit = {},
    onFocusChanged: (Boolean) -> Unit = {},
    onExpandStreams: () -> Unit = {},
    canOpenSidebar: Boolean = true
) {
    val openRail = LocalBigPictureOpenRail.current
    val sidebarExpanded = LocalSidebarExpanded.current
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val lastKeyRepeatDispatchRef = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val restoreFocusRequester = remember { FocusRequester() }
    val streamListState = rememberLazyListState()
    val streamKeys = remember(streams) {
        val seen = mutableMapOf<String, Int>()
        streams.map { stream ->
            val base = stream.stableKey(0)
            val occurrence = seen.getOrDefault(base, 0)
            seen[base] = occurrence + 1
            stream.stableKey(occurrence)
        }
    }
    val firstStreamKey = streamKeys.firstOrNull()
    val streamFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    remember(streamKeys) {
        val validKeys = streamKeys.toHashSet()
        streamFocusRequesters.keys.retainAll(validKeys)
    }
    var firstCardHasFocus by remember(firstStreamKey) { mutableStateOf(false) }
    val sharedFocusRequester = remember { FocusRequester() }
    var sharedCardHasFocus by remember { mutableStateOf(false) }
    val partySourceLabel = stringResource(R.string.party_source)

    var focusedStreamKey by remember { mutableStateOf<String?>(null) }
    var sidebarReturnKey by remember { mutableStateOf<String?>(null) }
    var sidebarReturnToShared by remember { mutableStateOf(false) }
    LaunchedEffect(sidebarExpanded) {
        if (sidebarExpanded) return@LaunchedEffect
        val returnKey = sidebarReturnKey
        val returnToShared = sidebarReturnToShared
        sidebarReturnKey = null
        sidebarReturnToShared = false
        if (returnKey == null && !returnToShared) return@LaunchedEffect

        // The rail restores focus to the content group first. Restore the exact row afterwards.
        repeat(2) { withFrameNanos { } }
        if (returnToShared && sharedStream != null) {
            sharedFocusRequester.requestFocus()
        } else if (returnKey != null) {
            val index = streamKeys.indexOf(returnKey)
            if (index < 0) return@LaunchedEffect
            val itemIndex = index + if (sharedStream == null) 0 else 1
            if (streamListState.layoutInfo.visibleItemsInfo.none { it.index == itemIndex }) {
                streamListState.scrollToItem(itemIndex)
                withFrameNanos { }
            }
            streamFocusRequesters[returnKey]?.requestFocus()
        }
    }

    val prevStreamKeysRef = remember { mutableStateOf(streamKeys) }

    LaunchedEffect(streamKeys) {
        val prevKeys = prevStreamKeysRef.value
        prevStreamKeysRef.value = streamKeys
        val key = focusedStreamKey
        if (key != null && prevKeys !== streamKeys) {
            val oldIndex = prevKeys.indexOf(key)
            val newIndex = streamKeys.indexOf(key)
            if (oldIndex >= 0 && newIndex >= 0 && oldIndex != newIndex && oldIndex > 0) {
                val shift = newIndex - oldIndex
                val correctedFirst = (streamListState.firstVisibleItemIndex + shift)
                    .coerceIn(0, (streamKeys.size - 1).coerceAtLeast(0))
                try {
                    streamListState.scrollToItem(correctedFirst, streamListState.firstVisibleItemScrollOffset)
                } catch (_: Exception) { }
                withFrameNanos { }
                runCatching { streamFocusRequesters[key]?.requestFocus() }
            }
        }
    }

    // Reset scroll position to the top when the addon filter changes (#2538).
    LaunchedEffect(selectedAddonFilter) {
        streamListState.scrollToItem(0)
    }

    LaunchedEffect(firstStreamFocusRequestId) {
        val requestedKey = firstStreamKey
        if (firstStreamFocusRequestId <= 0 || requestedKey == null) return@LaunchedEffect
        streamListState.scrollToItem(0)
        repeat(30) {
            withFrameNanos { }
            if (firstCardHasFocus || sharedCardHasFocus) return@LaunchedEffect
            runCatching {
                if (sharedStream != null) sharedFocusRequester.requestFocus()
                else streamFocusRequesters.getValue(requestedKey).requestFocus()
            }
        }
    }

    val sharedStreamUrl = sharedStream?.stream?.url
    LaunchedEffect(sharedStreamUrl) {
        if (sharedStreamUrl == null || shouldRestoreFocusedStream) return@LaunchedEffect
        streamListState.scrollToItem(0)
        repeat(30) {
            withFrameNanos { }
            if (sharedCardHasFocus) return@LaunchedEffect
            runCatching { sharedFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(shouldRestoreFocusedStream, focusedStreamIndex, streams.size) {
        if (!shouldRestoreFocusedStream) return@LaunchedEffect
        val targetIndex = sourceSelectionRestoreTarget(focusedStreamIndex, streams.size)
        if (targetIndex == null) {
            onRestoreFocusedStreamHandled()
            return@LaunchedEffect
        }
        repeat(2) { withFrameNanos { } }
        try {
            streamListState.scrollToItem(targetIndex)
            withFrameNanos { }
            restoreFocusRequester.requestFocus()
        } catch (_: Exception) {
        }
        onRestoreFocusedStreamHandled()
    }

    // Load more streams when scrolling near the bottom of the current page.
    val lastVisibleIndex = remember(streamListState) {
        androidx.compose.runtime.derivedStateOf {
            streamListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        }
    }
    LaunchedEffect(lastVisibleIndex.value, streams.size) {
        if (lastVisibleIndex.value >= streams.size - 20) {
            onExpandStreams()
        }
    }

    CompositionLocalProvider(LocalBringIntoViewSpec provides NuvioScrollDefaults.smoothScrollSpec) {
    LazyColumn(
        state = streamListState,
        modifier = Modifier
            .fillMaxSize()
            .onFocusChanged { onFocusChanged(it.hasFocus) }
            .onKeyEvent { event ->
                if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onKeyEvent false

                // Throttle rapid key repeats (long-press)
                if (event.nativeKeyEvent.repeatCount > 0) {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastKeyRepeatDispatchRef.get() < 112L) return@onKeyEvent true
                    lastKeyRepeatDispatchRef.set(now)
                }
                if (event.key == Key.DirectionDown) {
                    onUserNavigatedFromFirstResult()
                }
                val towardSidebar = if (isRtl) Key.DirectionRight else Key.DirectionLeft
                if (!canOpenSidebar || event.key != towardSidebar) return@onKeyEvent false
                if (event.nativeKeyEvent.repeatCount == 0) {
                    sidebarReturnToShared = sharedCardHasFocus
                    sidebarReturnKey = focusedStreamKey.takeUnless { sharedCardHasFocus }
                    openRail()
                }
                true
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    ) {
        sharedStream?.let { shared ->
            item(key = "party_shared_stream") {
                Column(
                    modifier = Modifier.padding(vertical = NuvioTheme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.party_shared_by, shared.hostName),
                        style = MaterialTheme.typography.labelLarge,
                        color = NuvioTheme.colors.TextSecondary,
                        modifier = Modifier.padding(start = NuvioTheme.spacing.xs)
                    )
                    StreamProviderHeader(streamProviderHeader(shared.stream))
                    StreamCard(
                        stream = shared.stream,
                        mediaRuntime = mediaRuntime,
                        showFileSizeBadges = showFileSizeBadges,
                        showAddonLogo = showAddonLogo,
                        badgePlacement = badgePlacement,
                        onClick = { onSharedStreamSelected(shared.stream) },
                        focusRequester = sharedFocusRequester,
                        onFocusChanged = { focused -> sharedCardHasFocus = focused },
                        onUpKey = {
                            val idx = if (selectedAddonFilter == null) 0
                                      else orderedAddonNames.indexOf(selectedAddonFilter) + 1
                            onRequestChipFocus(idx)
                        },
                        outlined = true
                    )
                }
            }
        }
        itemsIndexed(streams, key = { index, _ ->
            streamKeys[index]
        }) { index, stream ->
            val isPartySource = partySource?.matches(stream) == true
            StreamCard(
                stream = stream,
                mediaRuntime = mediaRuntime,
                showFileSizeBadges = showFileSizeBadges,
                showAddonLogo = showAddonLogo,
                badgePlacement = badgePlacement,
                reserveBadgeSpace = hasBadgeRules && stream.badges.isEmpty(),
                label = partySourceLabel.takeIf { isPartySource },
                onClick = { onStreamSelected(stream) },
                focusRequester = when {
                    shouldRestoreFocusedStream && index == focusedStreamIndex.coerceIn(0, (streams.lastIndex).coerceAtLeast(0)) -> restoreFocusRequester
                    else -> streamFocusRequesters.getOrPut(streamKeys[index]) { FocusRequester() }
                },
                onFocusChanged = { focused ->
                    if (focused) {
                        focusedStreamKey = streamKeys.getOrNull(index)
                        onFocusedStreamKeyChanged(focusedStreamKey)
                    }
                    if (index == 0) {
                        firstCardHasFocus = focused
                    }
                },
                onUpKey = if (index == 0 && sharedStream == null) {{
                    val idx = if (selectedAddonFilter == null) 0
                              else orderedAddonNames.indexOf(selectedAddonFilter) + 1
                    onRequestChipFocus(idx)
                }} else null
            )
        }
    }
    }
}

@Composable
private fun StreamProviderHeader(sourceName: String?) {
    sourceName?.let { sourceName ->
        Text(
            text = sourceName,
            modifier = Modifier.padding(start = NuvioTheme.spacing.lg),
            style = MaterialTheme.typography.labelSmall.copy(
                textDirection = sourceName.contentTextDirection()
            ),
            color = NuvioTheme.extendedColors.textSecondary
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun StreamCard(
    stream: Stream,
    mediaRuntime: Int?,
    showFileSizeBadges: Boolean,
    showAddonLogo: Boolean,
    badgePlacement: StreamBadgePlacement,
    reserveBadgeSpace: Boolean = false,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    onUpKey: (() -> Unit)? = null,
    outlined: Boolean = false,
    label: String? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val unknownStreamLabel = stringResource(R.string.stream_unknown)
    val cardMetadata = remember(stream) { StreamSourceCardPresentation.from(stream) }
    val streamName = cardMetadata.fileName.ifBlank { unknownStreamLabel }
    val detectedBadges by produceState(
        initialValue = emptyList<StreamBadge>(),
        stream,
        context
    ) {
        value = withContext(Dispatchers.Default) {
            StreamFormatBadgeCatalog.detect(context, stream)
        }
    }
    val cardBadges = remember(detectedBadges, stream.badges) {
        (detectedBadges + stream.badges).distinctBy { badge ->
            badge.imageURL.takeIf(String::isNotBlank) ?: badge.name.lowercase()
        }
    }
    val hasBadges = cardBadges.any { it.imageURL.isNotBlank() } || reserveBadgeSpace
    val sourceLabel = remember(stream.addonName, stream.pluginSourceName, unknownStreamLabel) {
        val addonName = stream.addonName.trim()
        val pluginSource = stream.pluginSourceName
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(addonName, ignoreCase = true) }
        listOfNotNull(addonName.takeIf(String::isNotEmpty), pluginSource)
            .joinToString(" | ")
            .ifBlank { unknownStreamLabel }
    }
    val sourceSummary = stringResource(R.string.sources_presented_by, sourceLabel)
    val sizeLabel = if (showFileSizeBadges) {
        when {
            cardMetadata.sizeBytes != null && cardMetadata.folderSizeBytes != null -> stringResource(
                R.string.sources_size_with_folder,
                android.text.format.Formatter.formatFileSize(context, cardMetadata.sizeBytes),
                android.text.format.Formatter.formatFileSize(context, cardMetadata.folderSizeBytes)
            )
            cardMetadata.sizeBytes != null -> stringResource(
                R.string.sources_size_detail,
                android.text.format.Formatter.formatFileSize(context, cardMetadata.sizeBytes)
            )
            cardMetadata.folderSizeBytes != null -> stringResource(
                R.string.sources_folder_size_detail,
                android.text.format.Formatter.formatFileSize(context, cardMetadata.folderSizeBytes)
            )
            else -> null
        }
    } else {
        null
    }
    val metadataLine = listOfNotNull(
        sizeLabel,
        cardMetadata.indexer?.let { stringResource(R.string.sources_indexer_detail, it) },
        (cardMetadata.durationSeconds ?: mediaRuntime?.times(60L))?.let {
            stringResource(R.string.sources_duration_detail, formatPickerRuntime((it / 60).toInt()).takeIf { _ -> it >= 60 } ?: "${it}s")
        }
    ).joinToString(" | ")
    val languageLine = listOfNotNull(
        cardMetadata.languages.takeIf { it.isNotEmpty() }
            ?.let { stringResource(R.string.sources_languages_detail, it.joinToString(", ")) },
        cardMetadata.subtitles.takeIf { it.isNotEmpty() }
            ?.let { stringResource(R.string.sources_subtitles_detail, it.joinToString(", ")) }
    ).joinToString(" | ")
    val seedersColor = when {
        cardMetadata.seeders == null -> Color.White.copy(alpha = 0.85f)
        cardMetadata.seeders == 0 -> NuvioTheme.colors.Error
        cardMetadata.seeders < 10 -> Color(0xFFFFC46B)
        else -> Color(0xFF8ED9A2)
    }
    val cardShape = RoundedCornerShape(16.dp)


    val logoDecodeSize = with(density) { 72.dp.roundToPx() }
    val addonLogoModel = remember(context, stream.addonLogo, logoDecodeSize) {
        stream.addonLogo?.let { logo ->
            ImageRequest.Builder(context)
                .data(logo)
                .size(width = logoDecodeSize, height = logoDecodeSize)
                .memoryCacheKey("${logo}_${logoDecodeSize}x${logoDecodeSize}")
                .crossfade(false)
                .build()
        }
    }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                onFocusChanged?.invoke(it.isFocused)
            }
            .then(if (onUpKey != null) Modifier.onKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN && event.key == Key.DirectionUp) {
                    onUpKey(); true
                } else false
            } else Modifier),
        colors = CardDefaults.colors(
            containerColor = Color.Black.copy(alpha = 0.62f),
            focusedContainerColor = Color.Black.copy(alpha = 0.72f)
        ),
        shape = CardDefaults.shape(shape = cardShape),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = if (outlined) 0.35f else 0.065f)), shape = cardShape),
            focusedBorder = Border(BorderStroke(2.dp, Color.White.copy(alpha = 0.68f)), shape = cardShape)
        ),
        scale = CardDefaults.scale(focusedScale = 1f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showAddonLogo) PickerProviderLogo(addonLogoModel)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hasBadges && badgePlacement == StreamBadgePlacement.TOP) {
                    if (cardBadges.isNotEmpty()) {
                        PickerFormatBadges(cardBadges)
                    } else {
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                    Spacer(modifier = Modifier.height(NuvioTheme.spacing.xxs))
                }

                Row(
                    modifier = Modifier.align(streamName.contentTextDirection().toAbsoluteAlignment()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
                ) {
                    if (cardMetadata.isPriority) {
                        Icon(Icons.Default.Bolt, null, Modifier.size(15.dp), tint = Color(0xFFFBBF24))
                        Text(
                            text = stringResource(R.string.sources_priority),
                            style = pickerText(13),
                            color = Color(0xFFFFC46B)
                        )
                        Text(
                            text = "·",
                            style = pickerText(13),
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    Text(
                        text = streamName,
                        modifier = Modifier.weight(1f),
                        style = pickerText(16, 780).copy(
                            textDirection = streamName.contentTextDirection()
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (label != null) {
                        Text(
                            text = label,
                            style = pickerText(13),
                            color = NuvioTheme.colors.Secondary,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = sourceSummary,
                    style = pickerText(13).copy(
                        textDirection = sourceSummary.contentTextDirection()
                    ),
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (metadataLine.isNotBlank()) {
                    Text(
                        text = metadataLine,
                        style = pickerText(13),
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (cardMetadata.isTorrent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
                    ) {
                        Text(
                            text = cardMetadata.seeders?.let {
                                stringResource(R.string.sources_seeders_count, it)
                            } ?: stringResource(R.string.sources_seeders_unknown),
                            style = pickerText(13),
                            color = seedersColor
                        )
                        Text(
                            text = stringResource(R.string.sources_torrent),
                            style = pickerText(13),
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                if (languageLine.isNotBlank()) {
                    Text(
                        text = languageLine,
                        style = pickerText(13),
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasBadges && badgePlacement == StreamBadgePlacement.BOTTOM) {
                    if (cardBadges.isNotEmpty()) {
                        PickerFormatBadges(cardBadges)
                    } else {
                        Spacer(modifier = Modifier.height(22.dp))
                    }
                }
            }

        }
    }
}


@Composable
internal fun PlayerChoiceDialog(
    onInternalSelected: () -> Unit,
    onExternalSelected: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(NuvioTheme.radii.xl))
                .background(NuvioTheme.colors.BackgroundCard)
        ) {
            Column(
                modifier = Modifier
                    .width(400.dp)
                    .padding(NuvioTheme.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.stream_player_picker_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White.copy(alpha = 0.94f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(NuvioTheme.spacing.xl))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.lg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    var internalFocused by remember { mutableStateOf(false) }
                    Card(
                        onClick = onInternalSelected,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .onFocusChanged { internalFocused = it.isFocused },
                        colors = CardDefaults.colors(
                            containerColor = NuvioTheme.colors.BackgroundElevated,
                            focusedContainerColor = NuvioTheme.colors.Secondary
                        ),
                        border = CardDefaults.border(
                            focusedBorder = Border(
                                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                                shape = RoundedCornerShape(NuvioTheme.radii.md)
                            )
                        ),
                        shape = CardDefaults.shape(shape = RoundedCornerShape(NuvioTheme.radii.md)),
                        scale = CardDefaults.scale(focusedScale = 1.05f)
                    ) {
                        Text(
                            text = stringResource(R.string.stream_player_internal),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (internalFocused) NuvioTheme.colors.OnSecondary else Color.White.copy(alpha = 0.94f),
                            modifier = Modifier
                                .padding(horizontal = NuvioTheme.spacing.lg, vertical = 14.dp)
                                .fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }

                    var externalFocused by remember { mutableStateOf(false) }
                    Card(
                        onClick = onExternalSelected,
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { externalFocused = it.isFocused },
                        colors = CardDefaults.colors(
                            containerColor = NuvioTheme.colors.BackgroundElevated,
                            focusedContainerColor = NuvioTheme.colors.Secondary
                        ),
                        border = CardDefaults.border(
                            focusedBorder = Border(
                                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                                shape = RoundedCornerShape(NuvioTheme.radii.md)
                            )
                        ),
                        shape = CardDefaults.shape(shape = RoundedCornerShape(NuvioTheme.radii.md)),
                        scale = CardDefaults.scale(focusedScale = 1.05f)
                    ) {
                        Text(
                            text = stringResource(R.string.stream_player_external),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (externalFocused) NuvioTheme.colors.OnSecondary else Color.White.copy(alpha = 0.94f),
                            modifier = Modifier
                                .padding(horizontal = NuvioTheme.spacing.lg, vertical = 14.dp)
                                .fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
