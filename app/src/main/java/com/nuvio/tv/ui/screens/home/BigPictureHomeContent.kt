@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.ui.components.mediaShelfBottomPadding
import com.nuvio.tv.ui.components.TvMediaShelf
import com.nuvio.tv.ui.components.mediaShelfFocus
import com.nuvio.tv.ui.components.BigPictureCard
import com.nuvio.tv.ui.components.BIG_PICTURE_GUTTER
import com.nuvio.tv.ui.components.DetailEntryArtwork
import com.nuvio.tv.ui.components.PrefetchDetailArtwork
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.snapshotFlow
import com.nuvio.tv.data.trailer.TrailerPlaybackSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import androidx.tv.material3.Button
import coil3.compose.AsyncImage
import com.nuvio.tv.LocalBigPicturePastHero
import com.nuvio.tv.LocalBigPictureVideoVisible
import com.nuvio.tv.LocalBigPictureOpenRail
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.LocalSidebarExpanded
import com.nuvio.tv.R
import com.nuvio.tv.core.build.AppFeaturePolicy
import com.nuvio.tv.domain.model.LibrarySourceMode
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.StreamingPlatform
import com.nuvio.tv.domain.model.catalogRowLegacyKey
import com.nuvio.tv.domain.model.isPlaceholder
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.components.WatchedMarker
import com.nuvio.tv.ui.components.ShelfFocusScrollSpec
import com.nuvio.tv.ui.components.followShelfFocus
import com.nuvio.tv.ui.components.LocalPlaybackAvailability
import com.nuvio.tv.ui.components.canStream
import com.nuvio.tv.ui.components.continueWatchingImageModel
import com.nuvio.tv.ui.components.continueWatchingShouldBlur
import com.nuvio.tv.ui.components.formatRemainingTime
import com.nuvio.tv.ui.components.heldShelfScroll
import com.nuvio.tv.ui.components.heldShelfLandingAnimation
import com.nuvio.tv.ui.components.posteroptions.CatalogPosterContextMenu
import com.nuvio.tv.ui.navigation.HomeShelfCard
import com.nuvio.tv.ui.navigation.HomeShelfSelection
import com.nuvio.tv.ui.navigation.LocalHomeShelfNavigation
import com.nuvio.tv.ui.screens.ambient.LocalAmbientIdleController
import com.nuvio.tv.ui.screens.detail.DetailContextMenu
import com.nuvio.tv.ui.screens.detail.DetailMenuItem
import com.nuvio.tv.ui.screens.detail.contextMenuScrim
import com.nuvio.tv.ui.screens.platform.cardArt
import com.nuvio.tv.ui.theme.InterFamily
import com.nuvio.tv.ui.theme.NuvioQualityPolicy
import com.nuvio.tv.ui.theme.responsiveBigPictureScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val HERO_KEY = "big_picture_hero"
private const val PLATFORMS_KEY = "big_picture_platforms"

private data class RemovedWatchingCard(val rowKey: String, val cardKey: String, val index: Int)

