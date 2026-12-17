package com.nuvio.tv.ui.screens.detail

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.Popup
import com.nuvio.tv.core.util.parseEpisodeReleaseLocalDate
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import com.nuvio.tv.R
import com.nuvio.tv.LocalBigPictureNavigationKeyIsRepeat
import com.nuvio.tv.LocalBigPictureOpenRail
import com.nuvio.tv.bigPictureRailFocusTarget
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.ui.components.LightweightCard
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.screens.player.playerGlassSurface
import androidx.compose.ui.draw.shadow
import java.util.Locale
import com.nuvio.tv.ui.util.localizeEpisodeTitle
import com.nuvio.tv.ui.util.rememberLongPressKeyTracker

private const val EPISODE_CARD_CONTENT_TYPE = "episode_card"
private const val EPISODE_SCROLL_REPEAT_THROTTLE_MS = 80L
private const val EPISODE_RESTORE_FALLBACK_MS = 250L
private const val EPISODE_RESTORE_FOCUS_ATTEMPTS = 24
private const val SEASON_EDGE_PIN_COUNT = 4

@OptIn(ExperimentalTvMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun SeasonTabs(
    seasons: List<Int>,
    selectedSeason: Int,
    onSeasonSelected: (Int) -> Unit,
    onSeasonLongPress: (Int) -> Unit = {},
    selectedTabFocusRequester: FocusRequester,
    onNavigateUp: (() -> Unit)? = null,
    downFocusRequester: FocusRequester? = null,
    isFocusEnabled: Boolean = true,
    onTabFocused: () -> Unit = {}
) {
    // Move season 0 (specials) to the end
    val sortedSeasons = remember(seasons) {
        val regularSeasons = seasons.filter { it > 0 }.sorted()
        val specials = seasons.filter { it == 0 }
        regularSeasons + specials
    }

    val layout = currentBigPictureDetailLayout()
    val tabShape = CircleShape
    val tabBorder = CardDefaults.border(focusedBorder = Border.None)
    val tabScale = CardDefaults.scale(focusedScale = 1.025f)
    val tabTextStyle = detailTextStyle(16, 16, FontWeight.Bold).copy(shadow = null)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val initialSeasonIndex = remember(sortedSeasons, selectedSeason) {
        (sortedSeasons.indexOf(selectedSeason) - (SEASON_EDGE_PIN_COUNT - 1)).coerceAtLeast(0)
    }
    val lazyListState = rememberLazyListState(initialFirstVisibleItemIndex = initialSeasonIndex)

    var suppressFocusSwitch by remember { mutableStateOf(false) }
    var lastAppliedSeason by remember { mutableStateOf(selectedSeason) }
    var lastFocusedSeason by remember { mutableStateOf(selectedSeason) }
    val seasonFocusRequesters = remember { mutableMapOf<Int, FocusRequester>() }
    // Clear suppress whenever selectedSeason actually settles (composition runs
    // with the new value). This guarantees reset even if the scroll coroutine is cancelled.
    if (lastAppliedSeason != selectedSeason) {
        lastAppliedSeason = selectedSeason
        suppressFocusSwitch = false
        lastFocusedSeason = selectedSeason
    }

    var pendingSeason by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pendingSeason) {
        val target = pendingSeason ?: return@LaunchedEffect
        delay(150)
        if (pendingSeason != target) return@LaunchedEffect
        onSeasonSelected(target)
        if (pendingSeason == target) pendingSeason = null
    }

    LaunchedEffect(sortedSeasons, selectedSeason) {
        val selectedIndex = sortedSeasons.indexOf(selectedSeason)
        if (selectedIndex < 0) return@LaunchedEffect
        val lastIndex = sortedSeasons.lastIndex
        val pinToStart = selectedIndex < SEASON_EDGE_PIN_COUNT
        val pinToEnd = selectedIndex > lastIndex - SEASON_EDGE_PIN_COUNT
        var attempts = 0
        while (attempts < 2) {
            attempts++
            val info = snapshotFlow { lazyListState.layoutInfo }
                .first { it.visibleItemsInfo.isNotEmpty() }
            val visible = info.visibleItemsInfo
            val contentEnd = info.viewportEndOffset - info.afterContentPadding
            if (pinToStart) {
                if (lazyListState.firstVisibleItemIndex != 0 || lazyListState.firstVisibleItemScrollOffset != 0) {
                    suppressFocusSwitch = true
                    lazyListState.scrollToItem(0)
                    suppressFocusSwitch = false
                }
                return@LaunchedEffect
            }
            if (pinToEnd) {
                val lastItem = visible.firstOrNull { it.index == lastIndex }
                if (lastItem == null) {
                    suppressFocusSwitch = true
                    lazyListState.scrollToItem(
                        lastIndex,
                        scrollOffset = -(contentEnd - visible.last().size).coerceAtLeast(0)
                    )
                    suppressFocusSwitch = false
                    snapshotFlow { lazyListState.layoutInfo }
                        .first { it.visibleItemsInfo.any { it.index == lastIndex } }
                    continue
                }
                if (lastItem.offset + lastItem.size > contentEnd) {
                    suppressFocusSwitch = true
                    lazyListState.scrollToItem(
                        lastIndex,
                        scrollOffset = -(contentEnd - lastItem.size)
                    )
                    suppressFocusSwitch = false
                }
                return@LaunchedEffect
            }
            val item = visible.firstOrNull { it.index == selectedIndex }
            if (item == null) {
                suppressFocusSwitch = true
                if (selectedIndex > visible.last().index) {
                    lazyListState.scrollToItem(
                        selectedIndex,
                        scrollOffset = -(contentEnd - visible.last().size).coerceAtLeast(0)
                    )
                } else {
                    lazyListState.scrollToItem(selectedIndex)
                }
                suppressFocusSwitch = false
                snapshotFlow { lazyListState.layoutInfo }
                    .first { it.visibleItemsInfo.any { it.index == selectedIndex } }
                continue
            }
            when {
                item.offset < 0 -> {
                    suppressFocusSwitch = true
                    lazyListState.scrollToItem(selectedIndex)
                    suppressFocusSwitch = false
                }
                item.offset + item.size > contentEnd -> {
                    suppressFocusSwitch = true
                    lazyListState.scrollToItem(
                        selectedIndex,
                        scrollOffset = -(contentEnd - item.size)
                    )
                    suppressFocusSwitch = false
                }
            }
            break
        }
    }

    val restorerRequester = remember(lastFocusedSeason, selectedSeason, selectedTabFocusRequester) {
        when {
            lastFocusedSeason == selectedSeason -> selectedTabFocusRequester
            else -> seasonFocusRequesters.getOrPut(lastFocusedSeason) { FocusRequester() }
        }
    }

    NuvioLazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .detailRowNavigation()
            .focusRestorer {
                if (suppressFocusSwitch || pendingSeason != null) {
                    FocusRequester.Cancel
                } else {
                    restorerRequester
                }
            }
            .focusGroup(),
        state = lazyListState,
        contentPadding = PaddingValues(start = layout.gutter, end = layout.gutter, top = layout.dp(4), bottom = layout.dp(32)),
        horizontalArrangement = Arrangement.spacedBy(layout.dp(10))
    ) {
        items(sortedSeasons, key = { it }) { season ->
            val isSelected = season == selectedSeason
            val isRightEdge = if (isRtl) season == sortedSeasons.first() else season == sortedSeasons.last()
            val isLeftEdge = if (isRtl) season == sortedSeasons.last() else season == sortedSeasons.first()
            var isFocused by remember { mutableStateOf(false) }
            var longPressTriggered by remember { mutableStateOf(false) }
            val longPressKeyTracker = rememberLongPressKeyTracker()
            val seasonFocusRequester = if (isSelected) {
                selectedTabFocusRequester
            } else {
                remember(season) { seasonFocusRequesters.getOrPut(season) { FocusRequester() } }
            }

            Card(
                onClick = {
                    if (longPressTriggered) {
                        longPressTriggered = false
                    } else {
                        onSeasonSelected(season)
                    }
                },
                modifier = Modifier
                    .bigPictureRailFocusTarget(seasonFocusRequester)
                    .focusProperties {
                        canFocus = isFocusEnabled
                        if (isRightEdge) right = FocusRequester.Cancel
                        if (isLeftEdge) left = FocusRequester.Cancel
                        if (isSelected && downFocusRequester != null) {
                            down = downFocusRequester
                        }
                    }
                    .onFocusChanged {
                    val nowFocused = it.isFocused
                    isFocused = nowFocused
                    if (nowFocused) {
                        onTabFocused()
                        lastFocusedSeason = season
                        if (!isSelected && !suppressFocusSwitch) {
                            pendingSeason = season
                        }
                    }
                }
                    .onPreviewKeyEvent { event ->
                        val native = event.nativeKeyEvent
                        if (native.action == AndroidKeyEvent.ACTION_DOWN) {
                            if (native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP && onNavigateUp != null) {
                                onNavigateUp()
                                return@onPreviewKeyEvent true
                            }
                            if (native.keyCode == AndroidKeyEvent.KEYCODE_MENU) {
                                longPressTriggered = true
                                onSeasonLongPress(season)
                                return@onPreviewKeyEvent true
                            }
                        }
                        if (longPressKeyTracker.handle(native, ::isSelectKey) {
                                longPressTriggered = true
                                onSeasonLongPress(season)
                            }
                        ) {
                            if (native.action == AndroidKeyEvent.ACTION_UP) {
                                longPressTriggered = false
                            }
                            return@onPreviewKeyEvent true
                        }
                        if (native.action == AndroidKeyEvent.ACTION_UP &&
                            longPressTriggered &&
                            (isSelectKey(native.keyCode) || native.keyCode == AndroidKeyEvent.KEYCODE_MENU)
                        ) {
                            longPressTriggered = false
                            return@onPreviewKeyEvent true
                        }
                        false
                    }
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                    },
                shape = CardDefaults.shape(shape = tabShape),
                colors = CardDefaults.colors(
                    containerColor = if (isSelected) Color.White.copy(alpha = 0.13f) else Color.Transparent,
                    focusedContainerColor = Color.White
                ),
                border = tabBorder,
                scale = tabScale
            ) {
                Text(
                    text = if (season == 0) stringResource(R.string.episodes_specials) else stringResource(R.string.episodes_season, season),
                    style = tabTextStyle,
                    color = when {
                        isFocused -> Color.Black
                        isSelected -> Color.White.copy(alpha = 0.94f)
                        else -> Color.White.copy(alpha = 0.76f)
                    },
                    modifier = Modifier.padding(vertical = layout.dp(9), horizontal = layout.dp(14))
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun EpisodesRow(
    episodes: List<Video>,
    bigPictureLayout: BigPictureDetailLayout,
    fallbackImage: String?,
    episodeProgressMap: Map<Pair<Int, Int>, com.nuvio.tv.domain.model.WatchProgress> = emptyMap(),
    watchedEpisodes: Set<Pair<Int, Int>> = emptySet(),
    episodeWatchedPendingKeys: Set<String> = emptySet(),
    blurUnwatchedEpisodes: Boolean = false,
    onEpisodeClick: (Video) -> Unit,
    canPlayEpisode: (Video) -> Boolean = { true },
    onEpisodeManualPlayClick: (Video) -> Unit = onEpisodeClick,
    onEpisodeStartFromBeginningClick: (Video) -> Unit = onEpisodeClick,
    onToggleEpisodeWatched: (Video) -> Unit,
    showManualPlayOption: Boolean = false,
    onMarkSeasonWatched: (Int) -> Unit = {},
    onMarkSeasonUnwatched: (Int) -> Unit = {},
    isSeasonFullyWatched: Boolean = false,
    selectedSeason: Int = 1,
    onOpenEpisodeComments: (Video) -> Unit = {},
    showOpenEpisodeComments: Boolean = false,
    onMarkPreviousEpisodesWatched: (Video) -> Unit = {},
    onMarkPreviousEpisodesUnwatched: (Video) -> Unit = {},
    upFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester? = null,
    episodeFocusRequesters: MutableMap<String, FocusRequester> = mutableMapOf(),
    descriptionFocusRequesters: Map<String, FocusRequester>,
    ageRating: String?,
    onDescriptionClick: (Video, FocusRequester) -> Unit,
    onDescriptionFocused: (String) -> Unit,
    restoreEpisodeId: String? = null,
    restoreFocusToken: Int = 0,
    onRestoreFocusHandled: () -> Unit = {},
    onEpisodeFocused: (episodeId: String) -> Unit = {},
    scrollToEpisodeId: String? = null,
    onScrollToEpisodeHandled: () -> Unit = {},
    anchorEpisodeId: String? = null,
    onNavigateUp: (() -> Unit)? = null,
    crossSeasonTarget: String? = null,
    onCrossSeasonFocusSettled: () -> Unit = {},
    windowResetKey: String? = null,
    onRowFocusChanged: (Boolean) -> Unit = {}
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dedupedEpisodes = remember(episodes) { episodes.distinctBy { it.id } }
    val navigationKeyIsRepeat = LocalBigPictureNavigationKeyIsRepeat.current
    val openRail = LocalBigPictureOpenRail.current
    val coroutineScope = rememberCoroutineScope()
    var horizontalFocusJob by remember { mutableStateOf<Job?>(null) }
    var optionsEpisode by remember { mutableStateOf<Video?>(null) }
    var episodeMenuReturnId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(episodeMenuReturnId) {
        val id = episodeMenuReturnId ?: return@LaunchedEffect
        episodeFocusRequesters[id]?.requestFocusAfterFrames()
        episodeMenuReturnId = null
    }
    val layout = bigPictureLayout
    val density = LocalDensity.current
    val rowPrefetchStrategy = remember { LazyListPrefetchStrategy(nestedPrefetchItemCount = 2) }
    val initialEpisodeIndex = remember(dedupedEpisodes, restoreEpisodeId, scrollToEpisodeId, anchorEpisodeId) {
        val initialEpisodeId = restoreEpisodeId ?: scrollToEpisodeId ?: anchorEpisodeId
        val targetIndex = dedupedEpisodes.indexOfFirst { it.id == initialEpisodeId }
        if (restoreEpisodeId != null) {
            (targetIndex - 1).coerceAtLeast(0)
        } else {
            targetIndex.coerceAtLeast(0)
        }
    }
    val lazyListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialEpisodeIndex,
        prefetchStrategy = rowPrefetchStrategy
    )
    LaunchedEffect(crossSeasonTarget, dedupedEpisodes) {
        val target = crossSeasonTarget ?: return@LaunchedEffect
        val index = dedupedEpisodes.indexOfFirst { it.id == target }
        if (index < 0) return@LaunchedEffect
        lazyListState.scrollToItem(index)
        val requester = episodeFocusRequesters[target] ?: return@LaunchedEffect
        if (requester.requestFocusAfterFrames()) onCrossSeasonFocusSettled()
    }
    val episodeWindowIds = remember(dedupedEpisodes) { dedupedEpisodes.map { it.id } }
    lazyListState.keepDetailRowWindow(
        itemIds = episodeWindowIds,
        lazyKeyAt = { index -> dedupedEpisodes.getOrNull(index)?.id },
        resetKey = windowResetKey
    )
    var lastHorizontalKeyRepeatTime by remember { mutableStateOf(0L) }
    val episodeIds = remember(dedupedEpisodes) { dedupedEpisodes.mapTo(mutableSetOf()) { it.id } }
    LaunchedEffect(episodeIds, episodeFocusRequesters) {
        episodeFocusRequesters.keys.retainAll(episodeIds)
    }

    LaunchedEffect(restoreFocusToken, restoreEpisodeId, dedupedEpisodes) {
        if (restoreFocusToken <= 0 || restoreEpisodeId.isNullOrBlank()) return@LaunchedEffect
        if (dedupedEpisodes.none { it.id == restoreEpisodeId }) {
            if (dedupedEpisodes.isEmpty()) return@LaunchedEffect
            delay(EPISODE_RESTORE_FALLBACK_MS)
            if (dedupedEpisodes.none { it.id == restoreEpisodeId }) {
                onRestoreFocusHandled()
            }
            return@LaunchedEffect
        }
        val index = dedupedEpisodes.indexOfFirst { it.id == restoreEpisodeId }
        if (index >= 0) {
            val offsetPx = with(density) { (layout.dp(347) * 2f / 3f - layout.dp(22)).roundToPx() }
            lazyListState.scrollToItem(index, scrollOffset = -offsetPx)
        }
        repeat(EPISODE_RESTORE_FOCUS_ATTEMPTS) {
            val requester = episodeFocusRequesters[restoreEpisodeId]
            if (requester != null && requester.requestFocusAfterFrames(frames = 1)) {
                delay(EPISODE_RESTORE_FALLBACK_MS)
                onRestoreFocusHandled()
                return@LaunchedEffect
            }
            withFrameNanos { }
        }
    }

    LaunchedEffect(scrollToEpisodeId, dedupedEpisodes) {
        if (scrollToEpisodeId.isNullOrBlank()) return@LaunchedEffect
        val index = dedupedEpisodes.indexOfFirst { it.id == scrollToEpisodeId }
        if (index < 0) return@LaunchedEffect
        val offsetPx = with(density) { (layout.dp(347) * 2f / 3f - layout.dp(22)).roundToPx() }
        lazyListState.scrollToItem(index, scrollOffset = -offsetPx)
        onScrollToEpisodeHandled()
    }

    var anchorPlaced by remember { mutableStateOf(false) }
    LaunchedEffect(dedupedEpisodes) {
        if (anchorPlaced) return@LaunchedEffect
        if (!restoreEpisodeId.isNullOrBlank() || !scrollToEpisodeId.isNullOrBlank()) {
            anchorPlaced = true
            return@LaunchedEffect
        }
        val anchor = anchorEpisodeId ?: run {
            anchorPlaced = true
            return@LaunchedEffect
        }
        val index = dedupedEpisodes.indexOfFirst { it.id == anchor }
        if (index < 0) return@LaunchedEffect
        snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.map { it.index } }
            .first { it.isNotEmpty() }
        if (index !in lazyListState.layoutInfo.visibleItemsInfo.map { it.index }) {
            lazyListState.scrollToItem(index)
        }
        anchorPlaced = true
    }

    NuvioLazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged {
                if (!it.hasFocus) {
                    horizontalFocusJob?.cancel()
                }
                onRowFocusChanged(it.hasFocus)
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                val isHorizontalKey = native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_LEFT ||
                    native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT
                if (!isHorizontalKey && native.action == AndroidKeyEvent.ACTION_DOWN) {
                    horizontalFocusJob?.cancel()
                }
                if (
                    isHorizontalKey &&
                    native.action == AndroidKeyEvent.ACTION_DOWN &&
                    (native.repeatCount > 0 || navigationKeyIsRepeat())
                ) {
                    val now = System.currentTimeMillis()
                    if (now - lastHorizontalKeyRepeatTime < EPISODE_SCROLL_REPEAT_THROTTLE_MS) {
                        return@onPreviewKeyEvent true
                    }
                    lastHorizontalKeyRepeatTime = now
                }
                false
            },
        state = lazyListState,
        contentPadding = PaddingValues(
            horizontal = layout.gutter,
            vertical = layout.dp(4)
        ),
        horizontalArrangement = Arrangement.spacedBy(layout.dp(22))
    ) {
        itemsIndexed(
            items = dedupedEpisodes,
            key = { _, episode -> episode.id },
            contentType = { _, _ -> EPISODE_CARD_CONTENT_TYPE }
        ) { index, episode ->
            val seasonEp = remember(episode.season, episode.episode) { episode.season?.let { s -> episode.episode?.let { e -> s to e } } }
            val progress = remember(seasonEp, episodeProgressMap) { seasonEp?.let { episodeProgressMap[it] } }
            val isMarkedWatched = remember(seasonEp, watchedEpisodes) { seasonEp?.let { watchedEpisodes.contains(it) } ?: false }
            val episodeFocusRequester = remember(episode.id) { episodeFocusRequesters.getOrPut(episode.id) { FocusRequester() } }
            val episodeOnClick = remember(episode, onEpisodeClick) { { onEpisodeClick(episode) } }
            val episodeOnLongPress = remember(episode.id) { { optionsEpisode = episode } }
            val descriptionFocusRequester = descriptionFocusRequesters.getValue(episode.id)
            val episodeOnFocused = { onEpisodeFocused(episode.id) }
            val isRestoreTarget = episode.id == restoreEpisodeId
            val episodeOnFocusRestored = remember(isRestoreTarget, onRestoreFocusHandled) {
                if (isRestoreTarget) onRestoreFocusHandled else null
            }
            val navigateSideways = navigate@{ key: AndroidKeyEvent, descriptions: Boolean ->
                if (horizontalFocusJob?.isActive == true || !restoreEpisodeId.isNullOrBlank()) {
                    return@navigate
                }
                val step = if ((key.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT) != isRtl) 1 else -1
                val targetIndex = index + step
                val target = dedupedEpisodes.getOrNull(targetIndex)
                if (target == null) {
                    if (step < 0) openRail()
                    return@navigate
                }

                val requesters = if (descriptions) descriptionFocusRequesters else episodeFocusRequesters
                // A clipped neighbor may not be placed yet. Keep horizontal focus
                // in this row while the lazy list brings that episode into view.
                val targetVisible = lazyListState.layoutInfo.visibleItemsInfo.any { it.key == target.id }
                if (targetVisible && requesters[target.id]?.requestFocus() == true) {
                    return@navigate
                }
                horizontalFocusJob = coroutineScope.launch {
                    // Keep the current card laid out until its neighbor can take focus.
                    lazyListState.scrollToItem(minOf(index, targetIndex))
                    requesters[target.id]?.requestFocusAfterFrames(frames = 1)
                }
            }
            var thumbnailFocused by remember(episode.id) { mutableStateOf(false) }
            val focusEnabled = restoreEpisodeId.isNullOrBlank() || isRestoreTarget
            Box {
                Column {
                    EpisodeCard(
                        episode = episode,
                        watchProgress = progress,
                        isMarkedWatched = isMarkedWatched,
                        blurUnwatched = blurUnwatchedEpisodes,
                        layout = layout,
                        fallbackImage = fallbackImage,
                        onClick = { onEpisodeManualPlayClick(episode) },
                        onLongPress = episodeOnLongPress,
                        upFocusRequester = upFocusRequester,
                        onNavigateUp = onNavigateUp,
                        onNavigateSideways = { navigateSideways(it, false) },
                        downFocusRequester = descriptionFocusRequester,
                        focusRequester = episodeFocusRequester,
                        isFocusEnabled = focusEnabled,
                        onFocusChanged = { thumbnailFocused = it },
                        onFocused = episodeOnFocused,
                        onFocusRestored = episodeOnFocusRestored
                    )
                    EpisodeDescriptionCard(
                        episode = episode,
                        ageRating = ageRating,
                        thumbnailFocused = thumbnailFocused,
                        enabled = focusEnabled && restoreEpisodeId.isNullOrBlank(),
                        requester = descriptionFocusRequester,
                        thumbnailRequester = episodeFocusRequester,
                        downRequester = downFocusRequester,
                        onFocused = { onDescriptionFocused(episode.id) },
                        onNavigateSideways = { navigateSideways(it, true) },
                        onClick = { onDescriptionClick(episode, descriptionFocusRequester) }
                    )
                }
                if (optionsEpisode?.id == episode.id) {
                    val earlier = dedupedEpisodes.filter {
                        (it.episode ?: Int.MAX_VALUE) < (episode.episode ?: Int.MIN_VALUE)
                    }
                    val previousWatched = earlier.isNotEmpty() && earlier.all { prior ->
                        val key = (prior.season ?: selectedSeason) to (prior.episode ?: return@all false)
                        key in watchedEpisodes || episodeProgressMap[key]?.isCompleted() == true
                    }
                    DetailEpisodeMenu(
                        episode = episode,
                        isWatched = isMarkedWatched || progress?.isCompleted() == true,
                        pending = episodePendingKey(episode) in episodeWatchedPendingKeys,
                        isSeasonFullyWatched = isSeasonFullyWatched,
                        hasPreviousEpisodes = earlier.isNotEmpty(),
                        previousEpisodesWatched = previousWatched,
                        canPlay = canPlayEpisode(episode),
                        showManualPlayOption = showManualPlayOption,
                        hasProgress = progress?.isInProgress() == true,
                        showComments = showOpenEpisodeComments,
                        onDismiss = {
                            episodeMenuReturnId = episode.id
                            optionsEpisode = null
                        },
                        onToggleWatched = { onToggleEpisodeWatched(episode) },
                        onToggleSeasonWatched = {
                            if (isSeasonFullyWatched) onMarkSeasonUnwatched(selectedSeason)
                            else onMarkSeasonWatched(selectedSeason)
                        },
                        onTogglePreviousEpisodes = {
                            if (previousWatched) onMarkPreviousEpisodesUnwatched(episode)
                            else onMarkPreviousEpisodesWatched(episode)
                        },
                        onPlay = episodeOnClick,
                        onPlayManually = { onEpisodeManualPlayClick(episode) },
                        onStartFromBeginning = { onEpisodeStartFromBeginningClick(episode) },
                        onShowComments = { onOpenEpisodeComments(episode) }
                    )
                }
            }
        }
    }

}

