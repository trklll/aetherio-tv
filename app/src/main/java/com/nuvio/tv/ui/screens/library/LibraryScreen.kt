@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.nuvio.tv.ui.screens.library

import com.nuvio.tv.ui.theme.responsiveBigPictureScale
import com.nuvio.tv.ui.components.TvMediaRows

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocalMovies
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.R
import com.nuvio.tv.bigPictureRailFocusTarget
import com.nuvio.tv.ui.theme.InterFamily
import java.text.NumberFormat
import java.util.Locale

private val LibraryBackground = Color(0xFF1F1F1F)
private val LibraryGlass = Color(0xFF404040)
private val LibraryOutline = Color(0xFF565656)
private val LibraryHeadingFont = FontFamily(
    Font(R.font.inter_variable, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900)))
)

private enum class LibraryTab(val title: Int) {
    SAVED(R.string.bp_library_title),
    DISCOVER(R.string.bp_library_discover)
}

private data class LibraryChoice(val key: String, val label: String)

@Composable
internal fun LibraryScreen(
    onNavigateToDetail: (String, String, String?) -> Unit,
    viewModel: BigPictureLibraryViewModel = hiltViewModel()
) {
    val library by viewModel.items.collectAsStateWithLifecycle()
    val catalogs by viewModel.discoverCatalogs.collectAsStateWithLifecycle()
    val discover by viewModel.discover.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var tab by rememberSaveable { mutableStateOf(LibraryTab.SAVED) }
    var lastOpened by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreItem by remember { mutableStateOf(lastOpened?.takeIf { it.startsWith("${tab.name}/") }?.substringAfter("/")) }
    var savedStatus by rememberSaveable { mutableStateOf("") }
    var savedType by rememberSaveable { mutableStateOf("") }
    var savedGenre by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(BigPictureLibrarySort.RECENT) }
    var discoverType by rememberSaveable { mutableStateOf("") }
    var discoverCatalog by rememberSaveable { mutableStateOf("") }
    var discoverGenre by rememberSaveable { mutableStateOf("") }

    val types = remember(catalogs) { catalogs.map(LibraryDiscoverCatalog::type).distinct() }
    val selectedType = discoverType.takeIf(types::contains) ?: types.first()
    val catalogsForType = remember(catalogs, selectedType) { catalogs.filter { it.type == selectedType } }
    val selectedCatalog = catalogsForType.firstOrNull { it.key == discoverCatalog } ?: catalogsForType.first()
    val selection = LibraryDiscoverSelection(selectedCatalog, discoverGenre.takeIf(selectedCatalog.genres::containsKey))
    val currentDiscover = discover.takeIf { it.selection == selection }
    LaunchedEffect(tab, selection) {
        if (tab == LibraryTab.DISCOVER) viewModel.selectDiscover(selection)
    }

    val items = library.orEmpty()
    val validStatus = when (savedStatus) {
        "watched" -> savedStatus.takeIf { items.any(BigPictureLibraryItem::watched) }
        "to_watch" -> savedStatus.takeIf { items.any { !it.watched } }
        else -> null
    }.orEmpty()
    val statusItems = remember(items, validStatus) {
        items.filter {
            when (validStatus) {
                "watched" -> it.watched
                "to_watch" -> !it.watched
                else -> true
            }
        }
    }
    val typeOptions = remember(statusItems) { statusItems.map(BigPictureLibraryItem::category).distinct().sorted() }
    val validType = savedType.takeIf(typeOptions::contains).orEmpty()
    val genreOptions = remember(statusItems, locale) {
        statusItems.flatMap(BigPictureLibraryItem::genres)
            .distinctBy { it.lowercase(Locale.ROOT) }.sortedWith(java.text.Collator.getInstance(locale))
    }
    val validGenre = savedGenre.takeIf { value -> genreOptions.any { it.equals(value, true) } }.orEmpty()
    val filtered = remember(statusItems, validType, validGenre, sort, locale) {
        sortBigPictureLibrary(statusItems.filter { item ->
            (validType.isEmpty() || validType == item.category) &&
                (validGenre.isEmpty() || item.genres.any { it.equals(validGenre, true) })
        }, sort, locale)
    }
    val displayed = if (tab == LibraryTab.SAVED) filtered
        else currentDiscover?.let { it.items.take(it.visibleCount) }.orEmpty()

    val savedGridState = rememberLazyGridState()
    val discoverGridState = rememberLazyGridState()
    val gridState = if (tab == LibraryTab.SAVED) savedGridState else discoverGridState
    val contentFocus = LocalContentFocusRequester.current
    val tabFocus = remember { FocusRequester() }
    val cardFocus = remember { FocusRequester() }

    LaunchedEffect(tab) {
        if (restoreItem == null) {
            gridState.scrollToItem(0)
            withFrameNanos { }
            tabFocus.requestFocus()
        }
    }
    LaunchedEffect(tab, restoreItem, displayed) {
        val target = restoreItem ?: return@LaunchedEffect
        val index = displayed.indexOfFirst { it.key == target }
        if (index >= 0) {
            val headers = if (tab == LibraryTab.SAVED) 3 else 2
            val gridIndex = headers + index
            withFrameNanos { }
            if (gridState.layoutInfo.visibleItemsInfo.none { it.index == gridIndex }) {
                gridState.scrollToItem(gridIndex)
            }
            withFrameNanos { }
            cardFocus.requestFocus()
            restoreItem = null
        } else if ((tab == LibraryTab.SAVED && library != null) ||
            (tab == LibraryTab.DISCOVER && currentDiscover?.loading == false)
        ) {
            restoreItem = null
            gridState.scrollToItem(0)
            withFrameNanos { }
            tabFocus.requestFocus()
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(LibraryBackground).onPreviewKeyEvent { event ->
            val key = event.nativeKeyEvent
            if (key.keyCode != AndroidKeyEvent.KEYCODE_BUTTON_L1 && key.keyCode != AndroidKeyEvent.KEYCODE_BUTTON_R1) {
                return@onPreviewKeyEvent false
            }
            if (key.action == AndroidKeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                restoreItem = null
                tab = if (tab == LibraryTab.SAVED) LibraryTab.DISCOVER else LibraryTab.SAVED
            }
            true
        }
    ) {
        val scale = responsiveBigPictureScale(maxWidth, 1920.dp, minimum = 0.2f)
        val pageWidth = maxWidth - 76.dp * scale
        val cardInset = TvMediaRows.dp(TvMediaRows.GUTTER, scale)
        val cardGap = TvMediaRows.dp(TvMediaRows.CARD_GAP, scale)
        val posterColumns = 6
        val gap = 44.dp * scale
        val fullPanel = Modifier.requiredWidth(pageWidth)
        LazyVerticalGrid(
            columns = GridCells.Fixed(posterColumns),
            state = gridState,
            contentPadding = PaddingValues(start = cardInset, end = cardInset, top = 186.dp * scale, bottom = 48.dp * scale),
            horizontalArrangement = Arrangement.spacedBy(cardGap),
            verticalArrangement = Arrangement.spacedBy(cardGap),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    fullPanel.padding(bottom = 22.dp * scale),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(Modifier.weight(1f).height(92.dp * scale)) {
                        Text(
                            stringResource(tab.title),
                            Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true)
                                .semantics { heading() },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                color = Color.White, fontFamily = LibraryHeadingFont, fontWeight = FontWeight.Black,
                                fontSize = (90 * scale).sp, lineHeight = (92 * scale).sp,
                                letterSpacing = (-0.28f * scale).sp
                            )
                        )
                    }
                    Row(
                        Modifier.glass(19.dp * scale).padding(5.dp * scale).selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp * scale)
                    ) {
                        LibraryTab.entries.forEach { option ->
                            val isActive = option == tab
                            val focus = if (isActive) {
                                Modifier.focusRequester(contentFocus).bigPictureRailFocusTarget(tabFocus)
                            } else Modifier.bigPictureRailFocusTarget()
                            LibraryTabButton(option, isActive, scale, focus) {
                                if (tab != option) {
                                    restoreItem = null
                                    tab = option
                                }
                            }
                        }
                    }
                }
            }
            if (tab == LibraryTab.SAVED) {
                item(key = "summary", span = { GridItemSpan(maxLineSpan) }) {
                    Row(fullPanel.padding(bottom = (gap - cardGap).coerceAtLeast(0.dp)), horizontalArrangement = Arrangement.spacedBy(15.dp * scale)) {
                        val movies = items.count { it.category == "movie" }
                        LibraryMetric(R.string.bp_library_total, items.size, scale)
                        LibraryMetric(R.string.bp_library_movies, movies, scale)
                        LibraryMetric(R.string.bp_library_series_and_anime, items.size - movies, scale)
                    }
                }
                if (items.isNotEmpty()) {
                    item(key = "saved-filters", span = { GridItemSpan(maxLineSpan) }) {
                        val all = stringResource(R.string.bp_library_everything)
                        val typeBase = statusItems.filter { item ->
                            validGenre.isEmpty() || item.genres.any { it.equals(validGenre, true) }
                        }
                        val genreBase = statusItems.filter { validType.isEmpty() || it.category == validType }
                        LibraryFilters(fullPanel.padding(bottom = gap - 17.dp * scale), scale) {
                            LibraryPicker(R.string.bp_library_list, validStatus, listOf(
                                counted("", all, items.size),
                                counted("to_watch", stringResource(R.string.bp_library_to_watch), items.count { !it.watched }),
                                counted("watched", stringResource(R.string.bp_library_watched), items.count { it.watched })
                            ), scale) { savedStatus = it }
                            LibraryPicker(R.string.bp_library_type, validType, listOf(counted("", all, typeBase.size)) +
                                typeOptions.map { type ->
                                    counted(type, libraryTypeTitle(type), typeBase.count { it.category == type })
                                }, scale) { savedType = it }
                            if (genreOptions.isNotEmpty()) {
                                LibraryPicker(R.string.bp_library_genre, validGenre, listOf(counted("", stringResource(R.string.bp_library_all_genres), genreBase.size)) +
                                    genreOptions.map { genre ->
                                        counted(genre, genre, genreBase.count { item -> item.genres.any { it.equals(genre, true) } })
                                    }, scale) { savedGenre = it }
                            }
                            val sorts = listOf(R.string.bp_library_recent, R.string.bp_library_oldest, R.string.bp_library_title_asc,
                                R.string.bp_library_title_desc, R.string.bp_library_rating)
                            LibraryPicker(R.string.bp_library_order, sort.name, BigPictureLibrarySort.entries.zip(sorts)
                                .map { (choice, label) -> LibraryChoice(choice.name, stringResource(label)) }, scale) {
                                sort = BigPictureLibrarySort.valueOf(it)
                            }
                        }
                    }
                }
                if (displayed.isEmpty()) {
                    item(key = "saved-message", span = { GridItemSpan(maxLineSpan) }) {
                        val title = when {
                            library == null -> R.string.bp_library_loading
                            items.isEmpty() -> R.string.bp_library_empty
                            else -> R.string.bp_library_empty_filter
                        }
                        val subtitle = when {
                            library == null -> null
                            items.isEmpty() -> R.string.bp_library_empty_hint
                            else -> R.string.bp_library_empty_filter_hint
                        }
                        LibraryMessage(title, subtitle, scale)
                    }
                }
            } else {
                item(key = "discover-filters", span = { GridItemSpan(maxLineSpan) }) {
                    LibraryFilters(fullPanel.padding(bottom = gap - 17.dp * scale), scale) {
                        LibraryPicker(R.string.bp_library_type, selectedType, types.map { LibraryChoice(it, libraryTypeTitle(it)) }, scale) {
                            discoverType = it
                            discoverCatalog = ""
                            discoverGenre = ""
                        }
                        LibraryPicker(R.string.bp_library_catalog, selectedCatalog.key, catalogsForType.map {
                            val name = it.titleResId?.let { id -> stringResource(id) } ?: it.name
                            LibraryChoice(it.key, "$name · ${it.provider}")
                        }, scale) {
                            discoverCatalog = it
                            discoverGenre = ""
                        }
                        if (selectedCatalog.genres.isNotEmpty()) {
                            LibraryPicker(R.string.bp_library_genre, selection.genre.orEmpty(),
                                listOf(LibraryChoice("", stringResource(R.string.bp_library_all))) +
                                    selectedCatalog.genres.map { (key, label) -> LibraryChoice(key, label) }, scale) {
                                discoverGenre = it
                            }
                        }
                    }
                }
                if (displayed.isEmpty() && currentDiscover?.loading != false) {
                    items(posterColumns) { LibraryPosterPlaceholder(scale) }
                } else if (displayed.isEmpty()) {
                    item(key = "discover-message", span = { GridItemSpan(maxLineSpan) }) {
                        LibraryMessage(
                            R.string.bp_library_catalog_error,
                            if (currentDiscover?.failed == true) null else R.string.bp_library_catalog_empty,
                            scale
                        )
                    }
                }
            }
            items(displayed, key = { "${tab.name}:${it.key}" }) { item ->
                LibraryPoster(
                    item, scale, locale,
                    if (item.key == restoreItem) cardFocus else null
                ) {
                    lastOpened = "${tab.name}/${item.key}"
                    onNavigateToDetail(item.id, item.type, item.addonUrl)
                }
            }
            if (tab == LibraryTab.DISCOVER && currentDiscover?.canShowMore == true) {
                item(key = "show-more", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(top = 20.dp * scale), contentAlignment = Alignment.Center) {
                        val title = if (currentDiscover.loading) R.string.bp_library_loading else if (currentDiscover.failed) {
                            R.string.bp_library_retry
                        } else R.string.bp_library_show_more
                        LibraryAction(title, scale, !currentDiscover.loading, viewModel::showMore)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.LibraryMetric(label: Int, count: Int, scale: Float) {
    Column(
        Modifier.weight(1f).glass(19.dp * scale).height(122.dp * scale).padding(horizontal = 24.dp * scale),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp * scale)) {
            val icon = when (label) {
                R.string.bp_library_movies -> Icons.Outlined.LocalMovies
                R.string.bp_library_series_and_anime -> Icons.Outlined.Tv
                else -> null
            }
            if (icon == null) Icon(painterResource(R.drawable.bp_rail_library), null, Modifier.size(21.dp * scale), tint = Color.White)
            else Icon(icon, null, Modifier.size(21.dp * scale), tint = Color.White)
            LibraryText(stringResource(label), 17, scale, weight = FontWeight.Black)
        }
        LibraryText(count.toString(), 36, scale, weight = FontWeight.Black, modifier = Modifier.padding(top = 11.dp * scale))
    }
}