@OptIn(ExperimentalFoundationApi::class)
private val KeepHomeHeroAtTop = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BigPictureHomeContent(
    viewModel: HomeViewModel,
    uiState: HomeUiState,
    presentation: ModernHomePresentationState,
    scrollToTopTrigger: Int,
    onNavigateToDetail: (String, String, String) -> Unit,
    onContinueWatchingClick: (ContinueWatchingItem) -> Unit,
    onContinueWatchingStartFromBeginning: (ContinueWatchingItem) -> Unit,
    onContinueWatchingPlayManually: (ContinueWatchingItem) -> Unit,
    showContinueWatchingManualPlayOption: Boolean,
    onNavigateToCatalogSeeAll: (String, String, String) -> Unit,
    onNavigateToFolderDetail: (String, String) -> Unit,
    onOpenPlatform: (StreamingPlatform) -> Unit,
    isCatalogItemWatched: (MetaPreview) -> Boolean
) {
    val trending by viewModel.featuredTrending.collectAsStateWithLifecycle()
    val heroes = if (uiState.kidsProfileEnabled) {
        remember(uiState.heroItems, uiState.catalogRows) { uiState.bigPictureHeroItems() }
    } else {
        trending
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    var heroIndex by rememberSaveable { mutableIntStateOf(0) }
    var rotation by remember { mutableIntStateOf(0) }
    var heroDirection by remember { mutableIntStateOf(1) }
    val hero = heroes.getOrNull(heroIndex) ?: heroes.firstOrNull()
    val tmdbSettings by viewModel.tmdbSettingsDataStore.settings.collectAsStateWithLifecycle()
    var heroLogo by remember(hero?.id, hero?.logo) {
        mutableStateOf(hero?.logo?.takeIf(String::isNotBlank))
    }
    LaunchedEffect(
        hero?.id,
        hero?.apiType,
        hero?.imdbId,
        hero?.logo,
        tmdbSettings.useArtwork,
        tmdbSettings.language
    ) {
        val item = hero ?: return@LaunchedEffect
        val suppliedLogo = item.logo?.takeIf(String::isNotBlank)
        heroLogo = suppliedLogo
        if (suppliedLogo != null || !tmdbSettings.useArtwork) return@LaunchedEffect

        heroLogo = try {
            viewModel.enrichBigPictureHero(item, tmdbSettings)
                ?.logo
                ?.takeIf(String::isNotBlank)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    val shelfNavigation = LocalHomeShelfNavigation.current
    val rows = presentation.rows.list
    val personalRows = remember(rows) {
        rows.filter { it.key == MODERN_CONTINUE_WATCHING_ROW_KEY || it.key == MODERN_UPCOMING_ROW_KEY }
    }
    val catalogRows = remember(rows, personalRows) {
        val personalKeys = personalRows.mapTo(hashSetOf()) { it.key }
        rows.filterNot { it.key in personalKeys }
    }
    val list = rememberLazyListState(cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.30f, behindFraction = 0.20f)
    })
    val ambientShowing = LocalAmbientIdleController.current?.isShowing?.collectAsStateWithLifecycle()?.value == true
    val contentFocus = LocalContentFocusRequester.current
    val standaloneFocus = remember { FocusRequester() }
    val defaultFocus = if (contentFocus == FocusRequester.Default) standaloneFocus else contentFocus
    val restoreFocus = remember { FocusRequester() }
    val railOpen = LocalSidebarExpanded.current
    val reportPastHero = LocalBigPicturePastHero.current
    val reportVideoVisible = LocalBigPictureVideoVisible.current
    val openRail = LocalBigPictureOpenRail.current
    val horizontalBringIntoView = LocalBringIntoViewSpec.current
    var optionsKey by remember { mutableStateOf<String?>(null) }
    var optionsAnchor by remember { mutableStateOf<Rect?>(null) }
    var removedWatchingCard by remember { mutableStateOf<RemovedWatchingCard?>(null) }
    var focusedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var focusedRow by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreKey by remember {
        mutableStateOf<String?>(
            focusedKey ?: if (hero != null) HERO_KEY else
                personalRows.firstOrNull()?.items?.list?.firstOrNull()?.key
                    ?: catalogRows.firstOrNull()?.key
                    ?: PLATFORMS_KEY
        )
    }
    var sidebarWasExpanded by remember { mutableStateOf(railOpen) }
    var deferredRestoreRow by remember { mutableStateOf<String?>(null) }
    var rowToAlign by remember { mutableStateOf<String?>(null) }
    var verticalHold by remember { mutableStateOf(false) }
    val focusedCardsByRow = remember { mutableMapOf<String, String>() }
    val rowOrder = remember(personalRows, catalogRows, uiState.kidsProfileEnabled) {
        // The hero slot still exists as a spacer while there is no featured title.
        listOf(HERO_KEY) + personalRows.map { it.key } +
            (if (uiState.kidsProfileEnabled) emptyList() else listOf(PLATFORMS_KEY)) +
            catalogRows.map { it.key }
    }
    val heroHaze = remember {
        if (NuvioQualityPolicy.supportsBlur(Build.VERSION.SDK_INT)) HazeState() else null
    }

    fun recordFocus(row: String, key: String) {
        focusedCardsByRow[row] = key
        val previousRow = focusedRow
        if (row != previousRow && previousRow != null && restoreKey == null && removedWatchingCard == null) {
            rowToAlign = row
        }
        focusedRow = row
        focusedKey = key
        viewModel.setLiveFocusedRowKey(row.takeUnless { it == HERO_KEY || it == PLATFORMS_KEY })
    }

    fun advance(step: Int = 1) {
        val nextIndex = bigPictureHeroIndexAfterStep(heroIndex, heroes.size, step) ?: return
        heroDirection = if (step < 0) -1 else 1
        heroIndex = nextIndex
        rotation++
    }

    BoxWithConstraints(Modifier.fillMaxSize().contextMenuScrim(optionsAnchor.takeIf { optionsKey != null })) {
        val scale = responsiveBigPictureScale(maxWidth, 1920.dp, minimum = 0.35f)
        val heroHeight = (maxHeight * 0.05f + (95 * scale).dp) +
            minOf(maxHeight * 0.744f, (768 * scale).dp)
        val density = LocalDensity.current
        val scrolled by remember(list) {
            derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 }
        }
        val pastHero by remember(list) { derivedStateOf { list.firstVisibleItemIndex > 0 } }
        val viewportCenter = with(density) { maxHeight.roundToPx() / 2 }
        val platformCardSize = homeShelfCardSize(scale, landscape = true, compact = true)
        val shelfCardSizes = remember(rows, scale, uiState.modernLandscapePostersEnabled) {
            rows.associate { row ->
                val chronological = row.key == MODERN_CONTINUE_WATCHING_ROW_KEY || row.key == MODERN_UPCOMING_ROW_KEY
                val landscape = chronological || (
                    uiState.modernLandscapePostersEnabled && !row.title.trimStart().startsWith("Top 10", ignoreCase = true)
                )
                row.key to homeShelfCardSize(scale, landscape, compact = row.key == MODERN_CONTINUE_WATCHING_ROW_KEY)
            }
        }
        val bottomPadding = catalogRows.lastOrNull()?.let { last ->
            val card = shelfCardSizes.getValue(last.key)
            val shelfBottom = mediaShelfBottomPadding(scale, landscape = card.width > card.height)
            (maxHeight / 2 - shelfBottom - card.height / 2).coerceAtLeast(0.dp)
        } ?: (maxHeight / 2)
        fun shelfAnchor(item: LazyListItemInfo): Int {
            val key = item.key as? String ?: return 0
            val card = if (key == PLATFORMS_KEY) platformCardSize else shelfCardSizes[key]
            if (card == null) return 0
            val bottom = mediaShelfBottomPadding(scale, landscape = card.width > card.height)
            return with(density) {
                // Center the card itself; the heading and the spacing below it are asymmetric.
                viewportCenter - item.size + bottom.roundToPx() + card.height.roundToPx() / 2
            }
        }
        val scroll by remember(list, scale, density) {
            derivedStateOf {
                if (list.firstVisibleItemIndex > 0) 336f
                else with(density) { list.firstVisibleItemScrollOffset.toDp().value / scale }.coerceAtMost(336f)
            }
        }
        LaunchedEffect(pastHero) { reportPastHero(pastHero) }
        val heroFocused = focusedRow == HERO_KEY || focusedRow == null
        val heroVisible = !scrolled && heroFocused && !ambientShowing && optionsKey == null &&
            !uiState.showPosterListPicker && shelfNavigation?.handoff == null &&
            lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
        val trailersEnabled = AppFeaturePolicy.inAppTrailerPlaybackEnabled && !uiState.kidsProfileEnabled
        val latestRailOpen by rememberUpdatedState(railOpen)
        val heroKey = hero?.let { it.apiType to it.id }
        var source by remember(heroKey, rotation) { mutableStateOf<TrailerPlaybackSource?>(null) }
        var firstFrame by remember(heroKey, rotation) { mutableStateOf(false) }
        var trailerFinished by remember(heroKey, rotation) { mutableStateOf(false) }
        var videoGlass by remember { mutableStateOf(false) }
        LaunchedEffect(heroKey) {
            hero?.let(viewModel::refreshPosterLibraryStatus)
        }

        LaunchedEffect(heroKey, rotation, heroVisible, trailersEnabled, heroes.size) {
            val item = hero ?: return@LaunchedEffect
            if (!heroVisible) return@LaunchedEffect

            source = null
            firstFrame = false
            trailerFinished = false
            snapshotFlow { latestRailOpen }.first { !it }
            try {
                val preview = if (trailersEnabled) coroutineScope {
                    val resolved = async {
                        withTimeoutOrNull(12_000) { viewModel.resolveFeaturedTrailer(item) }
                    }
                    delay(2500)
                    resolved.await()
                } else null

                if (preview != null) {
                    snapshotFlow { latestRailOpen }.first { !it }
                    source = preview
                    withTimeoutOrNull(10_000) {
                        snapshotFlow { firstFrame || trailerFinished }.first { it }
                    }
                    if (firstFrame && !trailerFinished) {
                        snapshotFlow { trailerFinished }.first { it }
                    }
                    source = null
                    if (firstFrame) delay(FEATURED_TRAILER_FADE_OUT_MS.toLong())
                    delay(700)
                } else {
                    delay(if (trailersEnabled) 2500 else 6500)
                }

                snapshotFlow { latestRailOpen }.first { !it }
                if (heroes.size > 1) advance()
            } finally {
                source = null
            }
        }

        val playingSource = source.takeIf { heroVisible }
        val previewVisible = playingSource != null && firstFrame
        LaunchedEffect(previewVisible, reportVideoVisible) {
            if (!previewVisible && videoGlass) delay(FEATURED_TRAILER_FADE_OUT_MS.toLong())
            videoGlass = previewVisible
            reportVideoVisible(previewVisible)
        }
        DisposableEffect(reportVideoVisible) {
            onDispose { reportVideoVisible(false) }
        }
        val menuHaze = heroHaze.takeIf { optionsKey != null && !videoGlass }
        val backdrop = remember(hero) { hero?.bigPictureHeroArtwork() }
        PrefetchDetailArtwork(backdrop, heroFocused)
        val heroButtonHaze = heroHaze.takeIf { !scrolled && !videoGlass }
        BigPictureHomeBackdrop(
            artwork = backdrop,
            mediaKey = hero?.id,
            direction = heroDirection,
            scroll = { scroll },
            trailerUrl = playingSource?.videoUrl,
            trailerAudioUrl = playingSource?.audioUrl,
            onTrailerFirstFrame = { firstFrame = true },
            onTrailerFinished = { trailerFinished = true },
            modifier = (menuHaze ?: heroButtonHaze)?.let { Modifier.hazeSource(it) } ?: Modifier
        )

        var lastScrollRequest by rememberSaveable { mutableIntStateOf(0) }
        LaunchedEffect(scrollToTopTrigger) {
            if (scrollToTopTrigger > lastScrollRequest) {
                lastScrollRequest = scrollToTopTrigger
                list.scrollToItem(0)
                restoreKey = if (hero != null) HERO_KEY else PLATFORMS_KEY
            }
        }
        LaunchedEffect(railOpen) {
            val nextRestoreKey = resolveHomeFocusKeyAfterSidebarTransition(
                sidebarWasExpanded = sidebarWasExpanded,
                sidebarExpanded = railOpen,
                focusedKey = focusedKey,
                currentRestoreKey = restoreKey
            )
            sidebarWasExpanded = railOpen
            if (nextRestoreKey != restoreKey) restoreKey = nextRestoreKey
        }
        LaunchedEffect(restoreKey, deferredRestoreRow, railOpen) {
            if (restoreKey != null && deferredRestoreRow == null && !railOpen) {
                repeat(2) { withFrameNanos { } }
                if (!runCatching { restoreFocus.requestFocus() }.getOrDefault(false)) {
                    runCatching { defaultFocus.requestFocus() }
                }
                restoreKey = null
            }
        }
        val shelfReturn = shelfNavigation?.returnSelection
        LaunchedEffect(shelfReturn, rowOrder, catalogRows) {
            val target = shelfReturn ?: return@LaunchedEffect
            val rowIndex = rowOrder.indexOf(target.rowKey)
            val row = catalogRows.firstOrNull { it.key == target.rowKey }
            if (rowIndex >= 0 && row?.items?.list?.any { it.key == target.cardKey } == true) {
                if (list.layoutInfo.visibleItemsInfo.none { it.key == target.rowKey }) {
                    list.scrollToItem(rowIndex)
                }
                focusedRow = target.rowKey
                focusedKey = target.cardKey
                deferredRestoreRow = target.rowKey
                restoreKey = target.cardKey
                rowToAlign = target.rowKey
            }
            shelfNavigation?.consumeReturn(target)
        }
        LaunchedEffect(removedWatchingCard, personalRows, railOpen) {
            val removed = removedWatchingCard ?: return@LaunchedEffect
            if (railOpen) return@LaunchedEffect
            val sameRow = personalRows.firstOrNull { it.key == removed.rowKey }
            val remaining = sameRow?.items?.list.orEmpty()
            if (remaining.any { it.key == removed.cardKey }) return@LaunchedEffect

            val nextRow = if (sameRow != null) sameRow else personalRows.firstOrNull()
            val target = if (sameRow != null) {
                remaining.getOrNull(removed.index) ?: remaining.lastOrNull()
            } else {
                nextRow?.items?.list?.firstOrNull()
            }
            val rowKey = nextRow?.key?.takeIf { target != null } ?: PLATFORMS_KEY
            val rowIndex = rowOrder.indexOf(rowKey)
            if (list.layoutInfo.visibleItemsInfo.none { it.key == rowKey }) {
                list.scrollToItem(rowIndex)
            }
            deferredRestoreRow = rowKey.takeUnless { it == PLATFORMS_KEY }
            restoreKey = target?.key ?: PLATFORMS_KEY
            removedWatchingCard = null
        }
        val verticalScroll = remember { ShelfFocusScrollSpec() }
        val distanceToFocusedRow by rememberUpdatedState {
            val index = rowOrder.indexOf(rowToAlign)
            val info = list.layoutInfo
            val visible = info.visibleItemsInfo
            val row = visible.firstOrNull { it.index == index }
            when {
                index < 0 || visible.isEmpty() -> null
                row != null -> (row.offset - shelfAnchor(row)).toFloat()
                // Bring the focused item into the layout window without jumping the viewport.
                index < visible.first().index -> -viewportCenter.toFloat()
                else -> viewportCenter.toFloat()
            }
        }
        LaunchedEffect(rowToAlign != null, list, verticalScroll, verticalHold) {
            if (rowToAlign != null && !verticalHold) {
                list.followShelfFocus(verticalScroll) { distanceToFocusedRow() }
                rowToAlign = null
            }
        }

        // Single steps center the focused row. During a hold, move the viewport first
        // and transfer focus after the chosen row has settled at that same anchor.
        CompositionLocalProvider(LocalBringIntoViewSpec provides KeepHomeHeroAtTop) {
            val holdModifier = Modifier.heldShelfScroll(
                state = list,
                horizontal = false,
                viewportSize = { list.layoutInfo.viewportSize.height },
                onActive = { active ->
                    verticalHold = active
                    if (active) rowToAlign = null
                },
                onLand = landing@{
                    val landing = list.layoutInfo.visibleItemsInfo
                        .filter { item ->
                            when (item.key) {
                                HERO_KEY -> hero != null
                                PLATFORMS_KEY -> true
                                else -> rows.any { it.key == item.key && it.items.list.isNotEmpty() }
                            }
                        }
                        .minByOrNull { kotlin.math.abs(it.offset - shelfAnchor(it)) }
                        ?: return@landing
                    val rowKey = landing.key as String
                    val delta = landing.offset - shelfAnchor(landing)
                    if (delta != 0) list.animateScrollBy(delta.toFloat(), heldShelfLandingAnimation)
                    val previous = focusedCardsByRow[rowKey]
                    val key = when (rowKey) {
                        HERO_KEY -> HERO_KEY
                        PLATFORMS_KEY -> previous ?: PLATFORMS_KEY
                        else -> {
                            val cards = rows.firstOrNull { it.key == rowKey }?.items?.list.orEmpty()
                            cards.firstOrNull { it.key == previous }?.key ?: cards.firstOrNull()?.key
                        }
                    } ?: return@landing
                    deferredRestoreRow = rowKey.takeUnless { it == HERO_KEY || it == PLATFORMS_KEY }
                    restoreKey = key
                }
            )
            LazyColumn(
                Modifier.fillMaxSize()
                    .then(holdModifier)
                    .then(if (menuHaze != null) Modifier.hazeSource(menuHaze) else Modifier),
                state = list,
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                if (hero != null) {
                    item(HERO_KEY) {
                        BigPictureHomeHero(
                            item = hero,
                            logo = heroLogo,
                            scale = scale,
                            height = heroHeight,
                            index = heroIndex,
                            count = heroes.size,
                            direction = heroDirection,
                            videoVisible = videoGlass,
                            inLibrary = uiState.posterLibraryMembership[homeItemStatusKey(hero.id, hero.apiType)] == true,
                            onLibrary = {
                                if (uiState.librarySourceMode == LibrarySourceMode.LOCAL) {
                                    viewModel.togglePosterLibrary(hero, hero.sourceAddonBaseUrl)
                                } else {
                                    viewModel.openPosterListPicker(hero, hero.sourceAddonBaseUrl)
                                }
                            },
                            hazeState = heroButtonHaze,
                            onCycle = ::advance,
                            onOpenRail = openRail,
                            onOpen = {
                                HeroBackdropState.update(backdrop)
                                onNavigateToDetail(hero.id, hero.apiType, hero.sourceAddonBaseUrl.orEmpty())
                            },
                            focusRequester = if (restoreKey == HERO_KEY) restoreFocus else defaultFocus,
                            onFocused = { recordFocus(HERO_KEY, HERO_KEY) }
                        )
                    }
                } else {
                    item(HERO_KEY) {
                        Spacer(Modifier.height(maxHeight * 0.05f + (82 * scale).dp))
                    }
                }

                fun LazyListScope.addShelf(row: HeroCarouselRow) {
                    item(row.key) {
                        val catalogId = row.catalogId
                        val addonId = row.addonId
                        val type = row.apiType
                        val continueWatchingRow = row.key == MODERN_CONTINUE_WATCHING_ROW_KEY
                        val chronological = continueWatchingRow || row.key == MODERN_UPCOMING_ROW_KEY
                        val ranked = !chronological && row.title.trimStart().startsWith("Top 10", ignoreCase = true)
                        val cardSize = shelfCardSizes.getValue(row.key)
                        val horizontal = cardSize.width > cardSize.height
                        val cards = if (ranked) row.items.list.take(10) else row.items.list
                        val rowState = rememberLazyListState()
                        val allKey = "${row.key}_all"
                        val cardCoordinates = remember(row.key) { mutableMapOf<String, LayoutCoordinates>() }
                        fun cardFrame(key: String): Rect? =
                            cardCoordinates[key]?.takeIf { it.isAttached }?.boundsInWindow()
                        LaunchedEffect(restoreKey, deferredRestoreRow, railOpen) {
                            val target = if (restoreKey == allKey) cards.size else cards.indexOfFirst { it.key == restoreKey }
                            if (target in 0 until rowState.layoutInfo.totalItemsCount &&
                                rowState.layoutInfo.visibleItemsInfo.none { it.index == target }
                            ) {
                                rowState.scrollToItem(target)
                            }
                            if (deferredRestoreRow == row.key && !railOpen) {
                                // A wrap can select a poster outside the lazy row's composed window.
                                // Wait for that poster to attach before handing it the remote focus.
                                withFrameNanos { }
                                if (runCatching { restoreFocus.requestFocus() }.getOrDefault(false)) {
                                    restoreKey = null
                                }
                                deferredRestoreRow = null
                            }
                        }
                        val loading = row.isLoading && row.items.list.firstOrNull()?.imageUrl.isPlaceholder()
                        LaunchedEffect(row.key, loading) {
                            if (loading && catalogId != null && addonId != null && type != null) {
                                delay(160)
                                viewModel.requestLazyCatalogLoad(catalogRowLegacyKey(addonId, type, catalogId))
                            }
                        }
                        val (width, height) = cardSize
                        val shelfTitle = remember(row.title) { normalizeBigPictureShelfTitle(row.title) }
                        TvMediaShelf(
                            shelfTitle, scale, state = rowState, preserveLandscapeGeometry = horizontal,
                            landscapeGap = if (chronological) TvMediaRows.CHRONOLOGICAL_CARD_GAP else TvMediaRows.WIDE_CARD_GAP,
                            horizontalBringIntoViewSpec = horizontalBringIntoView,
                            cardWidth = width,
                            restoreFocus = false
                        ) {
                            itemsIndexed(cards, key = { _, card -> card.key }) { index, card ->
                                val payload = card.payload
                                val meta = card.metaPreview
                                val watching = (payload as? ModernPayload.ContinueWatching)?.item
                                val subtitle = card.subtitle.takeIf { chronological && !continueWatchingRow }
                                val focus = Modifier.mediaShelfFocus(index)
                                    .then(if (restoreKey == card.key) Modifier.focusRequester(restoreFocus) else Modifier)
                                val artwork = if (watching != null) {
                                    continueWatchingImageModel(
                                        watching, uiState.useEpisodeThumbnailsInCw, allowPosterFallback = false
                                    )
                                } else {
                                    resolveBigPictureCardArtwork(
                                        episodeThumbnail = null,
                                        backdrop = card.heroPreview.backdrop,
                                        poster = card.imageUrl,
                                        preferBackdrop = horizontal
                                    )
                                }
                                val prefetchArtwork = if (!chronological && payload is ModernPayload.Catalog) {
                                    card.heroPreview.backdrop ?: artwork
                                } else null
                                DisposableEffect(cardCoordinates, card.key) {
                                    onDispose { cardCoordinates.remove(card.key) }
                                }
                                Box {
                                    BigPictureCard(
                                        width, height, scale,
                                        modifier = focus.onGloballyPositioned { coordinates ->
                                            cardCoordinates[card.key] = coordinates
                                            if (shelfNavigation?.handoff?.opening == false) {
                                                shelfNavigation.updateReturnFrame(row.key, card.key, coordinates.boundsInWindow())
                                            }
                                        },
                                        cornerRadius = if (chronological) TvMediaRows.dp(TvMediaRows.FEATURED_CARD_RADIUS, scale)
                                        else TvMediaRows.cardRadius(scale, wide = horizontal),
                                        keepFocusAppearance = optionsKey == card.key,
                                        prefetchArtwork = prefetchArtwork,
                                        onFocusSettled = if (!chronological && payload is ModernPayload.Catalog && meta != null) {
                                            { viewModel.onItemFocus(meta) }
                                        } else null,
                                        onClick = {
                                            when (payload) {
                                                is ModernPayload.Catalog -> if (!loading) {
                                                    val selection = if (shelfNavigation != null && !chronological) {
                                                        val visibleKeys = rowState.layoutInfo.visibleItemsInfo
                                                            .mapTo(hashSetOf()) { it.key }
                                                        HomeShelfSelection(
                                                            row.key,
                                                            card.key,
                                                            cards.mapNotNull { candidate ->
                                                                HomeShelfCard.fromCatalog(
                                                                    candidate,
                                                                    artwork = resolveBigPictureCardArtwork(
                                                                        null, candidate.heroPreview.backdrop,
                                                                        candidate.imageUrl, horizontal
                                                                    ),
                                                                    frame = if (candidate.key in visibleKeys) cardFrame(candidate.key) else null
                                                                )
                                                            }
                                                        )
                                                    } else null
                                                    if (selection == null || shelfNavigation?.open(selection) != true) {
                                                        meta?.let(DetailEntryArtwork::remember)
                                                        HeroBackdropState.update(card.heroPreview.backdrop)
                                                        onNavigateToDetail(payload.itemId, payload.itemType, payload.addonBaseUrl)
                                                    }
                                                }
                                                is ModernPayload.CollectionFolder -> onNavigateToFolderDetail(payload.collectionId, payload.folderId)
                                                is ModernPayload.ContinueWatching -> onContinueWatchingClick(payload.item)
                                            }
                                        },
                                        onLongClick = when {
                                            loading -> null
                                            watching != null -> {
                                                {
                                                    optionsAnchor = cardFrame(card.key)
                                                    optionsKey = card.key
                                                }
                                            }
                                            meta != null && payload is ModernPayload.Catalog -> {
                                                {
                                                    optionsAnchor = cardFrame(card.key)
                                                    optionsKey = card.key
                                                    viewModel.refreshPosterLibraryStatus(meta)
                                                }
                                            }
                                            else -> null
                                        },
                                        onFocused = {
                                            recordFocus(row.key, card.key)
                                            if (index >= row.items.list.lastIndex - 2 && row.hasMore && !row.isLoading &&
                                                catalogId != null && addonId != null && type != null
                                            ) {
                                                viewModel.onEvent(HomeEvent.OnLoadMoreCatalog(catalogId, addonId, type))
                                            }
                                        }
                                    ) {
                                        BigPictureMediaArtwork(
                                            artwork = artwork,
                                            title = card.title,
                                            logo = card.heroPreview.logo.takeIf { chronological || (horizontal && uiState.alwaysShowLandscapeClearlogo) },
                                            subtitle = subtitle,
                                            scale = scale,
                                            continueWatching = watching.takeIf { continueWatchingRow },
                                            rank = (index + 1).takeIf { ranked },
                                            blurArtwork = watching != null && continueWatchingShouldBlur(
                                                watching, uiState.blurUnwatchedEpisodes, uiState.useEpisodeThumbnailsInCw
                                            ),
                                            watchedLabel = if (meta != null && isCatalogItemWatched(meta)) {
                                                stringResource(R.string.big_picture_watched)
                                            } else null,
                                            fallbackArtwork = watching?.let {
                                                continueWatchingImageModel(
                                                    it, useEpisodeThumbnails = false, allowPosterFallback = false
                                                )
                                            } ?: meta?.rawPosterUrl?.takeIf { artwork == card.imageUrl }
                                        )
                                    }
                                    fun closeMenu() {
                                        optionsKey = null
                                        deferredRestoreRow = row.key
                                        restoreKey = card.key
                                    }
                                    if (watching != null && optionsKey == card.key) {
                                        ContinueWatchingContextMenu(
                                            item = watching,
                                            hazeState = menuHaze,
                                            anchor = optionsAnchor,
                                            showPlayManually = showContinueWatchingManualPlayOption,
                                            onDismiss = ::closeMenu,
                                            onRemove = {
                                                rowToAlign = null
                                                removedWatchingCard = RemovedWatchingCard(row.key, card.key, index)
                                                optionsKey = null
                                                viewModel.onEvent(watching.removeFromContinueWatchingEvent())
                                            },
                                            onDetails = {
                                                closeMenu()
                                                HeroBackdropState.update(null)
                                                onNavigateToDetail(watching.contentId(), watching.contentType(), "")
                                            },
                                            onStartFromBeginning = {
                                                closeMenu()
                                                onContinueWatchingStartFromBeginning(watching)
                                            },
                                            onPlayManually = {
                                                closeMenu()
                                                onContinueWatchingPlayManually(watching)
                                            },
                                            onMarkWatched = {
                                                closeMenu()
                                                viewModel.onEvent(HomeEvent.OnMarkContinueWatchingWatched(watching))
                                            }
                                        )
                                    } else if (optionsKey == card.key && meta != null && payload is ModernPayload.Catalog) {
                                        CatalogContextMenu(
                                            item = meta,
                                            uiState = uiState,
                                            hazeState = menuHaze,
                                            anchor = optionsAnchor,
                                            onDismiss = ::closeMenu,
                                            onDetails = {
                                                closeMenu()
                                                HeroBackdropState.update(card.heroPreview.backdrop)
                                                onNavigateToDetail(payload.itemId, payload.itemType, payload.addonBaseUrl)
                                            },
                                            onLibraryAction = {
                                                closeMenu()
                                                if (uiState.librarySourceMode != LibrarySourceMode.LOCAL) {
                                                    viewModel.openPosterListPicker(meta, payload.addonBaseUrl)
                                                } else {
                                                    viewModel.togglePosterLibrary(meta, payload.addonBaseUrl)
                                                }
                                            },
                                            onWatchedAction = {
                                                closeMenu()
                                                if (meta.apiType.equals("movie", ignoreCase = true)) {
                                                    viewModel.togglePosterMovieWatched(meta)
                                                } else {
                                                    viewModel.togglePosterSeriesWatched(meta)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            if (row.hasMore && catalogId != null && addonId != null && type != null) {
                                item(allKey) {
                                    BigPictureCard(
                                        width, height, scale,
                                        modifier = Modifier.mediaShelfFocus(cards.size)
                                            .then(if (restoreKey == allKey) Modifier.focusRequester(restoreFocus) else Modifier),
                                        onClick = { onNavigateToCatalogSeeAll(catalogId, addonId, type) },
                                        onFocused = { recordFocus(row.key, allKey) }
                                    ) {
                                        Text(stringResource(R.string.big_picture_see_all), color = Color.White, fontSize = (20 * scale).sp)
                                    }
                                }
                            }
                        }
                    }
                }

                personalRows.forEach { addShelf(it) }
                if (!uiState.kidsProfileEnabled) {
                    item(PLATFORMS_KEY) {
                        TvMediaShelf(
                            stringResource(R.string.big_picture_explore_platforms),
                            scale,
                            preserveLandscapeGeometry = true,
                            horizontalBringIntoViewSpec = horizontalBringIntoView,
                            cardWidth = platformCardSize.width,
                            restoreFocus = false
                        ) {
                            items(StreamingPlatform.entries, key = { it.id }) { platform ->
                                val key = if (platform == StreamingPlatform.NETFLIX) PLATFORMS_KEY else platform.id
                                BigPictureCard(
                                    platformCardSize.width,
                                    platformCardSize.height,
                                    scale,
                                    modifier = Modifier.mediaShelfFocus(platform.ordinal).then(when {
                                        restoreKey == key -> Modifier.focusRequester(restoreFocus)
                                        platform == StreamingPlatform.NETFLIX && hero == null -> Modifier.focusRequester(defaultFocus)
                                        else -> Modifier
                                    }),
                                    accent = Color(platform.accent),
                                    cornerRadius = TvMediaRows.dp(TvMediaRows.FEATURED_CARD_RADIUS, scale),
                                    onClick = { onOpenPlatform(platform) },
                                    onFocused = { recordFocus(PLATFORMS_KEY, key) }
                                ) {
                                    AsyncImage(platform.cardArt, platform.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                }
                            }
                        }
                    }
                }
                catalogRows.forEach { addShelf(it) }
                if (catalogRows.isEmpty()) {
                    item("big_picture_empty") {
                        Column(Modifier.padding(horizontal = (BIG_PICTURE_GUTTER * scale).dp)) {
                            Text(
                                uiState.error ?: stringResource(R.string.web_no_catalogs),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = (18 * scale).sp
                            )
                            if (uiState.error != null) {
                                Button(onClick = { viewModel.onEvent(HomeEvent.OnRetry) }) {
                                    Text(stringResource(R.string.platform_retry))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

}

private fun homeShelfCardSize(scale: Float, landscape: Boolean, compact: Boolean): DpSize = when {
    compact -> DpSize(
        (TvMediaRows.COMPACT_LANDSCAPE_WIDTH * scale).dp,
        (TvMediaRows.COMPACT_LANDSCAPE_HEIGHT * scale).dp
    )
    landscape -> DpSize((510f * scale).dp, (297.6f * scale).dp)
    else -> DpSize(TvMediaRows.dp(TvMediaRows.POSTER_WIDTH, scale), TvMediaRows.dp(TvMediaRows.POSTER_HEIGHT, scale))
}

@Composable
private fun CatalogContextMenu(
    item: MetaPreview,
    uiState: HomeUiState,
    hazeState: HazeState?,
    anchor: Rect?,
    onDismiss: () -> Unit,
    onDetails: () -> Unit,
    onLibraryAction: () -> Unit,
    onWatchedAction: () -> Unit
) {
    val statusKey = homeItemStatusKey(item.id, item.apiType)
    CatalogPosterContextMenu(
        manageLists = uiState.librarySourceMode != LibrarySourceMode.LOCAL,
        inLibrary = uiState.posterLibraryMembership[statusKey] == true,
        libraryPending = statusKey in uiState.posterLibraryPending,
        showWatched = item.apiType.lowercase() in setOf("movie", "series", "tv", "anime"),
        watched = uiState.movieWatchedStatus[statusKey] == true,
        watchedPending = statusKey in uiState.movieWatchedPending,
        anchor = anchor,
        hazeState = hazeState,
        onDismiss = onDismiss,
        onDetails = onDetails,
        onLibraryAction = onLibraryAction,
        onWatchedAction = onWatchedAction
    )
}

@Composable
private fun ContinueWatchingContextMenu(
    item: ContinueWatchingItem,
    hazeState: HazeState?,
    anchor: Rect?,
    showPlayManually: Boolean,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onDetails: () -> Unit,
    onStartFromBeginning: () -> Unit,
    onPlayManually: () -> Unit,
    onMarkWatched: () -> Unit
) {
    val canPlay = LocalPlaybackAvailability.current.canStream(item)
    val firstItem = remember { FocusRequester() }
    DetailContextMenu(onDismiss, firstItem, hazeState, anchor) {
        DetailMenuItem(
            Icons.Default.Info,
            stringResource(R.string.cw_action_go_to_details),
            modifier = Modifier.focusRequester(firstItem),
            onClick = onDetails
        )
        if (showPlayManually && canPlay) {
            DetailMenuItem(Icons.Default.PlayArrow, stringResource(R.string.play_manually), onClick = onPlayManually)
        }
        if (item is ContinueWatchingItem.InProgress && canPlay) {
            DetailMenuItem(Icons.Default.Replay, stringResource(R.string.cw_action_start_from_beginning), onClick = onStartFromBeginning)
        }
        if (item.canMarkWatched()) {
            DetailMenuItem(Icons.Default.Check, stringResource(R.string.hero_mark_watched), onClick = onMarkWatched)
        }
        DetailMenuItem(Icons.Default.DeleteOutline, stringResource(R.string.cw_action_remove), onClick = onRemove)
    }
}

private val CatalogTypeSuffix = Regex(
    """\s+-\s+(Movies?|Series|Anime|Películas?)$""",
    RegexOption.IGNORE_CASE
)

internal fun normalizeBigPictureShelfTitle(title: String): String {
    val trimmed = title.trimEnd()
    val suffix = CatalogTypeSuffix.find(trimmed)?.groupValues?.get(1)
    val normalized = if (suffix == null) {
        trimmed
    } else {
        Regex("""(?:\s+-\s+${Regex.escape(suffix)})+$""", RegexOption.IGNORE_CASE)
            .replace(trimmed, "")
    }
    return normalized.trim().trimStart { it == '-' || it.isWhitespace() }
}

@Composable
internal fun BigPictureMediaArtwork(
    artwork: String?,
    title: String,
    scale: Float,
    logo: String? = null,
    subtitle: String? = null,
    continueWatching: ContinueWatchingItem? = null,
    rating: String? = null,
    rank: Int? = null,
    blurArtwork: Boolean = false,
    watchedLabel: String? = null,
    fallbackArtwork: String? = null,
    media: MetaPreview? = null
) {
    var usingFallback by remember(artwork, fallbackArtwork) {
        mutableStateOf(artwork.isNullOrBlank() && !fallbackArtwork.isNullOrBlank())
    }
    var failed by remember(artwork, fallbackArtwork) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            if (usingFallback) fallbackArtwork else artwork, title,
            Modifier.fillMaxSize().then(if (blurArtwork && !usingFallback) Modifier.blur((16 * scale).dp) else Modifier),
            contentScale = ContentScale.Crop,
            onError = {
                if (!usingFallback && !fallbackArtwork.isNullOrBlank() && fallbackArtwork != artwork) {
                    usingFallback = true
                } else {
                    failed = true
                }
            }
        )
        val showCaption = continueWatching != null || logo != null || subtitle != null || artwork == null || failed
        if (showCaption || continueWatching != null) {
            val shade = if (showCaption) 0.84f else 0.62f
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = shade))))
                    .padding((18 * scale).dp)
            ) {
                if (showCaption) {
                    var logoFailed by remember(logo) { mutableStateOf(false) }
                    if (logo != null && !logoFailed) {
                        AsyncImage(
                            logo, null, Modifier.fillMaxWidth(0.57f).height((63 * scale).dp),
                            contentScale = ContentScale.Inside, alignment = Alignment.BottomStart,
                            onError = { logoFailed = true }
                        )
                    } else {
                        Text(title, color = Color.White, fontSize = (20 * scale).sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    }
                    if (subtitle != null) {
                        Text(
                            subtitle, color = Color.White.copy(alpha = 0.72f), fontSize = (15 * scale).sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (continueWatching != null) {
                    if (showCaption) Spacer(Modifier.height((8 * scale).dp))
                    ContinueWatchingCardFooter(continueWatching, scale)
                }
            }
        }
        if (watchedLabel != null || media?.let { com.nuvio.tv.ui.components.LocalWatchedTitles.current.contains(it) } == true) {
            WatchedMarker(
                modifier = Modifier.align(Alignment.TopEnd).padding((10 * scale).dp),
                size = (23 * scale).dp,
                iconSize = (14 * scale).dp
            )
        }
        if (rating != null) {
            Text(
                rating, color = Color.White, fontSize = (13 * scale).sp,
                modifier = Modifier.align(Alignment.TopStart).padding((10 * scale).dp)
                    .background(Color.Black.copy(alpha = 0.72f)).padding(horizontal = (8 * scale).dp)
            )
        }
        if (rank != null) {
            Text(
                rank.toString(), color = Color(0xFFE7E7E7),
                style = TextStyle(
                    fontFamily = InterFamily, fontSize = (71 * scale).sp, fontWeight = FontWeight.ExtraBold,
                    shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 10 * scale)
                ),
                modifier = Modifier.align(Alignment.TopStart).padding(start = (8 * scale).dp)
            )
        }
    }
}

@Composable
private fun ContinueWatchingCardFooter(item: ContinueWatchingItem, scale: Float) {
    val playback = (item as? ContinueWatchingItem.InProgress)?.progress
    val nextUp = (item as? ContinueWatchingItem.NextUp)?.info
    val season = playback?.season ?: nextUp?.season
    val episode = playback?.episode ?: nextUp?.episode
    val progress = playback?.progressPercentage?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val label = if (season != null && episode != null) {
        "S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
    } else {
        playback?.takeIf { it.duration > 0 }?.let {
            val remainingMs = it.duration - it.resolveResumePosition(it.duration)
            formatRemainingTime(remainingMs, "%dh %dm", "%dm", "<1m")
        }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (nextUp != null) {
            val status = if (nextUp.hasAired) {
                stringResource(R.string.next_episode_label)
            } else {
                val date = nextUp.airDateLabel
                if (date.isNullOrBlank()) stringResource(R.string.cw_upcoming)
                else stringResource(R.string.cw_airs_date, date)
            }
            Text(
                status,
                modifier = Modifier.weight(1f),
                color = Color.White,
                fontSize = (21 * scale).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Canvas(
                Modifier.weight(1f).height((8 * scale).dp)
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }
            ) {
                val corner = CornerRadius(size.height / 2)
                drawRoundRect(Color.White.copy(alpha = 0.30f), cornerRadius = corner)
                if (progress > 0f) {
                    val fill = (size.width * progress).coerceAtLeast(size.height).coerceAtMost(size.width)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.92f),
                        topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - fill else 0f, 0f),
                        size = Size(fill, size.height),
                        cornerRadius = corner
                    )
                }
            }
        }
        if (label != null) {
            Spacer(Modifier.width((14 * scale).dp))
            Text(label, color = Color.White, fontSize = (21 * scale).sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
