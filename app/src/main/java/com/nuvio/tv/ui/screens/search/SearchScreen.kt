package com.nuvio.tv.ui.screens.search

import com.nuvio.tv.ui.theme.responsiveBigPictureScale

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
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
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.cardDepthVisual
import com.nuvio.tv.ui.screens.home.HeroBackdropState
import com.nuvio.tv.ui.theme.InterFamily
import kotlinx.coroutines.delay

private enum class SearchTab(val label: Int) {
    Top(R.string.bp_search_top),
    Movies(R.string.bp_search_movies),
    Series(R.string.bp_search_series),
    Cast(R.string.bp_search_cast)
}

private val letters = listOf("abcdef", "ghijkl", "mnñopq", "rstuvw", "xyz")
private val numbers = listOf("123456", "7890.-", "@#&_/:")
private val allowedCharacters = "abcdefghijklmnopqrstuvwxyzñáéíóúü1234567890.-@#&_/:"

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
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF2C2C2E))) {
            val scale = responsiveBigPictureScale(maxWidth, 1920.dp, minimum = 0.35f)
            SearchLayout(
                rawQuery = state.query,
                titles = titles,
                loading = query.isNotEmpty() && (!isCurrent || state.isSearching),
                failed = isCurrent && state.error != null,
                people = people,
                peopleLoading = peopleLoading,
                fromCredits = castSources.isNotEmpty(),
                scale = scale,
                topPadding = maxHeight * 0.05f + 96.dp * scale,
                onQueryChange = viewModel::updateBigPictureQuery,
                onTitleFocused = { viewModel.prefetchMetaOnFocus(it.id, it.apiType) },
                onOpen = { item ->
                    viewModel.onEvent(SearchEvent.RememberSearchFromTextInput)
                    HeroBackdropState.update(viewModel.getCachedBackdrop(item.id, item.apiType) ?: item.backdropUrl)
                    onNavigateToDetail(item.id, item.apiType, item.sourceAddonBaseUrl.orEmpty())
                },
                onPerson = { onNavigateToPerson(it.id, it.name, it.preferCrew) }
            )
        }
    }
}