@Composable
private fun LibraryMessage(title: Int, subtitle: Int?, scale: Float) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp * scale).glass(19.dp * scale)
            .heightIn(min = 166.dp * scale).padding(20.dp * scale),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LibraryText(stringResource(title), 22, scale, weight = FontWeight.Black, align = TextAlign.Center)
        if (subtitle != null) LibraryText(stringResource(subtitle), 17, scale, Color.White.copy(alpha = 0.84f),
            modifier = Modifier.padding(top = 12.dp * scale), align = TextAlign.Center)
    }
}

@Composable
private fun LibraryTabButton(tab: LibraryTab, selected: Boolean, scale: Float, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp * scale)
    val foreground = if (selected) Color(0xFF171717) else Color.White.copy(alpha = 0.7f)
    Row(
        modifier.onFocusChanged { focused = it.isFocused }
            .height(53.dp * scale)
            .background(if (selected) Color(0xFFF1F1F1) else Color.Transparent, shape)
            .border(3.dp * scale, if (focused) Color.White else Color.Transparent, shape)
            .selectable(selected, role = Role.Tab, interactionSource = remember { MutableInteractionSource() },
                indication = null, onClick = onClick)
            .padding(horizontal = 19.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp * scale)
    ) {
        val iconSize = Modifier.size(20.dp * scale)
        if (tab == LibraryTab.SAVED) Icon(painterResource(R.drawable.bp_rail_library), null, iconSize, tint = foreground)
        else Icon(Icons.Outlined.Explore, null, iconSize, tint = foreground)
        LibraryText(stringResource(tab.title), 17, scale, foreground, FontWeight.ExtraBold)
    }
}

