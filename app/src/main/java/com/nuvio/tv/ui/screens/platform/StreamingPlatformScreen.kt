@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.platform

import com.nuvio.tv.ui.components.mediaShelfFocus
import com.nuvio.tv.ui.theme.responsiveBigPictureScale

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.LocalBigPictureIntroActive
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.R
import com.nuvio.tv.core.tmdb.PlatformShelf
import com.nuvio.tv.core.tmdb.PlatformSaga
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.StreamingPlatform
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.PrefetchDetailArtwork
import com.nuvio.tv.ui.navigation.HomeShelfCard
import com.nuvio.tv.ui.navigation.HomeShelfSelection
import com.nuvio.tv.ui.navigation.LocalHomeShelfNavigation
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.components.BIG_PICTURE_GUTTER
import com.nuvio.tv.ui.components.BigPictureCard
import com.nuvio.tv.ui.components.posteroptions.PosterOptionsHost
import com.nuvio.tv.ui.components.posteroptions.CatalogPosterContextMenu
import com.nuvio.tv.ui.screens.home.BigPictureMediaArtwork
import com.nuvio.tv.ui.components.TvMediaShelf

@Composable
internal fun StreamingPlatformScreen(
    onOpenSaga: (StreamingPlatform, Int) -> Unit,
    onOpenTitle: (MetaPreview) -> Unit,
    viewModel: StreamingPlatformViewModel = hiltViewModel()
) {
    val platform = viewModel.platform
    if (platform == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.platform_not_found), color = Color.White)
        }
        return
    }
    val editorial by viewModel.editorial.collectAsStateWithLifecycle()
    val trending by viewModel.trending.collectAsStateWithLifecycle()
    val genre by viewModel.genre.collectAsStateWithLifecycle()
    val sagas by viewModel.sagas.collectAsStateWithLifecycle()
    val saga by viewModel.saga.collectAsStateWithLifecycle()
    val posterOptionsState by viewModel.posterOptions.state.collectAsStateWithLifecycle()
    val onTitleOptions: (MetaPreview, Rect?) -> Unit = { title, anchor ->
        viewModel.posterOptions.show(title, null, anchor)
    }
    val shelfNavigation = LocalHomeShelfNavigation.current
    val sagaId = viewModel.sagaId
    // A fresh navigation entry plays the intro; returning from a title restores this entry.
    var intro by rememberSaveable(platform.id) { mutableStateOf(sagaId == null) }
    var lastFocus by rememberSaveable { mutableStateOf("genres") }
    var pendingFocus by remember { mutableStateOf<String?>(lastFocus) }
    val contentFocus = LocalContentFocusRequester.current
    val ownFocus = remember { FocusRequester() }
    val leadingFocus = if (contentFocus == FocusRequester.Default) ownFocus else contentFocus
    val restoreFocus = remember { FocusRequester() }
    fun focusModifier(key: String) = when {
        pendingFocus == key -> Modifier.focusRequester(restoreFocus)
        key == "genres" -> Modifier.focusRequester(leadingFocus)
        else -> Modifier
    }.onFocusChanged { if (it.isFocused) lastFocus = key }
    val reportIntro = LocalBigPictureIntroActive.current
    DisposableEffect(intro, reportIntro) {
        reportIntro(intro)
        onDispose { reportIntro(false) }
    }
    val accent = Color(platform.accent)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF08090C))) {
        val scale = responsiveBigPictureScale(maxWidth, 1920.dp, minimum = 0.35f)
        val gutter = (BIG_PICTURE_GUTTER * scale).dp
        Box(Modifier.fillMaxSize().platformBackdrop(accent))
        AnimatedVisibility(visible = !intro, enter = fadeIn(tween(420))) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = maxHeight * 0.05f + (93.6f * scale).dp, bottom = (72 * scale).dp)
            ) {
                if (sagaId != null) {
                    val available = saga
                    if (available == null) {
                        item("saga_state") { PlatformCatalogState(editorial, scale, viewModel::reload) }
                    } else {
                        item("saga_header") {
                            Text(
                                available.name, color = Color.White, fontSize = (33 * scale).sp,
                                modifier = Modifier.padding(horizontal = gutter).padding(bottom = (30 * scale).dp)
                                    .semantics { heading() }
                            )
                        }
                        item("saga_movies") {
                            PlatformTitleShelf(
                                rowKey = "platform:${platform.id}:saga:$sagaId",
                                title = stringResource(R.string.type_movies),
                                items = available.movies,
                                platformId = platform.id,
                                scale = scale,
                                onOpenTitle = onOpenTitle,
                                onTitleOptions = onTitleOptions,
                                focusModifier = { index, movie -> focusModifier(if (index == 0) "genres" else movie.id) }
                            )
                        }
                    }
                    return@LazyColumn
                }
                item("platform_header") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = gutter).padding(bottom = (36 * scale).dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            platform.titleArt,
                            platform.title,
                            Modifier.widthIn(max = (408 * scale).dp).height((90 * scale).dp)
                                .semantics { heading() },
                            contentScale = ContentScale.Inside
                        )
                        Text(
                            stringResource(platform.descriptionResource),
                            modifier = Modifier.padding(top = (17 * scale).dp).widthIn(max = (984 * scale).dp),
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = (21.6f * scale).sp,
                            lineHeight = (32.4f * scale).sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                item("platform_genres") {
                    Text(
                        stringResource(R.string.platform_trending),
                        modifier = Modifier.padding(horizontal = gutter).semantics { heading() },
                        color = Color(0xFFE5E5E5),
                        fontSize = (24 * scale).sp,
                        lineHeight = (30 * scale).sp,
                        fontWeight = FontWeight.Bold
                    )
                    NuvioLazyRow(
                        contentPadding = PaddingValues(start = gutter, end = gutter, top = (24 * scale).dp, bottom = (19 * scale).dp),
                        horizontalArrangement = Arrangement.spacedBy((8 * scale).dp)
                    ) {
                        val genres = if (platform == StreamingPlatform.CRUNCHYROLL) {
                            PlatformGenre.entries.filter { it == PlatformGenre.ALL || it.series != null }
                        } else {
                            PlatformGenre.entries
                        }
                        items(genres, key = { it.name }) { option ->
                            val selected = option == genre
                            Button(
                                onClick = { viewModel.selectGenre(option) },
                                modifier = Modifier.height((40.8f * scale).dp)
                                    .then(focusModifier(if (option == PlatformGenre.ALL) "genres" else option.name)),
                                colors = ButtonDefaults.colors(
                                    containerColor = if (selected) Color.White.copy(alpha = 0.13f) else Color.Transparent,
                                    contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.6f),
                                    focusedContainerColor = Color.White.copy(alpha = 0.18f),
                                    focusedContentColor = Color.White
                                ),
                                scale = ButtonDefaults.scale(focusedScale = 1f),
                                contentPadding = PaddingValues(horizontal = (17 * scale).dp)
                            ) {
                                Text(stringResource(option.label), fontSize = (19.2f * scale).sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (trending.loading || trending.failed || trending.pages.values.none { it.items.isNotEmpty() }) {
                    item("trending_state") {
                        PlatformCatalogState(trending, scale, { viewModel.selectGenre(genre) })
                    }
                } else {
                    platformShelves(trending, platform.id, scale, { viewModel.loadMore(it, trending = true) }, onOpenTitle, onTitleOptions, ::focusModifier)
                }
                if (editorial.loading || editorial.failed || editorial.pages.values.none { it.items.isNotEmpty() }) {
                    item("editorial_state") {
                        PlatformCatalogState(editorial, scale, viewModel::reload)
                    }
                } else {
                    val firstRows = editorial.pages.entries.filter { it.value.items.isNotEmpty() }
                    val editorialItems = firstRows.take(2).associate { it.key to it.value }
                    val laterItems = firstRows.drop(2).associate { it.key to it.value }
                    val more: (PlatformShelf) -> Unit = { viewModel.loadMore(it, trending = false) }
                    platformShelves(editorial.copy(pages = editorialItems), platform.id, scale, more, onOpenTitle, onTitleOptions, ::focusModifier)
                    if (sagas.isNotEmpty()) {
                        item("platform_sagas") {
                            BigPictureSagaShelf(sagas, scale, ::focusModifier) { onOpenSaga(platform, it) }
                        }
                    }
                    platformShelves(editorial.copy(pages = laterItems), platform.id, scale, more, onOpenTitle, onTitleOptions, ::focusModifier)
                }
            }
        }
        if (intro) {
            StreamingPlatformIntro(platform, scale, onFinish = { intro = false })
        }
        PosterOptionsHost(posterOptionsState, viewModel.posterOptions, contextual = true) { _, _, _ ->
            posterOptionsState.target?.let(onOpenTitle)
        }
        val returningFromShelf = shelfNavigation?.returnSelection?.rowKey?.startsWith("platform:${platform.id}:") == true
        LaunchedEffect(intro, saga?.id, pendingFocus, returningFromShelf) {
            if (returningFromShelf) {
                pendingFocus = null
            } else if (!intro && pendingFocus != null && (sagaId == null || saga != null)) {
                repeat(2) { withFrameNanos { } }
                if (!runCatching { restoreFocus.requestFocus() }.getOrDefault(false)) {
                    runCatching { leadingFocus.requestFocus() }
                }
                pendingFocus = null
            }
        }
    }
}

private fun Modifier.platformBackdrop(accent: Color): Modifier = drawWithCache {
    // The gradients have no fine detail. Rasterize them once and use one texture behind the list.
    val width = size.width.toInt().coerceAtLeast(1)
    val height = size.height.toInt().coerceAtLeast(1)
    val image = ImageBitmap((width / 8).coerceAtLeast(1), (height / 8).coerceAtLeast(1))
    val imageSize = Size(image.width.toFloat(), image.height.toFloat())
    CanvasDrawScope().draw(this, layoutDirection, Canvas(image), imageSize) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF111116), Color(0xFF08090C), Color(0xFF050609))))
        drawRect(Brush.radialGradient(
            listOf(accent.copy(alpha = 0.36f), Color.Transparent),
            center = Offset(size.width, 0f), radius = size.width * 0.55f
        ))
        drawRect(Brush.radialGradient(
            listOf(accent.copy(alpha = 0.17f), Color.Transparent),
            center = Offset(size.width * 0.08f, size.height * 0.32f), radius = size.width * 0.39f
        ))
    }
    val viewport = IntSize(width, height)
    onDrawBehind { drawImage(image, dstSize = viewport) }
}

