package com.nuvio.tv.ui.screens.tmdb

import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.responsiveBigPictureScale

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.AnimationSpec
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.nuvio.tv.R
import com.nuvio.tv.core.tmdb.TmdbEntityBrowseData
import com.nuvio.tv.core.tmdb.TmdbEntityKind
import com.nuvio.tv.core.tmdb.TmdbEntityMediaType
import com.nuvio.tv.core.tmdb.TmdbEntityRail
import com.nuvio.tv.core.tmdb.TmdbEntityRailType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.EmptyScreenState
import com.nuvio.tv.ui.components.ErrorState
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.contentRowTitleColor
import com.nuvio.tv.ui.screens.detail.drawDetailVignette
import com.nuvio.tv.ui.screens.detail.detailVignetteBrush
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.screens.home.BigPictureCard
import com.nuvio.tv.ui.screens.home.BigPictureMediaArtwork
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TmdbEntityBrowseScreen(
    viewModel: TmdbEntityBrowseViewModel = hiltViewModel(),
    onBackPress: () -> Unit,
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val watchedMovieIds by viewModel.watchedMovieIds.collectAsStateWithLifecycle()
    val watchedSeriesIds by viewModel.watchedSeriesIds.collectAsStateWithLifecycle()
    val screenMode = when (uiState) {
        TmdbEntityBrowseUiState.Loading -> 0
        is TmdbEntityBrowseUiState.Error -> 1
        is TmdbEntityBrowseUiState.Success -> 2
    }

    BackHandler { onBackPress() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NuvioTheme.colors.Background)
    ) {
        Crossfade(
            targetState = screenMode,
            label = "TmdbEntityBrowseState"
        ) { mode ->
            when (mode) {
                0 -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LoadingIndicator()
                    }
                }

                1 -> {
                    val errorState = uiState as? TmdbEntityBrowseUiState.Error
                    ErrorState(
                        message = errorState?.message ?: stringResource(R.string.tmdb_entity_error_load),
                        onRetry = { viewModel.retry() }
                    )
                }

                else -> {
                    val successState = uiState as? TmdbEntityBrowseUiState.Success ?: return@Crossfade
                    TmdbEntityBrowseContent(
                        data = successState.data,
                        sourceType = viewModel.sourceType,
                        watchedMovieIds = watchedMovieIds,
                        watchedSeriesIds = watchedSeriesIds,
                        onNavigateToDetail = onNavigateToDetail,
                        onItemLongPress = { item, anchor ->
                            viewModel.posterOptions.show(item, null, anchor)
                        },
                        onLoadMoreRail = { mediaType, railType ->
                            viewModel.loadMoreRail(mediaType = mediaType, railType = railType)
                        }
                    )
                }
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
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun TmdbEntityBrowseContent(
    data: TmdbEntityBrowseData,
    sourceType: String,
    watchedMovieIds: Set<String>,
    watchedSeriesIds: Set<String>,
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit,
    onItemLongPress: (MetaPreview, Rect?) -> Unit = { _, _ -> },
    onLoadMoreRail: (TmdbEntityMediaType, TmdbEntityRailType) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingRestoreItemId by rememberSaveable(data.header.id) { mutableStateOf<String?>(null) }
    var pendingRestoreRailKey by rememberSaveable(data.header.id) { mutableStateOf<String?>(null) }
    var restoreFocusToken by rememberSaveable(data.header.id) { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner, pendingRestoreItemId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && pendingRestoreItemId != null) {
                restoreFocusToken += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current
    val localDensity = LocalDensity.current
    val focusedItemIndexByRail = remember { mutableMapOf<String, Int>() }
    val railFocusRequesters = remember { mutableMapOf<String, MutableMap<Int, FocusRequester>>() }
    val railListStates = remember { mutableMapOf<String, LazyListState>() }
    val railsListState = rememberLazyListState()
    val firstCardFocusRequester = remember(data.header.id) { FocusRequester() }
    var initialFocusRequested by rememberSaveable(data.header.id) { mutableStateOf(false) }

    // Bring the rail that owns the restored card into the column viewport before the row restore runs.
    LaunchedEffect(restoreFocusToken, pendingRestoreRailKey, data.rails) {
        if (restoreFocusToken <= 0 || pendingRestoreItemId == null) return@LaunchedEffect
        val railKey = pendingRestoreRailKey ?: return@LaunchedEffect
        val railIndex = data.rails.indexOfFirst {
            "${it.mediaType.value}_${it.railType.value}" == railKey
        }
        if (railIndex < 0) return@LaunchedEffect
        runCatching { railsListState.scrollToItem(railIndex) }
    }

    val backgroundRequest = rememberBackgroundRequest(
        data = data,
        sourceType = sourceType
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val scale = responsiveBigPictureScale(maxWidth, 1920.dp, minimum = 0.35f)

        // Background image layer
        if (backgroundRequest != null) {
            AsyncImage(
                model = backgroundRequest,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.15f
                        scaleY = 1.15f
                    },
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.fillMaxSize().drawWithCache {
                val vignette = detailVignetteBrush(size)
                onDrawBehind {
                    drawRect(Color.Black.copy(alpha = 0.6f))
                    drawDetailVignette(brush = vignette)
                }
            })
        }

        if (data.rails.isEmpty()) {
            EmptyScreenState(
                title = stringResource(R.string.tmdb_entity_empty_title),
                subtitle = stringResource(R.string.tmdb_entity_empty_subtitle),
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            // Give the list extra trailing scroll room so the last rail can settle cleanly.
            val railsTailPadding = maxHeight * 0.32f
            val railHeaderFocusInset = NuvioTheme.spacing.xxl
            val railsBringIntoViewSpec = remember(localDensity, defaultBringIntoViewSpec) {
                val topInsetPx = with(localDensity) { railHeaderFocusInset.toPx() }
                @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                object : BringIntoViewSpec {
                    override val scrollAnimationSpec: AnimationSpec<Float> =
                        defaultBringIntoViewSpec.scrollAnimationSpec

                    override fun calculateScrollDistance(
                        offset: Float,
                        size: Float,
                        containerSize: Float
                    ): Float = when {
                        offset < topInsetPx -> offset - topInsetPx
                        offset + size > containerSize -> offset + size - containerSize
                        else -> 0f
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = NuvioTheme.spacing.xl)
            ) {
                TmdbEntityHero(
                    data = data,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = NuvioTheme.spacing.md)
                )

                CompositionLocalProvider(LocalBringIntoViewSpec provides railsBringIntoViewSpec) {
                    LazyColumn(
                        state = railsListState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(
                            top = NuvioTheme.spacing.sm,
                            bottom = railsTailPadding
                        )
                    ) {
                        itemsIndexed(
                            items = data.rails,
                            key = { _, rail -> "${rail.mediaType.value}_${rail.railType.value}" }
                        ) { railIndex, rail ->
                            val railKey = "${rail.mediaType.value}_${rail.railType.value}"
                            val rememberedFocusedIndex = focusedItemIndexByRail[railKey] ?: 0
                            val isRestoreRail = pendingRestoreRailKey == null || pendingRestoreRailKey == railKey
                            EntityRailRow(
                                rail = rail,
                                initialFocusRequester = if (railIndex == 0) firstCardFocusRequester else null,
                                shouldRequestInitialFocus = railIndex == 0 && !initialFocusRequested && pendingRestoreItemId == null,
                                rowListState = railListStates.getOrPut(railKey) {
                                    LazyListState(
                                        firstVisibleItemIndex = rememberedFocusedIndex,
                                        prefetchStrategy = LazyListPrefetchStrategy(nestedPrefetchItemCount = 2)
                                    )
                                },
                                itemFocusRequesters = railFocusRequesters.getOrPut(railKey) { mutableMapOf() },
                                rememberedFocusedIndex = rememberedFocusedIndex,
                                scale = scale,
                                watchedMovieIds = watchedMovieIds,
                                watchedSeriesIds = watchedSeriesIds,
                                restoreItemId = if (isRestoreRail) pendingRestoreItemId else null,
                                restoreFocusToken = if (isRestoreRail) restoreFocusToken else 0,
                                onInitialFocusHandled = { initialFocusRequested = true },
                                onRestoreFocusHandled = {
                                    pendingRestoreItemId = null
                                    pendingRestoreRailKey = null
                                },
                                onFocusedItemIndexChanged = { focusedIndex ->
                                    focusedItemIndexByRail[railKey] = focusedIndex
                                },
                                onItemClick = { item ->
                                    pendingRestoreItemId = item.id
                                    pendingRestoreRailKey = railKey
                                    onNavigateToDetail(item.id, item.apiType, null)
                                },
                                onItemLongPress = onItemLongPress,
                                onLoadMore = onLoadMoreRail
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberBackgroundRequest(
    data: TmdbEntityBrowseData,
    sourceType: String
) : ImageRequest? {
    val context = LocalContext.current
    val mediaType = if (sourceType.trim().equals("movie", ignoreCase = true)) {
        TmdbEntityMediaType.MOVIE
    } else {
        TmdbEntityMediaType.TV
    }
    val backgroundItem = data.rails.firstOrNull { it.mediaType == mediaType }
        ?.items?.firstOrNull()?.background ?: data.rails.firstOrNull()?.items?.firstOrNull()?.background
    return remember(context, backgroundItem) {
        backgroundItem?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(480, 270)
                .build()
        }
    }
}

@Composable
private fun TmdbEntityHero(
    data: TmdbEntityBrowseData,
    modifier: Modifier = Modifier
) {
    val hasLogo = !data.header.logo.isNullOrBlank()
    val description = data.header.description?.trim()?.takeIf { it.isNotBlank() }
    val location = listOfNotNull(
        data.header.originCountry?.trim()?.takeIf { it.isNotBlank() },
        data.header.secondaryLabel?.trim()?.takeIf { it.isNotBlank() }
    ).distinct().joinToString(" • ")
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = NuvioTheme.spacing.xxxl),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(entityKindLabel(data.header.kind), style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.62f))
            Text(
                data.header.name,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 40.sp, lineHeight = 46.sp),
                color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (location.isNotBlank()) {
                Text(location, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f),
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (hasLogo) {
            AsyncImage(
                model = data.header.logo,
                contentDescription = null,
                modifier = Modifier.width(184.dp).height(94.dp)
                    .background(Color(0xFFF3F3F5), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun EntityRailRow(
    rail: TmdbEntityRail,
    initialFocusRequester: FocusRequester?,
    shouldRequestInitialFocus: Boolean,
    rowListState: LazyListState,
    itemFocusRequesters: MutableMap<Int, FocusRequester>,
    rememberedFocusedIndex: Int,
    scale: Float,
    watchedMovieIds: Set<String>,
    watchedSeriesIds: Set<String>,
    restoreItemId: String?,
    restoreFocusToken: Int,
    onInitialFocusHandled: () -> Unit,
    onRestoreFocusHandled: () -> Unit,
    onFocusedItemIndexChanged: (Int) -> Unit,
    onItemClick: (MetaPreview) -> Unit,
    onItemLongPress: (MetaPreview, Rect?) -> Unit = { _, _ -> },
    onLoadMore: (TmdbEntityMediaType, TmdbEntityRailType) -> Unit
) {
    val restoreFocusRequester = remember(rail.mediaType, rail.railType) { FocusRequester() }
    var restorePending by remember(rail.mediaType, rail.railType) { mutableStateOf(false) }
    val firstItemFocusRequester = initialFocusRequester
        ?: itemFocusRequesters.getOrPut(0) { FocusRequester() }
    var lastLoadMoreRequestTotal by remember(rail.mediaType, rail.railType) { mutableIntStateOf(-1) }

    LaunchedEffect(shouldRequestInitialFocus, firstItemFocusRequester, rail.items.firstOrNull()?.id) {
        if (!shouldRequestInitialFocus || rail.items.isEmpty()) return@LaunchedEffect
        val focused = firstItemFocusRequester.requestFocusAfterFrames(frames = 2)
        if (focused) {
            onInitialFocusHandled()
        }
    }

    // Scroll the target card into composition, then request focus with retries.
    // Looking up a FocusRequester that was never composed (off-screen LazyRow items)
    // used to exit early and leave focus on a random card after Back.
    LaunchedEffect(restoreItemId, restoreFocusToken, rail.items) {
        if (restoreFocusToken <= 0 || restoreItemId.isNullOrBlank()) {
            restorePending = false
            return@LaunchedEffect
        }
        val targetIndex = rail.items.indexOfFirst { it.id == restoreItemId }
        if (targetIndex < 0) {
            restorePending = false
            return@LaunchedEffect
        }
        restorePending = true
        runCatching { rowListState.scrollToItem(targetIndex) }
        val focused = restoreFocusRequester.requestFocusAfterFrames(frames = 2)
        if (!focused) {
            // One more attempt after layout settles (common after column rail scroll).
            restoreFocusRequester.requestFocusAfterFrames(frames = 3)
        }
    }

    LaunchedEffect(rail.mediaType, rail.railType, rowListState, rail.hasMore, rail.isLoading) {
        if (!rail.hasMore) return@LaunchedEffect
        snapshotFlow {
            val layoutInfo = rowListState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to total
        }
            .distinctUntilChanged()
            .collect { (lastVisible, total) ->
                if (total <= 0) return@collect
                val isNearEnd = lastVisible >= total - 4
                if (!isNearEnd) {
                    lastLoadMoreRequestTotal = -1
                    return@collect
                }
                if (rail.hasMore && !rail.isLoading && lastLoadMoreRequestTotal != total) {
                    lastLoadMoreRequestTotal = total
                    onLoadMore(rail.mediaType, rail.railType)
                }
            }
    }

    var focused by remember { mutableStateOf(false) }
    val gutter = TvMediaRows.dp(TvMediaRows.GUTTER, scale)
    Column(
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus }
    ) {
        Text(
            text = railTitle(rail),
            color = contentRowTitleColor(focused),
            fontSize = TvMediaRows.sp(32f, scale),
            lineHeight = TvMediaRows.sp(38f, scale),
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = gutter).semantics { heading() }
        )
        val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current
        val localDensity = LocalDensity.current
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        val rowBringIntoViewSpec = remember(localDensity, defaultBringIntoViewSpec, gutter) {
            val startPx = with(localDensity) { gutter.roundToPx() }
            object : BringIntoViewSpec {
                override val scrollAnimationSpec: AnimationSpec<Float> =
                    defaultBringIntoViewSpec.scrollAnimationSpec

                override fun calculateScrollDistance(
                    offset: Float,
                    size: Float,
                    containerSize: Float
                ): Float {
                    val childSize = kotlin.math.abs(size)
                    val target = startPx.toFloat()
                    val space = containerSize - target
                    val leading = if (childSize <= containerSize && space < childSize) containerSize - childSize else target
                    return offset - leading
                }
            }
        }
        CompositionLocalProvider(LocalBringIntoViewSpec provides rowBringIntoViewSpec) {
            NuvioLazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRestorer {
                        if (restorePending) {
                            restoreFocusRequester
                        } else {
                            itemFocusRequesters[rememberedFocusedIndex]
                                ?: itemFocusRequesters[0]
                                ?: firstItemFocusRequester
                        }
                    }
                    .focusGroup(),
                state = rowListState,
                contentPadding = PaddingValues(
                    start = gutter,
                    end = gutter,
                    top = TvMediaRows.dp(TvMediaRows.HEADING_GAP, scale),
                    bottom = TvMediaRows.dp(TvMediaRows.ROW_GAP, scale)
                ),
                horizontalArrangement = Arrangement.spacedBy(TvMediaRows.dp(TvMediaRows.CARD_GAP, scale))
            ) {
                itemsIndexed(
                    items = rail.items,
                    key = { _, item -> item.id }
                ) { itemIndex, item ->
                    val isRestoreTarget = item.id == restoreItemId
                    val requester = when {
                        isRestoreTarget -> restoreFocusRequester
                        itemIndex == 0 -> firstItemFocusRequester
                        else -> itemFocusRequesters.getOrPut(itemIndex) { FocusRequester() }
                    }
                    val watched = if (rail.mediaType == TmdbEntityMediaType.TV) {
                        item.id in watchedSeriesIds
                    } else {
                        item.id in watchedMovieIds
                    }
                    BigPictureCard(
                        width = TvMediaRows.dp(TvMediaRows.POSTER_WIDTH, scale),
                        height = TvMediaRows.dp(TvMediaRows.POSTER_HEIGHT, scale),
                        scale = scale,
                        modifier = Modifier.focusRequester(requester),
                        onClick = { onItemClick(item) },
                        onContextMenu = { anchor -> onItemLongPress(item, anchor) },
                        onFocused = {
                            onFocusedItemIndexChanged(itemIndex)
                            if (isRestoreTarget && restoreFocusToken > 0) {
                                restorePending = false
                                onRestoreFocusHandled()
                            }
                        }
                    ) {
                        BigPictureMediaArtwork(
                            artwork = item.poster ?: item.background,
                            title = item.name,
                            media = item,
                            scale = scale,
                            watchedLabel = if (watched) stringResource(R.string.big_picture_watched) else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun entityKindLabel(kind: TmdbEntityKind): String = when (kind) {
    TmdbEntityKind.COMPANY -> stringResource(R.string.tmdb_entity_kind_company)
    TmdbEntityKind.NETWORK -> stringResource(R.string.tmdb_entity_kind_network)
}

@Composable
private fun railTitle(rail: TmdbEntityRail): String {
    val mediaLabel = when (rail.mediaType) {
        TmdbEntityMediaType.MOVIE -> stringResource(R.string.type_movie)
        TmdbEntityMediaType.TV -> stringResource(R.string.type_series)
    }
    val railLabel = when (rail.railType) {
        TmdbEntityRailType.POPULAR -> stringResource(R.string.tmdb_entity_rail_popular)
        TmdbEntityRailType.TOP_RATED -> stringResource(R.string.tmdb_entity_rail_top_rated)
        TmdbEntityRailType.RECENT -> stringResource(R.string.tmdb_entity_rail_recent)
    }
    return "$mediaLabel · $railLabel"
}
