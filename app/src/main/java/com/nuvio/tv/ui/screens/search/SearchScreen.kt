package com.nuvio.tv.ui.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.R
import com.nuvio.tv.core.tmdb.normalizeSearchTitle
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PLACEHOLDER_IMAGE_URL
import com.nuvio.tv.ui.components.BigPictureKeyboard
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.components.BigPictureKeyboardMode
import com.nuvio.tv.ui.components.bigPictureKeyboardRows
import com.nuvio.tv.ui.components.isBigPictureKeyboardCharacter
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.cardDepthVisual
import com.nuvio.tv.ui.screens.home.HeroBackdropState
import com.nuvio.tv.ui.theme.InterFamily
import com.nuvio.tv.ui.util.localizedGenreLabel
import kotlinx.coroutines.delay

private val searchKeyboardControls = listOf("abc", "123", "space", "delete", "clear")

private enum class SearchTab(val label: Int) {
    Top(R.string.bp_search_top),
    Movies(R.string.bp_search_movies),
    Series(R.string.bp_search_series),
    Cast(R.string.bp_search_cast)
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = hiltViewModel(),
    peopleViewModel: BigPicturePeopleViewModel = hiltViewModel(),
    onNavigateToDetail: (String, String, String) -> Unit,
    onNavigateToPerson: (Int, String, Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val query = state.query.trim()
    val isCurrent = state.submittedQuery == query
    val titles = remember(state.catalogRows, query, isCurrent) {
        if (!isCurrent) emptyList() else bigPictureTitles(state, query)
    }
    val castSources = remember(titles, query) {
        if (titles.firstOrNull()?.let { bigPictureMatch(it.name, normalizeSearchTitle(query)) >= 3 } == true) {
            titles.take(3)
        } else {
            emptyList()
        }
    }
    val castSourceIds = castSources.map { it.apiType to it.id }
    var people by remember(query, castSourceIds) { mutableStateOf(PeopleResults()) }
    var peopleLoading by remember(query, castSourceIds) {
        mutableStateOf(query.length >= MIN_SEARCH_QUERY_LENGTH)
    }
    LaunchedEffect(query, castSourceIds) {
        if (query.length >= MIN_SEARCH_QUERY_LENGTH) {
            if (castSources.isEmpty()) delay(350)
            people = if (castSources.isEmpty()) {
                peopleViewModel.byName(query)
            } else {
                peopleViewModel.byCredits(castSources)
            }
            peopleLoading = false
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF2B2C2D))) {
            // Search dimensions are measured in a 1920 × 1080 viewport, including the numeric page.
            val scale = minOf(maxWidth / 1920.dp, maxHeight / 1080.dp)
            val parentScrollSpec = LocalBringIntoViewSpec.current
            val searchScrollSpec = remember(parentScrollSpec) {
                object : BringIntoViewSpec by parentScrollSpec {
                    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                        // Keep a visible card in place instead of moving it to the global viewport pivot.
                        val end = offset + size
                        return when {
                            offset >= 0f && end <= containerSize -> 0f
                            offset <= 0f && end >= containerSize -> 0f
                            offset < 0f -> offset
                            else -> end - containerSize
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalBringIntoViewSpec provides searchScrollSpec) {
                SearchLayout(
                    rawQuery = state.query,
                    titles = titles,
                    recentTitles = state.recentTitles,
                    recentQueries = state.recentSearches,
                    loading = query.isNotEmpty() && (!isCurrent || state.isSearching),
                    failed = isCurrent && state.error != null,
                    people = people,
                    peopleLoading = peopleLoading,
                    fromCredits = castSources.isNotEmpty(),
                    scale = scale,
                    viewportWidth = maxWidth,
                    onQueryChange = viewModel::updateBigPictureQuery,
                    onTitleFocused = { viewModel.prefetchMetaOnFocus(it.id, it.apiType) },
                    onOpen = { item ->
                        viewModel.onEvent(SearchEvent.RememberSearchFromTextInput)
                        viewModel.rememberBigPictureTitle(item)
                        HeroBackdropState.update(viewModel.getCachedBackdrop(item.id, item.apiType) ?: item.backdropUrl)
                        onNavigateToDetail(item.id, item.apiType, item.sourceAddonBaseUrl.orEmpty())
                    },
                    onPerson = { onNavigateToPerson(it.id, it.name, it.preferCrew) }
                )
            }
        }
    }
}

@Composable
private fun SearchLayout(
    rawQuery: String,
    titles: List<MetaPreview>,
    recentTitles: List<MetaPreview>,
    recentQueries: List<String>,
    loading: Boolean,
    failed: Boolean,
    people: PeopleResults,
    peopleLoading: Boolean,
    fromCredits: Boolean,
    scale: Float,
    viewportWidth: Dp,
    onQueryChange: (String) -> Unit,
    onTitleFocused: (MetaPreview) -> Unit,
    onOpen: (MetaPreview) -> Unit,
    onPerson: (SearchPerson) -> Unit
) {
    val query = rawQuery.trim()
    var tab by rememberSaveable { mutableStateOf(SearchTab.Top) }
    var keyboardVisible by rememberSaveable { mutableStateOf(true) }
    var keyboardMode by rememberSaveable { mutableStateOf(BigPictureKeyboardMode.Lowercase) }
    var lastKey by rememberSaveable { mutableStateOf("a") }
    var openedResult by rememberSaveable { mutableStateOf<String?>(null) }
    var resultAnchor by remember { mutableStateOf(openedResult) }
    var pendingFocus by remember { mutableStateOf<String?>(null) }
    var pendingSuggestion by remember { mutableStateOf<String?>(null) }
    var pendingTabFocus by remember { mutableStateOf(false) }
    val tabFocus = remember { SearchTab.entries.associateWith { FocusRequester() } }
    val keyboardFocus = remember {
        (bigPictureKeyboardRows(BigPictureKeyboardMode.Lowercase) + bigPictureKeyboardRows(BigPictureKeyboardMode.Numeric))
            .flatMap { row -> row.map(Char::toString) }
            .plus(searchKeyboardControls)
            .associateWith { FocusRequester() }
    }
    val recentFocus = remember { FocusRequester() }
    val resultFocus = remember { FocusRequester() }
    val restoreFocus = remember { FocusRequester() }
    val suggestionFocus = remember { FocusRequester() }
    val contentFocus = LocalContentFocusRequester.current
    val contentScroll = rememberLazyListState()
    val returnKey = validSearchKeyboardKey(keyboardMode, lastKey)
    val suggestions = remember(titles, query) { bigPictureSuggestions(query, titles) }
    val recentCards = remember(recentTitles, recentQueries) {
        val titleNames = recentTitles.mapTo(mutableSetOf()) { normalizeSearchTitle(it.name) }
        (recentTitles.map { ResultCard(title = it) } +
            recentQueries.filterNot { normalizeSearchTitle(it) in titleNames }.map { ResultCard(query = it) }).take(8)
    }
    val panelTitles = remember(tab, titles) {
        when (tab) {
            SearchTab.Movies -> titles.filter { it.apiType == "movie" || it.apiType == "anime" }
            SearchTab.Series -> titles.filter(MetaPreview::isSearchSeries)
            SearchTab.Top -> titles
            SearchTab.Cast -> emptyList()
        }
    }
    val panelPeople = when (tab) {
        SearchTab.Top -> listOfNotNull(people.topMatch)
        SearchTab.Cast -> people.people
        else -> emptyList()
    }
    val hasResults = panelTitles.isNotEmpty() || panelPeople.isNotEmpty()
    val keyboardWidth = 512.dp * scale
    val keyboardSpace = animateDpAsState(
        if (keyboardVisible) keyboardWidth else 0.dp,
        tween(360, easing = CubicBezierEasing(0.20f, 0.48f, 0.34f, 1f)),
        label = "Search keyboard width"
    )
    val keyboardOnScreen by remember { derivedStateOf { keyboardSpace.value > 0.dp } }
    // Reserve the two screen margins and the two gaps between the three columns.
    val wideCardWidth = {
        ((viewportWidth - keyboardSpace.value - 240.dp * scale) / 3).coerceIn(0.dp, 560.dp * scale)
    }
    val resultCards = remember(panelPeople, panelTitles) {
        panelPeople.map { ResultCard(person = it) } + panelTitles.map { ResultCard(title = it) }
    }

    fun showKeyboard(keyId: String = returnKey) {
        keyboardVisible = true
        pendingFocus = keyId
    }

    BackHandler(enabled = !keyboardVisible && query.isNotEmpty()) { showKeyboard() }

    fun focusCurrentTab() {
        pendingTabFocus = !tabFocus.getValue(tab).requestFocusSafely()
    }

    fun editQuery(value: String) {
        if (!keyboardVisible) {
            if (value.isBlank()) showKeyboard() else focusCurrentTab()
        }
        onQueryChange(value)
    }

    fun addSpace() {
        if (rawQuery.isNotEmpty() && !rawQuery.endsWith(' ')) editQuery("$rawQuery ")
    }

    fun changeTab(delta: Int) {
        tab = SearchTab.entries[(tab.ordinal + delta + SearchTab.entries.size) % SearchTab.entries.size]
        focusCurrentTab()
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        if (resultAnchor == null) {
            if (keyboardVisible) keyboardFocus.getValue(returnKey).requestFocusSafely()
            else if (query.isNotEmpty()) tabFocus.getValue(tab).requestFocusSafely()
        } else if (query.isNotEmpty()) {
            tabFocus.getValue(tab).requestFocusSafely()
        }
    }
    LaunchedEffect(keyboardVisible) {
        if (keyboardVisible && resultAnchor == null) contentScroll.scrollToItem(0)
    }
    LaunchedEffect(query, tab, pendingTabFocus) {
        if (resultAnchor == null && pendingSuggestion == null) contentScroll.scrollToItem(0)
        if (pendingTabFocus) {
            withFrameNanos { }
            tabFocus.getValue(tab).requestFocusSafely()
            pendingTabFocus = false
        }
    }
    LaunchedEffect(pendingFocus, keyboardMode) {
        val target = pendingFocus ?: return@LaunchedEffect
        withFrameNanos { }
        keyboardFocus.getValue(validSearchKeyboardKey(keyboardMode, target)).requestFocusSafely()
        pendingFocus = null
    }
    LaunchedEffect(resultAnchor, panelTitles, panelPeople, recentCards, loading, peopleLoading) {
        val anchor = resultAnchor ?: return@LaunchedEffect
        if (query.isNotEmpty()) {
            val index = resultCards.indexOfFirst { it.id == anchor }
            val row = when {
                tab == SearchTab.Top || tab == SearchTab.Cast -> index.takeIf { it >= 0 }?.let { 1 + it / 3 }
                panelTitles.any { it.searchKey() == anchor } -> 1
                else -> null
            }
            if (row != null && contentScroll.layoutInfo.visibleItemsInfo.none { it.index == row }) {
                contentScroll.scrollToItem(row)
            }
        }
        repeat(2) { withFrameNanos { } }
        if (restoreFocus.requestFocusSafely() || (!loading && !peopleLoading)) {
            resultAnchor = null
            openedResult = null
        }
    }
    LaunchedEffect(pendingSuggestion, query, hasResults, loading, peopleLoading) {
        if (pendingSuggestion != query) return@LaunchedEffect
        if (hasResults) {
            withFrameNanos { }
            resultFocus.requestFocusSafely()
            pendingSuggestion = null
        } else if (!loading && !peopleLoading) {
            pendingSuggestion = null
        }
    }

    Column(
        Modifier.fillMaxSize()
            .padding(start = 80.dp * scale, top = 144.dp * scale)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) {
                    return@onPreviewKeyEvent false
                }
                when (event.key) {
                    Key.ButtonL1, Key.PageUp -> if (query.isNotEmpty()) { changeTab(-1); true } else false
                    Key.ButtonR1, Key.PageDown -> if (query.isNotEmpty()) { changeTab(1); true } else false
                    Key.ButtonY -> {
                        keyboardMode = if (keyboardMode == BigPictureKeyboardMode.Numeric) {
                            BigPictureKeyboardMode.Lowercase
                        } else {
                            BigPictureKeyboardMode.Numeric
                        }
                        showKeyboard(if (keyboardMode == BigPictureKeyboardMode.Numeric) "1" else "a")
                        true
                    }
                    Key.Backspace, Key.ButtonX -> {
                        if (rawQuery.isNotEmpty()) editQuery(rawQuery.dropLast(1))
                        true
                    }
                    Key.Spacebar -> { addSpace(); true }
                    else -> {
                        val character = event.utf16CodePoint.toChar()
                        if (!isBigPictureKeyboardCharacter(character)) return@onPreviewKeyEvent false
                        editQuery(rawQuery + character)
                        true
                    }
                }
            }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(end = 80.dp * scale, bottom = 44.dp * scale)
                .height(77.dp * scale),
            horizontalArrangement = Arrangement.spacedBy(26.dp * scale),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val color = Color.White.copy(alpha = if (query.isEmpty()) 0.38f else 0.65f)
            Icon(Icons.Default.Search, null, Modifier.size(68.dp * scale), tint = color)
            SearchText(
                query.ifEmpty { stringResource(R.string.bp_search_hint) }, 56, scale,
                modifier = Modifier.weight(1f), color = color,
                weight = FontWeight.Bold, tracking = -0.015f, lineHeight = 1.1f
            )
        }
        Row(Modifier.fillMaxWidth().weight(1f)) {
            Box(
                Modifier.clipToBounds().layout { measurable, constraints ->
                    // Keep the keys measured at their normal size while the side panel moves.
                    val keyboard = measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
                    layout(keyboardSpace.value.roundToPx(), keyboard.height) {
                        keyboard.placeRelative(0, 0)
                    }
                }
            ) {
                if (keyboardVisible || keyboardOnScreen) {
                    BigPictureKeyboard(
                        mode = keyboardMode,
                        scale = scale,
                        enabled = keyboardVisible,
                        modifier = Modifier.graphicsLayer {
                            alpha = (keyboardSpace.value / keyboardWidth).coerceIn(0f, 1f)
                            translationX = -26.dp.toPx() * scale * (1f - alpha)
                        },
                        focusFor = { id ->
                            val requester = Modifier.focusRequester(keyboardFocus.getValue(id))
                            if (keyboardVisible && id == returnKey) Modifier.focusRequester(contentFocus).then(requester)
                            else requester
                        },
                        onFocus = { lastKey = it },
                        onRightEdge = {
                            if (query.isEmpty()) recentFocus.requestFocusSafely()
                            else if (suggestions.isNotEmpty() && suggestionFocus.requestFocusSafely()) true
                            else if (hasResults && resultFocus.requestFocusSafely()) {
                                keyboardVisible = false
                                true
                            } else tabFocus.getValue(tab).requestFocusSafely()
                        },
                        onModeChange = { mode ->
                            if (mode != keyboardMode) {
                                keyboardMode = mode
                                pendingFocus = mode.label
                            }
                        },
                        onCharacter = { if (it == ' ') addSpace() else editQuery(rawQuery + it) },
                        onDelete = { editQuery(rawQuery.dropLast(1)) },
                        onClear = { editQuery("") }
                    )
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                state = contentScroll,
                contentPadding = PaddingValues(bottom = 72.dp * scale)
            ) {
                if (query.isEmpty()) {
                    if (recentCards.isNotEmpty()) {
                        item(key = "recent") {
                            RecentSearches(
                                cards = recentCards,
                                scale = scale,
                                cardWidth = wideCardWidth,
                                first = recentFocus,
                                restoreId = resultAnchor,
                                restoreFocus = restoreFocus,
                                onReturn = { showKeyboard() },
                                onFocus = { keyboardVisible = false },
                                onOpen = { card ->
                                    if (card.title != null) {
                                        openedResult = card.id
                                        onOpen(card.title)
                                    } else {
                                        editQuery(requireNotNull(card.query))
                                        showKeyboard()
                                    }
                                }
                            )
                        }
                    }
                } else {
                    item(key = "search_header") {
                        if (suggestions.isNotEmpty()) {
                            Suggestions(
                                suggestions, query, scale, suggestionFocus,
                                onReturn = { showKeyboard() },
                                onFocus = { keyboardVisible = false },
                                onDown = { tabFocus.getValue(tab).requestFocusSafely() }
                            ) {
                                tabFocus.getValue(tab).requestFocusSafely()
                                keyboardVisible = false
                                pendingSuggestion = it.trim()
                                onQueryChange(it)
                            }
                            Spacer(Modifier.height(44.dp * scale))
                        }
                        SearchTabs(
                            tab, tabFocus, scale,
                            fallback = if (!keyboardVisible) contentFocus else null,
                            onSelect = { tab = it },
                            onLeft = {
                                showKeyboard()
                                true
                            },
                            onDown = {
                                if (hasResults && resultFocus.requestFocusSafely()) {
                                    keyboardVisible = false
                                    true
                                } else false
                            },
                            onUp = {
                                if (suggestions.isNotEmpty() && suggestionFocus.requestFocusSafely()) true
                                else { showKeyboard(); true }
                            }
                        )
                    }
                    when {
                        (loading && titles.isEmpty() && !hasResults) ||
                            (tab == SearchTab.Cast && peopleLoading) -> items(2) {
                            SearchGridRow(3, scale) { SearchSkeletonCard(scale, wideCardWidth) }
                        }
                        failed && titles.isEmpty() && !hasResults && !peopleLoading ->
                            item { SearchStatus(stringResource(R.string.bp_search_error), scale) }
                        !hasResults -> item {
                            val message = when (tab) {
                                SearchTab.Top -> stringResource(R.string.bp_search_empty, query)
                                SearchTab.Movies -> stringResource(R.string.bp_search_empty_movies, query)
                                SearchTab.Series -> stringResource(R.string.bp_search_empty_series, query)
                                SearchTab.Cast -> stringResource(
                                    if (fromCredits) R.string.bp_search_no_credits else R.string.bp_search_no_people
                                )
                            }
                            SearchStatus(message, scale)
                        }
                        tab == SearchTab.Movies || tab == SearchTab.Series -> {
                            item(key = tab) {
                                SearchPosters(
                                    titles = panelTitles,
                                    scale = scale,
                                    focusFor = { index, id ->
                                        resultModifier(index, id, resultAnchor, resultFocus, restoreFocus) { showKeyboard() }
                                    },
                                    restoreId = resultAnchor,
                                    onFocus = {
                                        keyboardVisible = false
                                        onTitleFocused(it)
                                    },
                                    onOpen = {
                                        openedResult = it.searchKey()
                                        onOpen(it)
                                    }
                                )
                            }
                        }
                        else -> {
                            items((resultCards.size + 2) / 3) { row ->
                                val first = row * 3
                                SearchGridRow(minOf(3, resultCards.size - first), scale) { column ->
                                    val index = first + column
                                    val card = resultCards[index]
                                    key(card.id) {
                                        SearchWideCard(
                                            card, scale, wideCardWidth,
                                            resultModifier(index, card.id, resultAnchor, resultFocus, restoreFocus,
                                                allowReturn = index % 3 == 0, onReturn = { showKeyboard() }),
                                            onFocus = {
                                                keyboardVisible = false
                                                card.title?.let(onTitleFocused)
                                            },
                                            onOpen = {
                                                openedResult = card.id
                                                card.title?.let(onOpen)
                                                card.person?.let(onPerson)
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
    }
}

private fun validSearchKeyboardKey(mode: BigPictureKeyboardMode, id: String): String {
    val rows = bigPictureKeyboardRows(mode)
    return when {
        id in searchKeyboardControls -> id
        id.length == 1 && rows.any { id.single() in it } -> id
        else -> rows.first().first().toString()
    }
}

private fun FocusRequester.requestFocusSafely(): Boolean = runCatching { requestFocus() }.getOrDefault(false)

private fun resultModifier(
    index: Int,
    id: String,
    restoreId: String?,
    first: FocusRequester,
    restore: FocusRequester,
    allowReturn: Boolean = index == 0,
    onReturn: () -> Unit
): Modifier {
    var modifier: Modifier = Modifier
    if (id == restoreId) modifier = modifier.focusRequester(restore)
    if (index == 0) modifier = modifier.focusRequester(first)
    return modifier.onPreviewKeyEvent {
        if (!allowReturn || it.type != KeyEventType.KeyDown || it.key != Key.DirectionLeft) {
            return@onPreviewKeyEvent false
        }
        onReturn()
        true
    }
}

@Composable
private fun SearchTabs(
    tab: SearchTab,
    requesters: Map<SearchTab, FocusRequester>,
    scale: Float,
    fallback: FocusRequester?,
    onSelect: (SearchTab) -> Unit,
    onLeft: () -> Boolean,
    onDown: () -> Boolean,
    onUp: () -> Boolean
) {
    Row(
        Modifier.fillMaxWidth().padding(end = 80.dp * scale, bottom = 52.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(32.dp * scale)
    ) {
        val rule = Modifier.height(1.dp * scale).background(Color.White.copy(alpha = 0.35f))
        Spacer(Modifier.weight(1f).then(rule))
        Row(
            Modifier.border(1.dp * scale, Color.White.copy(alpha = 0.08f), CircleShape)
                .padding(8.dp * scale),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp * scale)
        ) {
            SearchTab.entries.forEach { item ->
                val active = tab == item
                val fallbackModifier = if (active && fallback != null) Modifier.focusRequester(fallback) else Modifier
                SearchButton(
                    fallbackModifier.focusRequester(requesters.getValue(item))
                        .semantics { selected = active }
                        .onPreviewKeyEvent {
                            it.type == KeyEventType.KeyDown && when (it.key) {
                                Key.DirectionLeft -> item == SearchTab.Top && onLeft()
                                Key.DirectionUp -> onUp()
                                Key.DirectionDown -> onDown()
                                else -> false
                            }
                        },
                    scale, 999, if (active) 0.15f else 0f, 1f,
                    onClick = { onSelect(item) }
                ) { focused ->
                    SearchText(
                        stringResource(item.label), 27, scale,
                        Modifier.padding(horizontal = 28.dp * scale, vertical = 13.dp * scale),
                        color = if (focused) Color(0xFF181818) else Color.White,
                        weight = FontWeight.SemiBold, lineHeight = 1.35f
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f).then(rule))
    }
}

@Composable
private fun RecentSearches(
    cards: List<ResultCard>,
    scale: Float,
    cardWidth: () -> Dp,
    first: FocusRequester,
    restoreId: String?,
    restoreFocus: FocusRequester,
    onReturn: () -> Unit,
    onFocus: () -> Unit,
    onOpen: (ResultCard) -> Unit
) {
    val list = rememberLazyListState()
    LaunchedEffect(restoreId) {
        val index = cards.indexOfFirst { it.id == restoreId }
        if (index >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == index }) list.scrollToItem(index)
    }
    Spacer(Modifier.padding(end = 80.dp * scale).fillMaxWidth().height(1.dp * scale)
        .background(Color.White.copy(alpha = 0.35f)))
    SearchText(
        stringResource(R.string.search_recent_title), 30, scale,
        Modifier.padding(top = 25.dp * scale, bottom = 10.dp * scale),
        weight = FontWeight.Bold, color = Color.White.copy(alpha = 0.58f)
    )
    NuvioLazyRow(
        modifier = Modifier.padding(end = 48.dp * scale),
        state = list,
        contentPadding = PaddingValues(end = 32.dp * scale, top = 4.dp * scale, bottom = 22.dp * scale),
        horizontalArrangement = Arrangement.spacedBy(40.dp * scale)
    ) {
        itemsIndexed(cards, key = { _, card -> card.id }) { index, card ->
            SearchWideCard(
                card, scale, cardWidth,
                modifier = resultModifier(index, card.id, restoreId, first, restoreFocus, onReturn = onReturn),
                onFocus = onFocus,
                onOpen = { onOpen(card) }
            )
        }
    }
}

@Composable
private fun Suggestions(
    suggestions: List<String>,
    query: String,
    scale: Float,
    first: FocusRequester,
    onReturn: () -> Unit,
    onFocus: () -> Unit,
    onDown: () -> Boolean,
    onSelect: (String) -> Unit
) {
    NuvioLazyRow(
        Modifier.fillMaxWidth().padding(end = 64.dp * scale),
        contentPadding = PaddingValues(end = 80.dp * scale),
        horizontalArrangement = Arrangement.spacedBy(20.dp * scale)
    ) {
        itemsIndexed(suggestions, key = { _, suggestion -> suggestion }) { index, suggestion ->
            SearchButton(
                resultModifier(index, suggestion, null, first, first, onReturn = onReturn)
                    .height(66.dp * scale)
                    .onPreviewKeyEvent {
                        it.type == KeyEventType.KeyDown && it.key == Key.DirectionDown && onDown()
                    },
                scale, 999, 0.10f, 1f, onFocus = onFocus, onClick = { onSelect(suggestion) }
            ) { focused ->
                val foreground = if (focused) Color(0xFF1A1A1A) else Color.White
                val match = suggestion.indexOf(query, ignoreCase = true)
                val label = buildAnnotatedString {
                    if (match < 0 || query.isEmpty()) append(suggestion)
                    else {
                        append(suggestion.substring(0, match))
                        withStyle(SpanStyle(color = foreground, fontWeight = FontWeight.SemiBold)) {
                            append(suggestion.substring(match, match + query.length))
                        }
                        append(suggestion.substring(match + query.length))
                    }
                }
                Row(
                    Modifier.widthIn(max = 500.dp * scale).padding(horizontal = 20.dp * scale),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, Modifier.size(34.dp * scale), tint = foreground)
                    Spacer(Modifier.width(12.dp * scale))
                    Text(
                        label, color = foreground.copy(alpha = if (focused) 1f else 0.60f),
                        fontFamily = InterFamily, fontSize = (34 * scale).sp,
                        fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchPosters(
    titles: List<MetaPreview>,
    scale: Float,
    focusFor: (Int, String) -> Modifier,
    restoreId: String?,
    onFocus: (MetaPreview) -> Unit,
    onOpen: (MetaPreview) -> Unit
) {
    val list = rememberLazyListState()
    LaunchedEffect(restoreId) {
        val index = titles.indexOfFirst { it.searchKey() == restoreId }
        if (index >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == index }) list.scrollToItem(index)
    }
    NuvioLazyRow(
        state = list,
        contentPadding = PaddingValues(
            end = 80.dp * scale, top = 22.dp * scale, bottom = 24.dp * scale
        ),
        horizontalArrangement = Arrangement.spacedBy(TvMediaRows.CARD_GAP.dp * scale)
    ) {
        itemsIndexed(titles, key = { _, item -> item.searchKey() }) { index, item ->
            SearchButton(
                focusFor(index, item.searchKey()).size(
                    TvMediaRows.POSTER_WIDTH.dp * scale, TvMediaRows.POSTER_HEIGHT.dp * scale
                )
                    .semantics { contentDescription = item.name },
                scale, 22, 0f, 0f, TvMediaRows.POSTER_FOCUS_SCALE, onFocus = { onFocus(item) }, onClick = { onOpen(item) },
                surface = Color(0xFF1C1C1E), mediaDepth = true
            ) {
                val image = item.searchArtwork()
                if (image != null) {
                    AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    SearchText(item.name, 14, scale, Modifier.padding(18.dp * scale), lines = 3, color = Color.White.copy(alpha = 0.5f))
                }
            }
        }
    }
}

private data class ResultCard(
    val title: MetaPreview? = null,
    val person: SearchPerson? = null,
    val query: String? = null
) {
    val id = title?.searchKey() ?: person?.let { "person:${it.id}" } ?: "query:$query"
}

@Composable
private fun SearchWideCard(
    card: ResultCard,
    scale: Float,
    width: () -> Dp,
    modifier: Modifier,
    onFocus: () -> Unit,
    onOpen: () -> Unit
) {
    val title = card.title?.name ?: card.person?.name ?: requireNotNull(card.query)
    val image = card.title?.searchArtwork() ?: card.person?.photo
    val meta = card.title?.let { item ->
        val label = stringResource(
            when {
                item.isSearchSeries() -> R.string.bp_search_series_one
                item.apiType == "anime" -> R.string.bp_search_anime
                else -> R.string.bp_search_movie
            }
        )
        val year = (item.releaseInfo ?: item.released).orEmpty().take(4).takeIf {
            it.length == 4 && it.all(Char::isDigit)
        }
        val genre = item.genres.firstOrNull()?.let { localizedGenreLabel(it) }
        listOfNotNull(label, genre, year).joinToString(" · ")
    } ?: card.person?.let { personLabel(it) }
    SearchButton(
        modifier.height(160.dp * scale).searchCardWidth(width), scale, 30, 0f, 0.12f, 1.045f,
        onFocus = onFocus, onClick = onOpen, surface = Color(0xFF404242), mediaDepth = true
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp * scale),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp * scale)
        ) {
            Box(
                Modifier.size(80.dp * scale, 120.dp * scale).clip(RoundedCornerShape(12.dp * scale))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                if (image != null) {
                    AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Default.Search, null, Modifier.size(36.dp * scale), tint = Color.White.copy(alpha = 0.72f))
                }
            }
            Column(Modifier.weight(1f)) {
                SearchText(
                    title, 28, scale, weight = FontWeight.Medium, lines = 2, lineHeight = 1.2f
                )
                if (meta != null) {
                    SearchText(meta, 22, scale, color = Color.White.copy(alpha = 0.62f))
                }
            }
        }
    }
}

@Composable
private fun SearchGridRow(count: Int, scale: Float, card: @Composable (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(end = 80.dp * scale, top = 8.dp * scale, bottom = 32.dp * scale),
        horizontalArrangement = Arrangement.spacedBy(40.dp * scale)
    ) {
        repeat(count) { card(it) }
    }
}

private fun Modifier.searchCardWidth(width: () -> Dp): Modifier = layout { measurable, constraints ->
    val px = width().roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
    val card = measurable.measure(constraints.copy(minWidth = px, maxWidth = px))
    layout(card.width, card.height) { card.placeRelative(0, 0) }
}

@Composable
private fun SearchSkeletonCard(scale: Float, cardWidth: () -> Dp) {
    val shape = RoundedCornerShape(18.dp * scale)
    Box(
        Modifier.height(160.dp * scale).searchCardWidth(cardWidth).clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .cardDepthVisual(shape, edgeStrength = 28f, sheenStrength = 10f, edgeCoverage = 20f)
    )
}

@Composable
private fun SearchStatus(message: String, scale: Float) {
    SearchText(message, 30, scale, Modifier.padding(vertical = 40.dp * scale, horizontal = 0.dp),
        color = Color.White.copy(alpha = 0.55f), weight = FontWeight.Bold, lines = 3)
}

@Composable
private fun SearchText(
    text: String,
    size: Int,
    scale: Float,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Color.White,
    lines: Int = 1,
    tracking: Float = 0f,
    lineHeight: Float = 1.5f
) {
    Text(
        text, modifier, color = color, maxLines = lines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = InterFamily, fontWeight = weight, fontSize = (size * scale).sp,
            lineHeight = (size * scale * lineHeight).sp,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            letterSpacing = (tracking * size * scale).sp
        )
    )
}

@Composable
private fun SearchButton(
    modifier: Modifier,
    scale: Float,
    radius: Int,
    fill: Float,
    focusFill: Float,
    focusScale: Float = 1f,
    enabled: Boolean = true,
    onFocus: () -> Unit = {},
    onClick: () -> Unit,
    surface: Color = Color.Transparent,
    mediaDepth: Boolean = false,
    content: @Composable (Boolean) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val zoom by animateFloatAsState(if (focused) focusScale else 1f, tween(160), label = "Search focus")
    val shape = RoundedCornerShape(radius.dp * scale)
    val edge = if (mediaDepth) {
        Modifier.border(1.dp * scale, Color.White.copy(alpha = 0.10f), shape)
    } else Modifier
    Box(
        modifier.graphicsLayer { scaleX = zoom; scaleY = zoom }
            .then(if (mediaDepth) Modifier.shadow(12.dp * scale, shape, clip = false) else Modifier)
            .clip(shape)
            .background(surface)
            .background(Color.White.copy(alpha = if (focused) focusFill else fill))
            .then(edge)
            .onFocusChanged { if (it.isFocused) onFocus() }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content(focused) }
}

private fun MetaPreview.searchArtwork(): String? =
    poster?.takeIf { it.isNotBlank() && it != PLACEHOLDER_IMAGE_URL } ?: background

private fun MetaPreview.searchKey() = "$apiType:${imdbId ?: id}"