@Composable
private fun SearchLayout(
    rawQuery: String,
    titles: List<MetaPreview>,
    loading: Boolean,
    failed: Boolean,
    people: PeopleResults,
    peopleLoading: Boolean,
    fromCredits: Boolean,
    scale: Float,
    topPadding: Dp,
    onQueryChange: (String) -> Unit,
    onTitleFocused: (MetaPreview) -> Unit,
    onOpen: (MetaPreview) -> Unit,
    onPerson: (SearchPerson) -> Unit
) {
    val query = rawQuery.trim()
    var tab by rememberSaveable { mutableStateOf(SearchTab.Top) }
    var keyboardVisible by rememberSaveable { mutableStateOf(true) }
    var numeric by rememberSaveable { mutableStateOf(false) }
    var lastKey by rememberSaveable { mutableStateOf("a") }
    var openedResult by rememberSaveable { mutableStateOf<String?>(null) }
    var resultAnchor by remember { mutableStateOf(openedResult) }
    var pendingFocus by remember { mutableStateOf<String?>(null) }
    var pendingSuggestion by remember { mutableStateOf<String?>(null) }
    val tabFocus = remember { SearchTab.entries.associateWith { FocusRequester() } }
    val keyboardFocus = remember { (allowedCharacters.map(Char::toString) + listOf("abc", "123", "space", "delete", "clear")).associateWith { FocusRequester() } }
    val resultFocus = remember { FocusRequester() }
    val restoreFocus = remember { FocusRequester() }
    val suggestionFocus = remember { FocusRequester() }
    val contentFocus = LocalContentFocusRequester.current
    val contentScroll = rememberScrollState()
    val suggestions = remember(keyboardVisible, titles, query) {
        if (keyboardVisible) bigPictureSuggestions(query, titles) else emptyList()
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
    val keyboardSpace by animateDpAsState(
        (if (keyboardVisible) 356.dp else 0.dp) * scale,
        tween(460, easing = { fraction -> 1f - (1f - fraction).let { it * it * it * it } }),
        label = "Search keyboard width"
    )
    val keyboardOpacity by animateFloatAsState(
        if (keyboardVisible) 1f else 0f,
        tween(160), label = "Search keyboard opacity"
    )

    fun showKeyboard(keyId: String = lastKey) {
        keyboardVisible = true
        pendingFocus = keyId
    }

    fun editQuery(value: String) {
        if (!keyboardVisible) {
            if (value.isBlank()) showKeyboard() else tabFocus.getValue(tab).requestFocusSafely()
        }
        onQueryChange(value)
    }

    fun addSpace() {
        if (rawQuery.isNotEmpty() && !rawQuery.endsWith(' ')) editQuery("$rawQuery ")
    }

    fun changeTab(delta: Int) {
        tab = SearchTab.entries[(tab.ordinal + delta + SearchTab.entries.size) % SearchTab.entries.size]
        tabFocus.getValue(tab).requestFocus()
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        if (resultAnchor == null) {
            if (keyboardVisible) keyboardFocus.getValue(lastKey).requestFocus()
            else if (query.isNotEmpty()) tabFocus.getValue(tab).requestFocus()
        } else if (query.isNotEmpty()) {
            tabFocus.getValue(tab).requestFocus()
        }
    }
    LaunchedEffect(pendingFocus) {
        val target = pendingFocus ?: return@LaunchedEffect
        contentScroll.scrollTo(0)
        withFrameNanos { }
        keyboardFocus.getValue(target).requestFocus()
        pendingFocus = null
    }
    LaunchedEffect(resultAnchor, panelTitles, panelPeople, loading, peopleLoading) {
        if (resultAnchor == null) return@LaunchedEffect
        withFrameNanos { }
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
            .padding(start = 112.dp * scale, top = topPadding)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) {
                    return@onPreviewKeyEvent false
                }
                when (event.key) {
                    Key.ButtonL1, Key.PageUp -> if (query.isNotEmpty()) { changeTab(-1); true } else false
                    Key.ButtonR1, Key.PageDown -> if (query.isNotEmpty()) { changeTab(1); true } else false
                    Key.ButtonY -> {
                        numeric = !numeric
                        showKeyboard(if (numeric) "1" else "a")
                        true
                    }
                    Key.Backspace, Key.ButtonX -> {
                        if (rawQuery.isNotEmpty()) editQuery(rawQuery.dropLast(1))
                        true
                    }
                    Key.Spacebar -> { addSpace(); true }
                    else -> {
                        val character = event.utf16CodePoint.toChar()
                        if (character.lowercaseChar() !in allowedCharacters) return@onPreviewKeyEvent false
                        editQuery(rawQuery + character)
                        true
                    }
                }
            }
    ) {
        SearchText(
            query.ifEmpty { stringResource(R.string.nav_search) }, 54, scale,
            Modifier.fillMaxWidth().padding(end = 64.dp * scale, bottom = 24.dp * scale),
            weight = FontWeight.ExtraBold, tracking = -0.02f, lineHeight = 1.05f
        )
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.width(keyboardSpace).clip(RoundedCornerShape(0.dp))) {
                if (keyboardVisible || keyboardOpacity > 0f) {
                    SearchKeyboard(
                        numeric = numeric,
                        scale = scale,
                        visible = keyboardVisible,
                        modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                            .graphicsLayer {
                                alpha = keyboardOpacity
                                translationX = -26.dp.toPx() * scale * (1f - keyboardOpacity)
                            },
                        focusFor = { id ->
                            val requester = Modifier.focusRequester(keyboardFocus.getValue(id))
                            if (keyboardVisible && id == lastKey) Modifier.focusRequester(contentFocus).then(requester)
                            else requester
                        },
                        onFocus = { lastKey = it },
                        onRightEdge = {
                            if (query.isEmpty()) false
                            else if (suggestions.isNotEmpty() && suggestionFocus.requestFocusSafely()) true
                            else if (hasResults && resultFocus.requestFocusSafely()) {
                                keyboardVisible = false
                                true
                            } else tabFocus.getValue(tab).requestFocus()
                        },
                        onKey = {
                            when (it) {
                                "abc", "123" -> numeric = it == "123"
                                "space" -> addSpace()
                                "delete" -> onQueryChange(rawQuery.dropLast(1))
                                "clear" -> onQueryChange("")
                                else -> onQueryChange(rawQuery + it)
                            }
                        }
                    )
                }
            }
            Column(Modifier.weight(1f).verticalScroll(contentScroll).padding(bottom = 64.dp * scale)) {
                if (query.isEmpty()) {
                    SearchText(
                        stringResource(R.string.bp_search_hint), 22, scale,
                        Modifier.padding(top = 8.dp * scale, end = 64.dp * scale),
                        color = Color.White.copy(alpha = 0.5f)
                    )
                } else {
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
                            } else suggestions.isNotEmpty() && suggestionFocus.requestFocusSafely()
                        }
                    )
                    if (suggestions.isNotEmpty()) {
                        Suggestions(suggestions, scale, suggestionFocus, onReturn = { showKeyboard() }) {
                            tabFocus.getValue(tab).requestFocus()
                            keyboardVisible = false
                            pendingSuggestion = it.trim()
                            onQueryChange(it)
                        }
                    }
                    if (suggestions.isNotEmpty() && hasResults) {
                        Spacer(
                            Modifier.padding(top = 4.dp * scale, bottom = 22.dp * scale, end = 64.dp * scale)
                                .fillMaxWidth().height(2.dp * scale).background(Color.White.copy(alpha = 0.12f))
                        )
                    }
                    when {
                        (loading && titles.isEmpty() && !hasResults) ||
                            (tab == SearchTab.Cast && peopleLoading) -> SearchSkeleton(scale)
                        failed && titles.isEmpty() && !hasResults && !peopleLoading ->
                            SearchStatus(stringResource(R.string.bp_search_error), scale)
                        !hasResults -> {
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
                            key(tab) {
                                SearchPosters(
                                    titles = panelTitles,
                                    scale = scale,
                                    keyboardVisible = keyboardVisible,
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
                            val cards = panelPeople.map { ResultCard(person = it) } +
                                panelTitles.map { ResultCard(title = it) }
                            SearchGrid(cards.size, scale) { index ->
                                val card = cards[index]
                                key(card.id) {
                                    SearchWideCard(
                                        card, scale,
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
private fun SearchKeyboard(
    numeric: Boolean,
    scale: Float,
    visible: Boolean,
    modifier: Modifier,
    focusFor: (String) -> Modifier,
    onFocus: (String) -> Unit,
    onRightEdge: () -> Boolean,
    onKey: (String) -> Unit
) {
    Column(modifier.width(300.dp * scale)) {
        val modeShape = RoundedCornerShape(10.dp * scale)
        Row(
            Modifier.fillMaxWidth().height(40.dp * scale).clip(modeShape)
                .background(Color.White.copy(alpha = 0.12f)).padding(3.dp * scale),
            horizontalArrangement = Arrangement.spacedBy(3.dp * scale)
        ) {
            listOf("abc", "123").forEach { id ->
                val selected = numeric == (id == "123")
                KeyboardButton(
                    id, id, scale, visible, focusFor, onFocus, onRightEdge,
                    onKey, Modifier.weight(1f).height(34.dp * scale),
                    rightEdge = id == "123",
                    selected = selected, textSize = 16, textColor = if (selected) 1f else 0.6f,
                    weight = FontWeight.Bold, radius = 8, fill = if (selected) 0.22f else 0f
                )
            }
        }
        Spacer(Modifier.height(10.dp * scale))
        (if (numeric) numbers else letters).forEach { row ->
            Row {
                row.forEachIndexed { index, char ->
                    val id = char.toString()
                    KeyboardButton(
                        id, id, scale, visible, focusFor, onFocus, onRightEdge, onKey,
                        Modifier.size(50.dp * scale, 54.dp * scale),
                        rightEdge = index == row.lastIndex
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(56.dp * scale).padding(horizontal = 6.dp * scale),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            KeyboardButton(
                "space", stringResource(R.string.bp_search_space), scale, visible, focusFor, onFocus,
                onRightEdge, onKey, Modifier.size(100.dp * scale, 42.dp * scale),
                textSize = 15, weight = FontWeight.Bold, radius = 10, textColor = 0.85f
            )
            KeyboardButton(
                "delete", stringResource(R.string.bp_search_delete), scale, visible, focusFor, onFocus,
                onRightEdge, onKey, Modifier.size(52.dp * scale, 42.dp * scale), radius = 10, fill = 0.1f
            )
            KeyboardButton(
                "clear", stringResource(R.string.bp_search_clear), scale, visible, focusFor, onFocus,
                onRightEdge, onKey, Modifier.size(94.dp * scale, 42.dp * scale),
                rightEdge = true, textSize = 15, weight = FontWeight.Bold, radius = 10, textColor = 0.85f
            )
        }
    }
}

@Composable
private fun KeyboardButton(
    id: String,
    title: String,
    scale: Float,
    visible: Boolean,
    focusFor: (String) -> Modifier,
    onFocus: (String) -> Unit,
    onRightEdge: () -> Boolean,
    onKey: (String) -> Unit,
    modifier: Modifier,
    rightEdge: Boolean = false,
    selected: Boolean? = null,
    textSize: Int = 24,
    textColor: Float = 1f,
    weight: FontWeight = FontWeight.Normal,
    radius: Int = 12,
    fill: Float = 0f
) {
    val label = if (id == "delete") title else null
    val attributes = Modifier.semantics {
        if (selected != null) this.selected = selected
        if (label != null) contentDescription = label
    }
    SearchButton(
        modifier.then(attributes).then(focusFor(id)).onPreviewKeyEvent {
            rightEdge && it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight && onRightEdge()
        },
        scale, radius, fill, 1f, enabled = visible, onFocus = { onFocus(id) }, onClick = { onKey(id) }
    ) { focused ->
        val color = if (focused) Color(0xFF1A1A1A) else Color.White.copy(alpha = textColor)
        if (id == "delete") {
            Icon(Icons.AutoMirrored.Filled.Backspace, null, Modifier.size(22.dp * scale), tint = color)
        } else SearchText(title, textSize, scale, color = color, weight = weight)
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
    onDown: () -> Boolean
) {
    Row(
        Modifier.fillMaxWidth().padding(end = 64.dp * scale, bottom = 20.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp * scale)
    ) {
        val rule = Modifier.height(2.dp * scale).background(Color.White.copy(alpha = 0.14f))
        Spacer(Modifier.weight(1f).padding(end = 12.dp * scale).then(rule))
        SearchTab.entries.forEach { item ->
            val active = tab == item
            val fallbackModifier = if (active && fallback != null) Modifier.focusRequester(fallback) else Modifier
            SearchButton(
                fallbackModifier.focusRequester(requesters.getValue(item))
                    .semantics { selected = active }
                    .onPreviewKeyEvent {
                        it.type == KeyEventType.KeyDown && when (it.key) {
                            Key.DirectionLeft -> item == SearchTab.Top && onLeft()
                            Key.DirectionUp -> onLeft()
                            Key.DirectionDown -> onDown()
                            else -> false
                        }
                    },
                scale, 999, if (active) 0.16f else 0f, 0.28f, 1.05f, onClick = { onSelect(item) }
            ) { focused ->
                SearchText(
                    stringResource(item.label), 19, scale,
                    Modifier.padding(horizontal = 22.dp * scale, vertical = 10.dp * scale),
                    color = Color.White.copy(alpha = if (active || focused) 1f else 0.65f),
                    weight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.weight(1f).padding(start = 12.dp * scale).then(rule))
    }
}

@Composable
private fun Suggestions(
    suggestions: List<String>,
    scale: Float,
    first: FocusRequester,
    onReturn: () -> Unit,
    onSelect: (String) -> Unit
) {
    NuvioLazyRow(
        Modifier.fillMaxWidth().padding(end = 64.dp * scale),
        contentPadding = PaddingValues(horizontal = 2.dp * scale, vertical = 16.dp * scale),
        horizontalArrangement = Arrangement.spacedBy(14.dp * scale)
    ) {
        itemsIndexed(suggestions, key = { _, suggestion -> suggestion }) { index, suggestion ->
            SearchButton(
                resultModifier(index, suggestion, null, first, first, onReturn = onReturn).height(68.dp * scale),
                scale, 999, 0.14f, 1f, 1.04f, onClick = { onSelect(suggestion) }
            ) { focused ->
                val color = if (focused) Color(0xFF1A1A1A) else Color.White
                Row(Modifier.padding(horizontal = 26.dp * scale), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, null, Modifier.size(28.dp * scale), tint = color)
                    Spacer(Modifier.width(12.dp * scale))
                    SearchText(
                        suggestion, 30, scale, color = color, weight = FontWeight.ExtraBold,
                        tracking = -0.01f, lineHeight = 1f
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
    keyboardVisible: Boolean,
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
            start = if (keyboardVisible) 6.dp * scale else 0.dp,
            end = 64.dp * scale, top = 20.dp * scale, bottom = 20.dp * scale
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp * scale)
    ) {
        itemsIndexed(titles, key = { _, item -> item.searchKey() }) { index, item ->
            SearchButton(
                focusFor(index, item.searchKey()).size(223.dp * scale, 343.dp * scale)
                    .semantics { contentDescription = item.name },
                scale, 22, 0f, 0f, 1.05f, onFocus = { onFocus(item) }, onClick = { onOpen(item) },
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

private data class ResultCard(val title: MetaPreview? = null, val person: SearchPerson? = null) {
    val id = title?.searchKey() ?: "person:${requireNotNull(person).id}"
}

@Composable
private fun SearchWideCard(
    card: ResultCard,
    scale: Float,
    modifier: Modifier,
    onFocus: () -> Unit,
    onOpen: () -> Unit
) {
    val title = card.title?.name ?: requireNotNull(card.person).name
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
        if (year == null) label else "$label · $year"
    } ?: personLabel(requireNotNull(card.person))
    SearchButton(
        modifier.fillMaxWidth(), scale, 18, 0.13f, 0.22f, 1.02f,
        onFocus = onFocus, onClick = onOpen, mediaDepth = true
    ) {
        Row(
            Modifier.fillMaxWidth().padding(18.dp * scale),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp * scale)
        ) {
            Box(
                Modifier.size(96.dp * scale, 144.dp * scale).clip(RoundedCornerShape(10.dp * scale))
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f)) {
                SearchText(
                    title, 23, scale, weight = FontWeight.Bold, lines = 2,
                    tracking = -0.01f, lineHeight = 1.25f
                )
                SearchText(meta, 17, scale, Modifier.padding(top = 6.dp * scale), color = Color.White.copy(alpha = 0.62f))
            }
        }
    }
}

@Composable
private fun SearchGrid(count: Int, scale: Float, card: @Composable (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(end = 64.dp * scale),
        verticalArrangement = Arrangement.spacedBy(22.dp * scale)
    ) {
        repeat((count + 2) / 3) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp * scale)) {
                repeat(3) { column ->
                    val index = row * 3 + column
                    Box(Modifier.weight(1f)) { if (index < count) card(index) }
                }
            }
        }
    }
}

@Composable
private fun SearchSkeleton(scale: Float) {
    SearchGrid(6, scale) {
        val shape = RoundedCornerShape(18.dp * scale)
        Box(
            Modifier.fillMaxWidth().height(180.dp * scale).clip(shape)
                .background(Color.White.copy(alpha = 0.08f))
                .cardDepthVisual(shape, edgeStrength = 28f, sheenStrength = 10f, edgeCoverage = 20f)
        )
    }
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
    val depth = if (mediaDepth) Modifier.cardDepthVisual(shape, 28f, 10f, 20f) else Modifier
    Box(
        modifier.graphicsLayer { scaleX = zoom; scaleY = zoom }
            .clip(shape)
            .background(surface)
            .background(Color.White.copy(alpha = if (focused) focusFill else fill))
            .then(depth)
            .onFocusChanged { if (it.isFocused) onFocus() }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content(focused) }
}

private fun MetaPreview.searchArtwork(): String? =
    poster?.takeIf { it.isNotBlank() && it != PLACEHOLDER_IMAGE_URL } ?: background

private fun MetaPreview.searchKey() = "$apiType:${imdbId ?: id}"
