package com.nuvio.tv.ui.screens.cast

import com.nuvio.tv.ui.components.mediaShelfFocus
import com.nuvio.tv.ui.components.DetailEntryArtwork
import androidx.activity.compose.BackHandler
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PersonDetail
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.posteroptions.PosterOptionsHost
import com.nuvio.tv.ui.screens.detail.DetailDescriptionOverlay
import com.nuvio.tv.ui.screens.detail.DetailHeroSynopsis
import com.nuvio.tv.ui.screens.detail.BigPictureDetailLayout
import com.nuvio.tv.ui.screens.detail.LocalBigPictureDetailLayout
import com.nuvio.tv.ui.screens.detail.detailScrollDistanceToFit
import com.nuvio.tv.ui.components.LocalKeepShelfFocusInsidePadding
import com.nuvio.tv.ui.components.verticalFocusScrollAnimation
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.components.BIG_PICTURE_GUTTER
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.components.BigPictureCard
import com.nuvio.tv.ui.screens.home.BigPictureMediaArtwork
import com.nuvio.tv.ui.components.TvMediaShelf
import com.nuvio.tv.ui.theme.InterFamily
import com.nuvio.tv.ui.theme.NuvioQualityPolicy
import com.nuvio.tv.ui.theme.responsiveBigPictureScale
import com.nuvio.tv.ui.util.contentTextDirection
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