private fun LazyListScope.platformShelves(
    rows: PlatformRows,
    platformId: String,
    scale: Float,
    onMore: (PlatformShelf) -> Unit,
    onOpenTitle: (MetaPreview) -> Unit,
    onTitleOptions: (MetaPreview, Rect?) -> Unit,
    focusModifier: (String) -> Modifier
) {
    rows.pages.forEach { (shelf, page) ->
        if (page.items.isNotEmpty()) {
            item(shelf.name) {
                val title = stringResource(
                    when (shelf) {
                        PlatformShelf.ANIME_TOP -> R.string.platform_top_anime
                        PlatformShelf.TOP_MOVIES -> R.string.platform_top_movies
                        PlatformShelf.TOP_SERIES -> R.string.platform_top_series
                        PlatformShelf.POPULAR_MOVIES -> R.string.platform_popular_movies
                        PlatformShelf.POPULAR_SERIES -> R.string.platform_popular_series
                        PlatformShelf.TRENDING_MOVIES -> R.string.type_movies
                        PlatformShelf.TRENDING_SERIES -> R.string.type_series
                    }
                )
                PlatformTitleShelf(
                    rowKey = "platform:$platformId:${shelf.name}",
                    title = title,
                    items = page.items,
                    platformId = platformId,
                    scale = scale,
                    onOpenTitle = onOpenTitle,
                    onTitleOptions = onTitleOptions,
                    focusModifier = { _, item -> focusModifier("${shelf.name}:${item.id}") },
                    ranked = shelf == PlatformShelf.ANIME_TOP || shelf == PlatformShelf.TOP_MOVIES,
                    onFocused = { index ->
                        if (page.hasMore && index >= page.items.lastIndex - 2) onMore(shelf)
                    }
                )
            }
        }
    }
}