@Composable
private fun LibraryFilters(modifier: Modifier, scale: Float, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.glass(19.dp * scale).heightIn(min = 119.dp * scale).padding(horizontal = 24.dp * scale, vertical = 19.dp * scale),
        horizontalArrangement = Arrangement.spacedBy(14.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun RowScope.LibraryPicker(
    label: Int,
    selected: String,
    options: List<LibraryChoice>,
    scale: Float,
    onSelected: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    val title = stringResource(label)
    val value = options.firstOrNull { it.key == selected }?.label ?: options.first().label
    val shape = RoundedCornerShape(14.dp * scale)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp * scale)) {
        LibraryText(title, 17, scale, weight = FontWeight.Black)
        Row(
            Modifier.fillMaxWidth().height(48.dp * scale).bigPictureRailFocusTarget(requester)
                .onFocusChanged { focused = it.isFocused }
                .background(Color(0xFF2D2D2D), shape)
                .border((if (focused) 2 else 1).dp * scale, if (focused) Color.White else LibraryOutline, shape)
                .semantics { contentDescription = "$title: $value" }
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { open = true }
                .padding(horizontal = 15.dp * scale),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryText(value, 17, scale, weight = FontWeight.Bold, singleLine = true)
        }
    }
    if (open) {
        LibraryPickerDialog(title, selected, options, scale, onDismiss = { open = false }) {
            onSelected(it)
            open = false
        }
    }
}

