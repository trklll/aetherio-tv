package com.nuvio.tv.ui.screens.cast

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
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
import com.nuvio.tv.ui.screens.detail.DetailSynopsisDialog
import com.nuvio.tv.ui.screens.detail.detailScrollDistanceToFit
import com.nuvio.tv.ui.components.LocalKeepShelfFocusInsidePadding
import com.nuvio.tv.ui.components.verticalFocusScrollAnimation
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.screens.home.BIG_PICTURE_GUTTER
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.screens.home.BigPictureCard
import com.nuvio.tv.ui.screens.home.BigPictureMediaArtwork
import com.nuvio.tv.ui.screens.home.BigPictureShelf
import com.nuvio.tv.ui.theme.InterFamily
import com.nuvio.tv.ui.theme.responsiveBigPictureScale
import com.nuvio.tv.ui.util.contentTextDirection

private val CastPageBackground = Color(0xFF292A2B)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CastDetailScreen(
    viewModel: CastDetailViewModel = hiltViewModel(),
    onBackPress: () -> Unit,
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val watchedMovieIds by viewModel.watchedMovieIds.collectAsStateWithLifecycle()
    val watchedSeriesIds by viewModel.watchedSeriesIds.collectAsStateWithLifecycle()
    val posterOptionsState by viewModel.posterOptions.state.collectAsStateWithLifecycle()

    BackHandler(onBack = onBackPress)
    Box(Modifier.fillMaxSize().background(CastPageBackground)) {
        Crossfade(targetState = uiState, label = "Cast detail") { state ->
            when (state) {
                CastDetailUiState.Loading -> LoadingIndicator()
                is CastDetailUiState.Error -> CastDetailError(state.message, viewModel::retry)
                is CastDetailUiState.Success -> key(state.personDetail.tmdbId) {
                    CastDetailContent(
                        person = state.personDetail,
                        onItemClick = { onNavigateToDetail(it.id, it.apiType, null) },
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

private data class CastCreditShelf(val key: String, val title: Int, val credits: List<MetaPreview>)

@OptIn(ExperimentalFoundationApi::class, ExperimentalTvMaterial3Api::class)
@Composable
private fun CastDetailContent(
    person: PersonDetail,
    onItemClick: (MetaPreview) -> Unit,
    onItemLongPress: (MetaPreview, Rect?) -> Unit,
    isItemWatched: (MetaPreview) -> Boolean
) {
    val shelves = remember(person.tvCredits, person.movieCredits) {
        listOf(
            CastCreditShelf("series", R.string.type_series, person.tvCredits.forCastShelf()),
            CastCreditShelf("movies", R.string.type_movies, person.movieCredits.forCastShelf()),
            CastCreditShelf(
                "family",
                R.string.cast_detail_family,
                (person.tvCredits + person.movieCredits).filter { "Family" in it.genres }.forCastShelf()
            )
        ).filter { it.credits.isNotEmpty() }
    }
    val pageState = rememberLazyListState()
    val seriesState = rememberLazyListState()
    val movieState = rememberLazyListState()
    val familyState = rememberLazyListState()
    fun rowState(shelf: CastCreditShelf) = when (shelf.key) {
        "series" -> seriesState
        "movies" -> movieState
        else -> familyState
    }
    val restoreFocus = remember { FocusRequester() }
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
        if (shelves.isEmpty()) return@LaunchedEffect
        val shelfIndex = shelves.indexOfFirst { it.key == selectedShelf }.coerceAtLeast(0)
        val shelf = shelves[shelfIndex]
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
        CompositionLocalProvider(
            LocalBringIntoViewSpec provides pageSpec,
            LocalKeepShelfFocusInsidePadding provides true
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = pageState,
                contentPadding = PaddingValues(bottom = (40 * scale).dp)
            ) {
                item("person") {
                    CastPersonHeader(
                        person, scale, onShowBiography = { showBiography = true },
                        modifier = Modifier.frameActorSection(onHeight = { headerHeight = it })
                    )
                }
                shelves.forEach { shelf ->
                    item(shelf.key) {
                        BigPictureShelf(
                            title = stringResource(shelf.title),
                            scale = scale,
                            state = rowState(shelf),
                            horizontalBringIntoViewSpec = horizontalSpec,
                            modifier = Modifier.frameActorSection { shelfHeight ->
                                val viewport = pageState.layoutInfo.run { viewportEndOffset - viewportStartOffset }
                                if (shelf == shelves.first() && headerHeight + shelfHeight <= viewport) headerHeight else 0
                            }
                        ) {
                            items(shelf.credits, key = { it.castCreditKey }) { credit ->
                                BigPictureCard(
                                    width = TvMediaRows.dp(TvMediaRows.POSTER_WIDTH, scale),
                                    height = TvMediaRows.dp(TvMediaRows.POSTER_HEIGHT, scale),
                                    scale = scale,
                                    modifier = if (focusTarget == (shelf.key to credit.castCreditKey)) {
                                        Modifier.focusRequester(restoreFocus)
                                    } else {
                                        Modifier
                                    },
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
            DetailSynopsisDialog(biography, onDismiss = { showBiography = false })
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

private fun List<MetaPreview>.forCastShelf(): List<MetaPreview> =
    distinctBy { it.castCreditKey }.sortedByDescending { it.releaseInfo?.trim()?.take(4)?.toIntOrNull() ?: 0 }

private val MetaPreview.castCreditKey: String
    get() = "$apiType:$id"

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CastPersonHeader(person: PersonDetail, scale: Float, onShowBiography: () -> Unit, modifier: Modifier = Modifier) {
    val biography = person.biography?.takeIf { it.isNotBlank() }
    var portraitFocused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = (BIG_PICTURE_GUTTER * scale).dp)
            .padding(top = (120 * scale).dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.widthIn(max = (1144 * scale).dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((48 * scale).dp)
        ) {
            Box(
                modifier = Modifier
                    .size((250 * scale).dp)
                    .shadow((14 * scale).dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xFF38393B))
                    .then(
                        if (biography != null) {
                            Modifier
                                .onFocusChanged { portraitFocused = it.isFocused }
                                .clickable(onClick = onShowBiography)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = person.name.firstOrNull()?.uppercase() ?: "?",
                    color = Color.White,
                    fontFamily = InterFamily,
                    fontSize = (68 * scale).sp
                )
                AsyncImage(
                    model = person.profilePhoto,
                    contentDescription = person.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (portraitFocused) {
                    Box(Modifier.fillMaxSize().border((2 * scale).dp, Color.White, CircleShape))
                }
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((30 * scale).dp)) {
                Text(
                    text = person.name,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = InterFamily,
                        fontSize = (56 * scale).sp,
                        lineHeight = (65 * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        textDirection = person.name.contentTextDirection()
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                if (biography != null) {
                    Text(
                        text = biography,
                        color = Color.White.copy(alpha = 0.94f),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = InterFamily,
                            fontSize = (23 * scale).sp,
                            lineHeight = (30 * scale).sp,
                            textDirection = biography.contentTextDirection()
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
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