@Composable
private fun PlatformTitleShelf(
    rowKey: String,
    title: String,
    items: List<MetaPreview>,
    platformId: String,
    scale: Float,
    onOpenTitle: (MetaPreview) -> Unit,
    onTitleOptions: (MetaPreview, Rect?) -> Unit,
    focusModifier: (Int, MetaPreview) -> Modifier,
    ranked: Boolean = false,
    onFocused: (Int) -> Unit = {}
) {
    val navigation = LocalHomeShelfNavigation.current
    val state = rememberLazyListState()
    val cardFrames = remember(rowKey) { mutableMapOf<String, Rect>() }
    val returnFocus = remember { FocusRequester() }
    val returned = navigation?.returnSelection?.takeIf { it.rowKey == rowKey }
    var focusedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(returned, items) {
        val target = returned ?: return@LaunchedEffect
        val index = items.indexOfFirst { it.id == target.cardKey }
        if (index >= 0) {
            if (state.layoutInfo.visibleItemsInfo.none { it.index == index }) state.scrollToItem(index)
            if (returnFocus.requestFocusAfterFrames()) navigation?.consumeReturn(target)
        }
    }

    val cardWidth = TvMediaRows.dp(TvMediaRows.POSTER_WIDTH, scale)
    TvMediaShelf(title, scale, state = state, cardWidth = cardWidth) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            PrefetchDetailArtwork(item.backdropUrl ?: item.poster, focusedId == item.id)
            BigPictureCard(
                width = cardWidth,
                height = TvMediaRows.dp(TvMediaRows.POSTER_HEIGHT, scale),
                scale = scale,
                modifier = Modifier.mediaShelfFocus(index)
                    .then(if (returned?.cardKey == item.id) Modifier.focusRequester(returnFocus) else focusModifier(index, item))
                    .onGloballyPositioned {
                        val frame = it.boundsInWindow()
                        cardFrames[item.id] = frame
                        navigation?.updateReturnFrame(rowKey, item.id, frame)
                    },
                onClick = {
                    if (navigation == null) {
                        onOpenTitle(item)
                    } else {
                        val visible = state.layoutInfo.visibleItemsInfo.mapTo(hashSetOf()) { it.key }
                        val cards = items.mapNotNull { candidate ->
                            HomeShelfCard.fromPreview(
                                candidate, candidate.id, candidate.poster,
                                cardFrames[candidate.id]?.takeIf { candidate.id in visible },
                                platformId
                            )
                        }
                        if (!navigation.open(HomeShelfSelection(rowKey, item.id, cards))) onOpenTitle(item)
                    }
                },
                onContextMenu = { anchor -> onTitleOptions(item, anchor) },
                onFocused = {
                    focusedId = item.id
                    onFocused(index)
                }
            ) {
                BigPictureMediaArtwork(
                    item.poster, item.name, scale, media = item,
                    rank = (index + 1).takeIf { ranked }
                )
            }
        }
    }
}