@Composable
private fun LibraryPickerDialog(
    title: String,
    selected: String,
    options: List<LibraryChoice>,
    scale: Float,
    onDismiss: () -> Unit,
    onSelected: (String) -> Unit
) {
    val selectedIndex = options.indexOfFirst { it.key == selected }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val initialFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val dialog = LocalView.current.parent as? DialogWindowProvider
        SideEffect { dialog?.window?.setDimAmount(0.68f) }
        val panelShape = RoundedCornerShape(20.dp * scale)
        Column(
            Modifier.width(680.dp * scale).heightIn(max = 864.dp * scale)
                .background(Color(0xFF272729), panelShape)
                .border(1.dp, LibraryOutline, panelShape).padding(24.dp * scale),
            verticalArrangement = Arrangement.spacedBy(16.dp * scale)
        ) {
            LibraryText(title, 28, scale, weight = FontWeight.ExtraBold)
            LazyColumn(state = listState, modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp * scale)) {
                items(options, key = LibraryChoice::key) { option ->
                    var focused by remember { mutableStateOf(false) }
                    val isSelected = option.key == selected
                    val shape = RoundedCornerShape(12.dp * scale)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp * scale)
                            .then(if (option == options[selectedIndex]) Modifier.focusRequester(initialFocus) else Modifier)
                            .onFocusChanged { focused = it.isFocused }
                            .background(Color.White.copy(alpha = if (focused || isSelected) 0.12f else 0f), shape)
                            .border(2.dp * scale, if (focused) Color.White else Color.Transparent, shape)
                            .selectable(isSelected, role = Role.RadioButton, interactionSource = remember { MutableInteractionSource() },
                                indication = null) { onSelected(option.key) }.padding(horizontal = 18.dp * scale, vertical = 14.dp * scale),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp * scale)
                    ) {
                        LibraryText(option.label, 19, scale, modifier = Modifier.weight(1f))
                        if (isSelected) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp * scale), tint = Color.White)
                    }
                }
            }
        }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            initialFocus.requestFocus()
        }
    }
}