private val CastPageBackground = Color(0xFF292A2B)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CastDetailScreen(
    viewModel: CastDetailViewModel = hiltViewModel(),
    onBackPress: () -> Unit,
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gallery by viewModel.gallery.collectAsStateWithLifecycle()
    val watchedMovieIds by viewModel.watchedMovieIds.collectAsStateWithLifecycle()
    val watchedSeriesIds by viewModel.watchedSeriesIds.collectAsStateWithLifecycle()
    val posterOptionsState by viewModel.posterOptions.state.collectAsStateWithLifecycle()

    BackHandler(onBack = onBackPress)
    Box(Modifier.fillMaxSize().background(CastPageBackground)) {
        Crossfade(targetState = uiState, label = "Cast detail") { state ->
            when (state) {
                CastDetailUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
                is CastDetailUiState.Error -> CastDetailError(state.message, viewModel::retry)
                is CastDetailUiState.Success -> key(state.personDetail.tmdbId) {
                    CastDetailContent(
                        person = state.personDetail,
                        gallery = gallery,
                        onItemClick = {
                            DetailEntryArtwork.remember(it)
                            onNavigateToDetail(it.id, it.apiType, null)
                        },
                        onItemLongPress = { item, anchor -> viewModel.posterOptions.show(item, null, anchor) },
                        isItemWatched = {
                            if (it.apiType == "movie") it.id in watchedMovieIds else it.id in watchedSeriesIds
                        }
                    )
                }
            }
        }
        PosterOptionsHost(
            state = posterOptionsState,
            controller = viewModel.posterOptions,
            contextual = true,
            onNavigateToDetail = { id, type, addonBaseUrl ->
                onNavigateToDetail(id, type, addonBaseUrl.takeIf { it.isNotBlank() })
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalTvMaterial3Api::class)
@Composable
private fun CastDetailContent(
    person: PersonDetail,
    gallery: List<CastPortrait>,
    onItemClick: (MetaPreview) -> Unit,
    onItemLongPress: (MetaPreview, Rect?) -> Unit,
    isItemWatched: (MetaPreview) -> Boolean
) {
    val shelves = remember(person.tvCredits, person.movieCredits) {
        buildCastCreditShelves(
            movieCredits = person.movieCredits,
            tvCredits = person.tvCredits,
            movieTitle = R.string.type_movies,
            seriesTitle = R.string.type_series,
            upcomingTitle = R.string.cast_detail_upcoming,
            upcomingEmptyMessage = R.string.cast_detail_upcoming_empty
        )
    }
    val pageState = rememberLazyListState()
    val seriesState = rememberLazyListState()
    val movieState = rememberLazyListState()
    val upcomingState = rememberLazyListState()
    fun rowState(shelf: CastCreditShelf) = when (shelf.key) {
        "series" -> seriesState
        "movies" -> movieState
        else -> upcomingState
    }
    val restoreFocus = remember { FocusRequester() }
    val portraitFocus = remember { FocusRequester() }
    val biographyFocus = remember { FocusRequester() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var selectedShelf by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCredit by rememberSaveable { mutableStateOf<String?>(null) }
    var focusTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var openedCredit by rememberSaveable { mutableStateOf(false) }
    var resumeToken by remember { mutableIntStateOf(0) }
    var showBiography by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && openedCredit) resumeToken++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(resumeToken, shelves) {
        if (!openedCredit) {
            portraitFocus.requestFocusAfterFrames()
            return@LaunchedEffect
        }
        if (shelves.isEmpty()) return@LaunchedEffect
        val shelfIndex = shelves.indexOfFirst { it.key == selectedShelf }.coerceAtLeast(0)
        val shelf = shelves[shelfIndex]
        if (shelf.credits.isEmpty()) {
            openedCredit = false
            portraitFocus.requestFocusAfterFrames()
            return@LaunchedEffect
        }
        val creditIndex = shelf.credits.indexOfFirst { it.castCreditKey == selectedCredit }.coerceAtLeast(0)
        val restoredRow = rowState(shelf)
        focusTarget = shelf.key to shelf.credits[creditIndex].castCreditKey
        if (selectedShelf != null && pageState.layoutInfo.visibleItemsInfo.none { it.key == shelf.key }) {
            pageState.scrollToItem(shelfIndex + 1)
        }
        if (selectedCredit != null && restoredRow.layoutInfo.visibleItemsInfo.none { it.index == creditIndex }) {
            restoredRow.scrollToItem(creditIndex)
        }
        restoreFocus.requestFocusAfterFrames()
        focusTarget = null
        openedCredit = false
    }

    val horizontalSpec = LocalBringIntoViewSpec.current
    val pageSpec = remember {
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        object : BringIntoViewSpec {
            override val scrollAnimationSpec = verticalFocusScrollAnimation

            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
                detailScrollDistanceToFit(offset, size, containerSize)
        }
    }
    var headerHeight by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = responsiveBigPictureScale(maxWidth, 1920.dp, minimum = 0.35f)
        val biographyHaze = remember {
            if (NuvioQualityPolicy.supportsBlur(Build.VERSION.SDK_INT)) HazeState() else null
        }
        CompositionLocalProvider(
            LocalBringIntoViewSpec provides pageSpec,
            LocalKeepShelfFocusInsidePadding provides true
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().then(
                    if (showBiography) {
                        (biographyHaze?.let { Modifier.hazeSource(it) } ?: Modifier).clearAndSetSemantics {}
                    } else Modifier
                ),
                state = pageState,
                contentPadding = PaddingValues(bottom = (40 * scale).dp)
            ) {
                item("person") {
                    CastPersonHeader(
                        person, gallery, scale, portraitFocus, biographyFocus, onShowBiography = { showBiography = true },
                        modifier = Modifier.frameActorSection(onHeight = { headerHeight = it })
                    )
                }
                shelves.forEach { shelf ->
                    item(shelf.key) {
                        TvMediaShelf(
                            title = stringResource(shelf.title),
                            scale = scale,
                            state = rowState(shelf),
                            cardWidth = TvMediaRows.dp(TvMediaRows.POSTER_WIDTH, scale),
                            horizontalBringIntoViewSpec = horizontalSpec,
                            modifier = Modifier.frameActorSection { shelfHeight ->
                                val viewport = pageState.layoutInfo.run { viewportEndOffset - viewportStartOffset }
                                if (shelf == shelves.first() && headerHeight + shelfHeight <= viewport) headerHeight else 0
                            }
                        ) {
                            if (shelf.credits.isEmpty()) {
                                item("empty-${shelf.key}") {
                                    Text(
                                        stringResource(shelf.emptyMessage ?: R.string.cast_detail_upcoming_empty),
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontSize = (18 * scale).sp,
                                        modifier = Modifier.padding(top = (6 * scale).dp)
                                    )
                                }
                            } else {
                                itemsIndexed(shelf.credits, key = { _, credit -> credit.castCreditKey }) { index, credit ->
                                    BigPictureCard(
                                        width = TvMediaRows.dp(TvMediaRows.POSTER_WIDTH, scale),
                                        height = TvMediaRows.dp(TvMediaRows.POSTER_HEIGHT, scale),
                                        scale = scale,
                                        modifier = Modifier.mediaShelfFocus(index).then(if (focusTarget == (shelf.key to credit.castCreditKey)) {
                                            Modifier.focusRequester(restoreFocus)
                                        } else {
                                            Modifier
                                        }),
                                        onClick = {
                                            openedCredit = true
                                            onItemClick(credit)
                                        },
                                        onContextMenu = { anchor -> onItemLongPress(credit, anchor) },
                                        onFocused = {
                                            selectedShelf = shelf.key
                                            selectedCredit = credit.castCreditKey
                                        }
                                    ) {
                                        BigPictureMediaArtwork(
                                            artwork = credit.poster,
                                            title = credit.name,
                                            scale = scale,
                                            media = credit,
                                            watchedLabel = if (isItemWatched(credit)) {
                                                stringResource(R.string.big_picture_watched)
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showBiography) {
            person.biography?.takeIf { it.isNotBlank() }?.let { biography ->
                CompositionLocalProvider(LocalBigPictureDetailLayout provides BigPictureDetailLayout(scale)) {
                    DetailDescriptionOverlay(
                        key = "person:${person.tmdbId}",
                        title = person.name,
                        overview = biography,
                        haze = biographyHaze,
                        onDismiss = {
                            showBiography = false
                            scope.launch { biographyFocus.requestFocusAfterFrames() }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.frameActorSection(
    onHeight: (Int) -> Unit = {},
    leadingSpace: (Int) -> Int = { 0 }
): Modifier {
    val height = remember { mutableIntStateOf(0) }
    val currentLeadingSpace = androidx.compose.runtime.rememberUpdatedState(leadingSpace)
    val responder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect {
                if (height.intValue == 0) return localRect
                return Rect(localRect.left, -currentLeadingSpace.value(height.intValue).toFloat(),
                    localRect.right, height.intValue.toFloat())
            }

            override suspend fun bringChildIntoView(localRect: () -> Rect?) = Unit
        }
    }
    return onSizeChanged {
        height.intValue = it.height
        onHeight(it.height)
    }.bringIntoViewResponder(responder)
}

private val MetaPreview.castCreditKey: String
    get() = "$apiType:$id"

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CastPersonHeader(
    person: PersonDetail,
    gallery: List<CastPortrait>,
    scale: Float,
    portraitFocus: FocusRequester,
    biographyFocus: FocusRequester,
    onShowBiography: () -> Unit,
    modifier: Modifier = Modifier
) {
    val biography = person.biography?.takeIf { it.isNotBlank() }
    val initialPortrait = CastPortrait(person.name, person.profilePhoto)
    val portraits = gallery.ifEmpty { listOf(initialPortrait) }
    var selected by remember(person.tmdbId) { mutableStateOf(initialPortrait) }
    var synopsisFocused by remember { mutableStateOf(false) }
    val synopsisShape = RoundedCornerShape((18 * scale).dp)
    Row(
        modifier.fillMaxWidth().padding(horizontal = (BIG_PICTURE_GUTTER * scale).dp)
            .padding(top = (112 * scale).dp, bottom = (26 * scale).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((34 * scale).dp)
    ) {
        Column(
            modifier = Modifier.width((460 * scale).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((12 * scale).dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy((12 * scale).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                portraits.forEach { portrait ->
                    key(portrait.imageUrl, portrait.label) {
                        val isActor = portrait == initialPortrait
                        BigPictureCard(
                            width = ((if (isActor) 180 else 124) * scale).dp,
                            height = ((if (isActor) 244 else 170) * scale).dp,
                            scale = scale,
                            modifier = if (isActor) Modifier.focusRequester(portraitFocus) else Modifier,
                            focusedScale = 1.08f,
                            onClick = { selected = portrait },
                            onFocused = { selected = portrait }
                        ) {
                            Box(Modifier.fillMaxSize().background(Color(0xFF39393E)), contentAlignment = Alignment.Center) {
                                Text(portrait.label.take(1).uppercase(), color = Color.White, fontSize = (32 * scale).sp)
                                AsyncImage(
                                    model = portrait.imageUrl, contentDescription = portrait.label,
                                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height((28 * scale).dp), contentAlignment = Alignment.Center) {
                if (selected.label != person.name) {
                    Text(selected.label, color = Color.White, style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((16 * scale).dp)) {
            Text(
                person.name,
                modifier = Modifier.semantics { heading() },
                color = Color.White,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = InterFamily, fontSize = (48 * scale).sp, lineHeight = (54 * scale).sp,
                    fontWeight = FontWeight.SemiBold, textDirection = person.name.contentTextDirection()
                ),
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (biography != null) {
                CompositionLocalProvider(LocalBigPictureDetailLayout provides BigPictureDetailLayout(scale)) {
                    DetailHeroSynopsis(
                        description = biography,
                        focused = synopsisFocused,
                        modifier = Modifier.focusRequester(biographyFocus)
                            .onFocusChanged { synopsisFocused = it.isFocused }
                            .clip(synopsisShape)
                            .background(if (synopsisFocused) Color.White else Color.Transparent)
                            .clickable(onClick = onShowBiography)
                            .padding(horizontal = (12 * scale).dp, vertical = (8 * scale).dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CastDetailError(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.cast_detail_error), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))
            Button(onClick = onRetry) {
                Text(stringResource(R.string.cast_detail_retry))
            }
        }
    }
}