@Composable
private fun DetailEpisodeMenu(
    episode: Video,
    isWatched: Boolean,
    pending: Boolean,
    isSeasonFullyWatched: Boolean,
    hasPreviousEpisodes: Boolean,
    previousEpisodesWatched: Boolean,
    canPlay: Boolean,
    showManualPlayOption: Boolean,
    hasProgress: Boolean,
    showComments: Boolean,
    onDismiss: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleSeasonWatched: () -> Unit,
    onTogglePreviousEpisodes: () -> Unit,
    onPlay: () -> Unit,
    onPlayManually: () -> Unit,
    onStartFromBeginning: () -> Unit,
    onShowComments: () -> Unit
) {
    val layout = currentBigPictureDetailLayout()
    TrackDetailGlassOverlay()
    val hazeState = LocalDetailGlassHazeState.current
    val first = remember(episode.id) { FocusRequester() }
    val shape = RoundedCornerShape(layout.dp(12))
    val menuWidth = layout.dp(220)
    Popup(
        popupPositionProvider = detailMenuPosition(),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        LaunchedEffect(episode.id) { first.requestFocusAfterFrames() }
        Column(
            Modifier.width(menuWidth).heightIn(max = layout.dp(336))
                .playerGlassSurface(
                    hazeState = hazeState,
                    shape = shape,
                    scale = layout.scale,
                    fallbackBackground = Color(0xF2262627)
                )
                .background(Color.Black.copy(alpha = if (hazeState != null) 0.36f else 0.12f), shape)
                .padding(layout.dp(6))
                .verticalScroll(rememberScrollState())
        ) {
            DetailMenuItem(
                icon = if (isWatched) Icons.Default.VisibilityOff else Icons.Default.Check,
                label = stringResource(if (isWatched) R.string.episodes_mark_unwatched else R.string.episodes_mark_watched),
                modifier = Modifier.focusRequester(first),
                enabled = !pending
            ) {
                onDismiss()
                onToggleWatched()
            }
            DetailMenuItem(
                icon = if (isSeasonFullyWatched) Icons.Default.VisibilityOff else Icons.Default.Check,
                label = stringResource(
                    if (isSeasonFullyWatched) R.string.episodes_mark_season_unwatched
                    else R.string.episodes_mark_season_watched
                )
            ) {
                onDismiss()
                onToggleSeasonWatched()
            }
            if (hasPreviousEpisodes) {
                DetailMenuItem(
                    icon = if (previousEpisodesWatched) Icons.Default.VisibilityOff else Icons.Default.Check,
                    label = stringResource(
                        if (previousEpisodesWatched) R.string.big_picture_detail_previous_unwatched
                        else R.string.episodes_mark_previous_watched
                    )
                ) {
                    onDismiss()
                    onTogglePreviousEpisodes()
                }
            }
            if (showComments) {
                DetailMenuItem(Icons.Default.ChatBubbleOutline, stringResource(R.string.episodes_open_comments)) {
                    onDismiss()
                    onShowComments()
                }
            }
            if (canPlay && (showManualPlayOption || hasProgress)) {
                DetailMenuItem(Icons.Default.PlayArrow, stringResource(R.string.episodes_play)) {
                    onDismiss()
                    onPlay()
                }
            }
            if (canPlay && showManualPlayOption) {
                DetailMenuItem(Icons.Default.PlayArrow, stringResource(R.string.play_manually)) {
                    onDismiss()
                    onPlayManually()
                }
            }
            if (canPlay && hasProgress) {
                DetailMenuItem(Icons.Default.Replay, stringResource(R.string.cw_action_start_from_beginning)) {
                    onDismiss()
                    onStartFromBeginning()
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun EpisodeCard(
    episode: Video,
    watchProgress: com.nuvio.tv.domain.model.WatchProgress? = null,
    isMarkedWatched: Boolean = false,
    blurUnwatched: Boolean = false,
    layout: BigPictureDetailLayout,
    fallbackImage: String?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    upFocusRequester: FocusRequester?,
    onNavigateUp: (() -> Unit)?,
    onNavigateSideways: (AndroidKeyEvent) -> Unit,
    downFocusRequester: FocusRequester? = null,
    focusRequester: FocusRequester,
    isFocusEnabled: Boolean = true,
    onFocusChanged: (Boolean) -> Unit,
    onFocused: (() -> Unit)? = null,
    onFocusRestored: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val runtimeLabel = remember(episode.runtime) {
        episode.runtime?.takeIf { it > 0 }?.let { formatRuntime(it.toString()) }
    }
    val isWatched = remember(watchProgress, isMarkedWatched) { watchProgress?.isCompleted() == true || isMarkedWatched }
    val shouldBlur = remember(blurUnwatched, isWatched) { blurUnwatched && !isWatched }
    val progressPercent = remember(watchProgress) { watchProgress?.progressPercentage ?: 0f }
    val showProgress = remember(watchProgress) { watchProgress?.isInProgress() == true }
    val isUnavailable = episode.available == false
    var isFocused by remember { mutableStateOf(false) }
    var longPressTriggered by remember { mutableStateOf(false) }
    val longPressKeyTracker = rememberLongPressKeyTracker()
    val cardWidth = layout.dp(347)
    val cardHeight = cardWidth * (9f / 16f)
    val shape = RoundedCornerShape(layout.dp(14))
    val thumbnailWidthPx = with(density) { cardWidth.roundToPx() }
    val thumbnailHeightPx = with(density) { cardHeight.roundToPx() }
    val artwork = episode.thumbnail?.takeIf(String::isNotBlank) ?: fallbackImage
    val thumbnailRequest = remember(context, artwork, thumbnailWidthPx, thumbnailHeightPx, shouldBlur) {
        ImageRequest.Builder(context)
            .data(artwork)
            .crossfade(true)
            .size(width = thumbnailWidthPx, height = thumbnailHeightPx)
            .apply { if (shouldBlur) transformations(com.nuvio.tv.ui.util.BlurTransformation()) }
            .build()
    }

    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (isFocused) 1.09f else 1f, label = "detailEpisodeFocus"
    )
    LightweightCard(
        onClick = {
            if (longPressTriggered) {
                longPressTriggered = false
            } else {
                onClick()
            }
        },
        modifier = Modifier
            .width(cardWidth)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .bigPictureRailFocusTarget(focusRequester)
            .onFocusChanged {
                isFocused = it.isFocused
                onFocusChanged(it.isFocused)
                if (it.isFocused) {
                    onFocused?.invoke()
                    onFocusRestored?.invoke()
                }
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_DOWN) {
                    if (native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_LEFT ||
                        native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT
                    ) {
                        onNavigateSideways(native)
                        return@onPreviewKeyEvent true
                    }
                    if (native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP && onNavigateUp != null) {
                        onNavigateUp()
                        return@onPreviewKeyEvent true
                    }
                    if (native.keyCode == AndroidKeyEvent.KEYCODE_MENU) {
                        longPressTriggered = true
                        onLongPress()
                        return@onPreviewKeyEvent true
                    }
                }
                if (longPressKeyTracker.handle(native, ::isSelectKey) {
                        longPressTriggered = true
                        onLongPress()
                    }
                ) {
                    if (native.action == AndroidKeyEvent.ACTION_UP) {
                        longPressTriggered = false
                    }
                    return@onPreviewKeyEvent true
                }
                if (native.action == AndroidKeyEvent.ACTION_UP &&
                    longPressTriggered &&
                    (isSelectKey(native.keyCode) || native.keyCode == AndroidKeyEvent.KEYCODE_MENU)
                ) {
                    longPressTriggered = false
                    return@onPreviewKeyEvent true
                }
                false
            }
            .focusProperties {
                canFocus = isFocusEnabled
                if (upFocusRequester != null) up = upFocusRequester
                if (downFocusRequester != null) {
                    down = downFocusRequester
                }
            },
        shape = shape,
        containerColor = Color.Transparent
    ) {
        Box(
            Modifier.width(cardWidth).height(cardHeight)
                .clip(shape).background(Color(0xFF2B2B2D))
                .alpha(if (isUnavailable) 0.58f else 1f)
        ) {
            AsyncImage(
                model = thumbnailRequest, contentDescription = episode.title.localizeEpisodeTitle(context),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.62f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.58f))
                )
            )
            runtimeLabel?.let {
                val runtimeColor = Color.White.copy(alpha = if (isFocused) 1f else 0.64f)
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = layout.dp(12), bottom = layout.dp(10)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(layout.dp(3))
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = runtimeColor,
                        modifier = Modifier.size(layout.dp(16)))
                    Text(it, style = detailTextStyle(16, 19, FontWeight.Medium), color = runtimeColor)
                }
            }
            if (showProgress) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .height(layout.dp(3)).background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(progressPercent.coerceIn(0f, 1f))
                            .fillMaxHeight().background(Color.White)
                    )
                }
            }
            if (isWatched) {
                Icon(
                    Icons.Default.Check, contentDescription = stringResource(R.string.hero_mark_watched),
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(layout.dp(8))
                        .background(Color.Black.copy(alpha = 0.56f), CircleShape)
                        .padding(layout.dp(5)).size(layout.dp(14))
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SeasonOptionsDialog(
    season: Int,
    isFullyWatched: Boolean,
    hasPreviousSeasons: Boolean = false,
    onDismiss: () -> Unit,
    onMarkSeasonWatched: () -> Unit,
    onMarkSeasonUnwatched: () -> Unit,
    onMarkPreviousSeasonsWatched: () -> Unit = {}
) {
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = if (season == 0) stringResource(R.string.episodes_specials) else stringResource(R.string.episodes_season, season),
        subtitle = stringResource(R.string.episodes_season_actions)
    ) {
        Button(
            onClick = if (isFullyWatched) onMarkSeasonUnwatched else onMarkSeasonWatched,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(primaryFocusRequester),
            colors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundCard,
                contentColor = NuvioTheme.colors.TextPrimary
            )
        ) {
            Text(if (isFullyWatched) stringResource(R.string.episodes_mark_season_unwatched) else stringResource(R.string.episodes_mark_season_watched))
        }

        if (hasPreviousSeasons && season > 0) {
            Button(
                onClick = onMarkPreviousSeasonsWatched,
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.episodes_mark_previous_seasons_watched))
            }
        }
    }
}

internal fun formatEpisodeCardDate(isoDate: String): String {
    val locale = Locale.getDefault()
    val bestPattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMy")
    val formatter = java.time.format.DateTimeFormatter.ofPattern(bestPattern, locale)
    val localDate = parseEpisodeReleaseLocalDate(isoDate) ?: return ""
    return formatter.format(localDate)
}

private fun isSelectKey(keyCode: Int): Boolean {
    return keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
}

private fun episodePendingKey(video: Video): String {
    return "${video.id}:${video.season ?: -1}:${video.episode ?: -1}"
}