@Composable
private fun LibraryAction(label: Int, scale: Float, enabled: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(100.dp)
    Row(
        Modifier.bigPictureRailFocusTarget().onFocusChanged { focused = it.isFocused }.height(53.dp * scale)
            .glass(100.dp).border(2.dp * scale, if (focused) Color.White else Color.Transparent, shape)
            .clickable(remember { MutableInteractionSource() }, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp * scale)
    ) {
        Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp * scale), tint = Color.White)
        LibraryText(stringResource(label), 17, scale, weight = FontWeight.Black)
    }
}

@Composable
private fun LibraryPoster(
    item: BigPictureLibraryItem,
    scale: Float,
    locale: Locale,
    requester: FocusRequester?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val zoom by animateFloatAsState(if (focused) TvMediaRows.POSTER_FOCUS_SCALE else 1f, tween(180), label = "Library poster focus")
    val shape = RoundedCornerShape(12.dp * scale)
    Column(Modifier.zIndex(if (focused) 1f else 0f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().height(TvMediaRows.dp(TvMediaRows.POSTER_HEIGHT, scale)).bigPictureRailFocusTarget(requester)
                .onFocusChanged { focused = it.isFocused }
                .graphicsLayer { scaleX = zoom; scaleY = zoom }
                .clip(shape).background(Color(0xFF1C1C1E))
                .semantics { contentDescription = item.title }
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            var failed by remember(item.poster) { mutableStateOf(false) }
            if (item.poster.isNullOrBlank() || failed) {
                LibraryText(item.title, 17, scale, Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.padding(18.dp * scale), align = TextAlign.Center)
            } else {
                AsyncImage(item.poster, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, onError = { failed = true })
            }
            Box(Modifier.matchParentSize().border(BorderStroke(2.dp * scale,
                if (focused) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.15f)), shape))
            val rating = item.rating
            if (rating != null) {
                val formatted = remember(locale, rating) { NumberFormat.getNumberInstance(locale).format(rating / 2.0) }
                Row(
                    Modifier.align(Alignment.TopEnd).padding(10.dp * scale)
                        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 8.dp * scale, vertical = 4.dp * scale),
                    horizontalArrangement = Arrangement.spacedBy(4.dp * scale),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Star, null, Modifier.size(14.dp * scale), tint = Color.White)
                    LibraryText(formatted, 14, scale, weight = FontWeight.ExtraBold)
                }
            }
        }
        LibraryText(item.title, 16, scale, Color.White.copy(alpha = 0.85f),
            modifier = Modifier.padding(top = 15.dp * scale), singleLine = true, align = TextAlign.Center)
    }
}