@Composable
private fun BigPictureSagaShelf(
    sagas: List<PlatformSaga>,
    scale: Float,
    focusModifier: (String) -> Modifier,
    onOpen: (Int) -> Unit
) {
    var sagaContext by remember { mutableStateOf<SagaContext?>(null) }
    val cardWidth = (TvMediaRows.COMPACT_LANDSCAPE_WIDTH * scale).dp
    TvMediaShelf(
        stringResource(R.string.platform_sagas),
        scale,
        preserveLandscapeGeometry = true,
        cardWidth = cardWidth,
        subtitle = stringResource(R.string.platform_sagas_description)
    ) {
        itemsIndexed(sagas, key = { _, saga -> saga.id }) { index, saga ->
            BigPictureCard(
                cardWidth,
                (TvMediaRows.COMPACT_LANDSCAPE_HEIGHT * scale).dp,
                scale,
                modifier = Modifier.mediaShelfFocus(index).then(focusModifier("saga:${saga.id}")),
                onClick = { onOpen(saga.id) },
                onContextMenu = { anchor -> sagaContext = SagaContext(saga.id, anchor) }
            ) {
                BigPictureMediaArtwork(
                    saga.backdrop, saga.name, scale,
                    subtitle = androidx.compose.ui.res.pluralStringResource(
                        R.plurals.platform_saga_movies, saga.movieCount, saga.movieCount
                    )
                )
            }
        }
    }
    sagaContext?.let { menu ->
        CatalogPosterContextMenu(
            anchor = menu.anchor,
            onDismiss = { sagaContext = null },
            onDetails = {
                sagaContext = null
                onOpen(menu.id)
            }
        )
    }
}

private data class SagaContext(val id: Int, val anchor: Rect?)

@Composable
private fun PlatformCatalogState(state: PlatformRows, scale: Float, retry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = (32 * scale).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((12 * scale).dp)
    ) {
        if (state.loading) {
            LoadingIndicator()
        } else {
            Text(
                stringResource(if (state.failed) R.string.platform_load_failed else R.string.platform_empty),
                fontSize = (18 * scale).sp,
                color = Color.White.copy(alpha = 0.65f)
            )
            Button(onClick = retry) { Text(stringResource(R.string.platform_retry)) }
        }
    }
}
