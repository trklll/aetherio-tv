package com.nuvio.tv.ui.screens.player

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.isPlaceholder
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.screens.detail.BigPictureDetailLayout
import com.nuvio.tv.ui.screens.detail.EpisodeCard
import com.nuvio.tv.ui.screens.detail.EpisodeDescriptionContent
import com.nuvio.tv.ui.screens.detail.LocalBigPictureDetailLayout
import com.nuvio.tv.ui.screens.detail.detailTextStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal fun Video.shelfKey() = "${season}:${episode}:$id"

internal const val EPISODE_SHELF_MOTION_MS = 300
internal val EpisodeShelfEasing = CubicBezierEasing(0.22f, 0.72f, 0.23f, 1f)

@Composable
internal fun EpisodeRowOverlay(
    uiState: PlayerUiState,
    scale: Float,
    active: Boolean,
    progressByEpisode: Map<Pair<Int, Int>, WatchProgress>,
    listState: LazyListState,
    returnEpisodeKey: String?,
    onEpisodeSelected: (Video) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = BigPictureDetailLayout(scale * 1.2f)
    val selectedSeason = uiState.episodesSelectedSeason ?: uiState.currentSeason
    val episodes = remember(uiState.episodes, uiState.tmdbEpisodeEnrichments, selectedSeason) {
        PlayerEpisodeRowPolicy.episodesForSeason(
            PlayerEpisodeRowPolicy.mergeTmdbMetadata(uiState.episodes, uiState.tmdbEpisodeEnrichments),
            selectedSeason,
        ).distinctBy(Video::shelfKey)
    }
    val initialEpisode = uiState.currentEpisode.takeIf { selectedSeason == uiState.currentSeason }
    val initialIndex = PlayerEpisodeRowPolicy.initialFocusIndex(episodes, selectedSeason, initialEpisode)
    val headerRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ids = remember(episodes) { episodes.map { it.shelfKey() } }
    val requesters = remember(ids) { ids.associateWith { FocusRequester() } }
    var lastFocusedKey by remember(selectedSeason) { mutableStateOf<String?>(null) }
    var headerFocused by remember { mutableStateOf(false) }
    var horizontalScroll by remember { mutableStateOf<Job?>(null) }
    var entryFocusAssigned by remember { mutableStateOf(false) }
    val inset = layout.mediaDp(80f)

    LaunchedEffect(active, initialIndex, ids, returnEpisodeKey) {
        if (!active) {
            entryFocusAssigned = false
            horizontalScroll?.cancel()
            return@LaunchedEffect
        }
        if (entryFocusAssigned) return@LaunchedEffect
        val index = returnEpisodeKey?.let(ids::indexOf)?.takeIf { it >= 0 } ?: initialIndex
        val key = ids.getOrNull(index)
        val requester = key?.let(requesters::get)
        if (requester != null) {
            if (listState.layoutInfo.visibleItemsInfo.none { it.key == key }) {
                listState.scrollToItem(index)
            }
            repeat(12) {
                withFrameNanos { }
                if (runCatching { requester.requestFocus() }.getOrDefault(false)) {
                    entryFocusAssigned = true
                    return@LaunchedEffect
                }
            }
        }
        withFrameNanos { }
        runCatching { headerRequester.requestFocus() }
    }

    fun focusEpisode(index: Int, fromIndex: Int = index) {
        val episode = episodes.getOrNull(index) ?: return
        if (horizontalScroll?.isActive == true) return
        val requester = requesters.getValue(episode.shelfKey())
        if (listState.layoutInfo.visibleItemsInfo.any { it.index == index } &&
            runCatching { requester.requestFocus() }.getOrDefault(false)
        ) return
        horizontalScroll = scope.launch {
            listState.animateScrollToItem(minOf(index, fromIndex))
            withFrameNanos { }
            runCatching { requester.requestFocus() }
        }
    }

    CompositionLocalProvider(LocalBigPictureDetailLayout provides layout) {
        Column(
            modifier.fillMaxWidth().background(
                Brush.verticalGradient(0f to Color.Transparent, 0.36f to Color.Black.copy(alpha = 0.59f),
                    1f to Color.Black.copy(alpha = 0.85f))
            ).padding(top = layout.dp(34), bottom = layout.dp(36)),
        ) {
            Row(
                modifier = Modifier.padding(start = inset - 16.dp * scale, end = inset)
                    .focusRequester(headerRequester)
                    .onFocusChanged { headerFocused = it.isFocused }
                    .onPreviewKeyEvent { event ->
                        val key = event.nativeKeyEvent
                        if (key.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                        when (key.keyCode) {
                            KeyEvent.KEYCODE_DPAD_UP -> if (key.repeatCount == 0) onClose()
                            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> if (key.repeatCount == 0) {
                                val previous = episodes.indexOfFirst { it.shelfKey() == lastFocusedKey }
                                focusEpisode(previous.takeIf { it >= 0 } ?: initialIndex)
                            }
                            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> Unit
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    }
                    .focusProperties { canFocus = active }
                    .focusable(),
                horizontalArrangement = Arrangement.spacedBy(layout.dp(14)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EpisodeShelfTitle(scale = scale, focused = headerFocused)
                if (selectedSeason != null) {
                    Text(
                        stringResource(R.string.episodes_season, selectedSeason),
                        style = detailTextStyle(20, 24, FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }

            val rowHeight = layout.episodeCardHeight + layout.dp(168)
            if (episodes.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(rowHeight), contentAlignment = Alignment.Center) {
                    if (uiState.isLoadingEpisodes) LoadingIndicator()
                    else Text(
                        uiState.episodesError ?: stringResource(R.string.episodes_panel_no_episodes),
                        color = Color.White.copy(alpha = 0.82f),
                        style = detailTextStyle(18, 24),
                    )
                }
            } else {
                NuvioLazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(layout.shelfItemGap),
                    contentPadding = PaddingValues(start = inset, end = inset, top = layout.dp(18)),
                    modifier = Modifier.fillMaxWidth().height(rowHeight),
                ) {
                    itemsIndexed(episodes, key = { _, episode -> episode.shelfKey() }) { index, episode ->
                        val current = episode.season == uiState.currentSeason && episode.episode == uiState.currentEpisode
                        val artwork = episode.thumbnail?.takeUnless { it.isBlank() || it.isPlaceholder() }
                            ?: if (current) uiState.tmdbEpisodeThumbnailUrl ?: uiState.episodeThumbnailUrl else null
                        val card = episode.copy(
                            thumbnail = artwork,
                            runtime = episode.runtime ?: uiState.pauseRuntimeMinutes.takeIf { current },
                        )
                        val progress = episode.season?.let { season ->
                            episode.episode?.let { number -> progressByEpisode[season to number] }
                        }
                        var focused by remember { mutableStateOf(false) }
                        Column(Modifier.width(layout.episodeCardWidth).zIndex(if (focused) 1f else 0f)) {
                            EpisodeCard(
                                episode = card,
                                watchProgress = progress,
                                blurUnwatched = uiState.blurUnwatchedEpisodes,
                                layout = layout,
                                fallbackImage = uiState.backdrop,
                                modifier = Modifier.onPreviewKeyEvent { event ->
                                    val key = event.nativeKeyEvent
                                    if (key.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                                    when (key.keyCode) {
                                        KeyEvent.KEYCODE_DPAD_UP -> {
                                            if (key.repeatCount == 0) {
                                                horizontalScroll?.cancel()
                                                onClose()
                                            }
                                            true
                                        }
                                        KeyEvent.KEYCODE_DPAD_DOWN -> true
                                        else -> false
                                    }
                                },
                                onClick = { onEpisodeSelected(episode) },
                                upFocusRequester = null,
                                onNavigateUp = null,
                                onNavigateSideways = { key ->
                                    val forward = (key.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) != isRtl
                                    focusEpisode(index + if (forward) 1 else -1, index)
                                },
                                focusRequester = requesters.getValue(episode.shelfKey()),
                                isCurrentEpisode = current,
                                isFocusEnabled = active,
                                onFocusChanged = {
                                    focused = it
                                    if (it) lastFocusedKey = episode.shelfKey()
                                },
                            )
                            AnimatedVisibility(
                                visible = focused,
                                enter = fadeIn(tween(220, delayMillis = 45, easing = EpisodeShelfEasing)),
                                exit = fadeOut(tween(120)),
                                modifier = Modifier.padding(
                                    top = layout.episodeCardHeight * ((layout.episodeCardFocusScale - 1f) / 2f) + layout.dp(6)
                                ),
                            ) {
                                EpisodeDescriptionContent(
                                    episode = episode,
                                    ageRating = uiState.playbackAgeRating ?: "NR",
                                    modifier = Modifier.background(
                                        Color.White.copy(alpha = 0.10f), RoundedCornerShape(layout.dp(16))
                                    ),
                                    overviewMaxLines = 3,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EpisodeShelfTitle(scale: Float, focused: Boolean, modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.episodes_panel_title),
        style = androidx.tv.material3.MaterialTheme.typography.titleMedium.copy(
            fontSize = (28 * scale).sp,
            lineHeight = (34 * scale).sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = if (focused) Color.Black else Color.White,
        modifier = modifier.background(Color.White.copy(alpha = if (focused) 1f else 0.14f), CircleShape)
            .padding(horizontal = 16.dp * scale, vertical = 3.dp * scale),
    )
}