@Composable
private fun LibraryPosterPlaceholder(scale: Float) {
    Box(Modifier.fillMaxWidth().height(TvMediaRows.dp(TvMediaRows.POSTER_HEIGHT, scale))
        .background(Color(0xFF303030), RoundedCornerShape(12.dp * scale)))
}

@Composable
private fun LibraryText(
    value: String,
    size: Int,
    scale: Float,
    color: Color = Color.White,
    weight: FontWeight = FontWeight.SemiBold,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    align: TextAlign = TextAlign.Start
) {
    Text(
        value, modifier,
        style = TextStyle(
            color = color,
            fontSize = (size * scale).sp,
            lineHeight = (size * 1.25f * scale).sp,
            fontWeight = weight,
            fontFamily = if (weight == FontWeight.Black) LibraryHeadingFont else InterFamily,
            textAlign = align
        ),
        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
        overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip
    )
}

private fun Modifier.glass(radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return background(LibraryGlass, shape).border(Dp.Hairline, LibraryOutline, shape)
}

private fun counted(key: String, label: String, count: Int) = LibraryChoice(key, "$label ($count)")

@Composable
private fun libraryTypeTitle(type: String): String = when (type) {
    "movie" -> stringResource(R.string.bp_library_movies)
    "series" -> stringResource(R.string.bp_library_series)
    else -> type.replaceFirstChar(Char::titlecase)
}
