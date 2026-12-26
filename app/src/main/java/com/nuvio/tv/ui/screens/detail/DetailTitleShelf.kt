package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.ui.components.TvMediaShelf
import com.nuvio.tv.ui.components.LocalAlwaysBackdropWithLogo

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import com.nuvio.tv.ui.components.LocalLandscapePosterMode
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.domain.model.PosterShape
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.nuvio.tv.bigPictureRailFocusTarget
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.GridContentCard
import com.nuvio.tv.ui.components.PosterCardStyle

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun DetailTitleShelf(
    title: String,
    headerAlpha: () -> Float,
    landscape: Boolean = false,
    items: List<MetaPreview>,
    listState: LazyListState,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    sectionFocusRequester: FocusRequester? = null,
    restoreItemId: String? = null,
    blockDefaultRestore: Boolean = false,
    lastFocusedItemId: String? = null,
    onLastFocusedItemIdChange: (String) -> Unit = {},
    onRestoreFocusHandled: () -> Unit = {},
    onItemFocused: (MetaPreview) -> Unit = {},
    onItemClick: (MetaPreview) -> Unit,
    onItemLongPress: (MetaPreview, Rect?) -> Unit = { _, _ -> },
    isItemWatched: (MetaPreview) -> Boolean = { false },
    windowResetKey: String? = null,
    onRowFocusChanged: (Boolean) -> Unit = {}
) {
    if (items.isEmpty()) return

    val itemIds = remember(items) { items.map { it.id } }
    listState.keepDetailRowWindow(
        itemIds = itemIds,
        lazyKeyAt = { index ->
            items.getOrNull(index)?.let { previewRowLazyKey(index, it.id, it.name) }
        },
        resetKey = windowResetKey
    )

    val firstItemFocusRequester = remember { FocusRequester() }
    val restoreFocusRequester = remember { FocusRequester() }
    val itemFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val lastFocusedRequester = remember(lastFocusedItemId, items, restoreItemId) {
        when {
            lastFocusedItemId == null -> firstItemFocusRequester
            lastFocusedItemId == restoreItemId -> restoreFocusRequester
            lastFocusedItemId == items.firstOrNull()?.id -> firstItemFocusRequester
            else -> itemFocusRequesters.getOrPut(lastFocusedItemId) { FocusRequester() }
        }
    }

    LaunchedEffect(items) {
        val validIds = items.mapTo(mutableSetOf()) { it.id }
        itemFocusRequesters.keys.retainAll(validIds)
    }

    val suppressRestoreScroll = !restoreItemId.isNullOrBlank()
    var restorePending by remember(restoreItemId) { mutableStateOf(suppressRestoreScroll) }
    var placedFocused by remember(restoreItemId) { mutableStateOf(false) }
    LaunchedEffect(restoreItemId) {
        if (restoreItemId.isNullOrBlank()) return@LaunchedEffect
        restoreFocusRequester.requestFocusAfterFrames(frames = 0)
    }
    val restoreNoScrollResponder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
            override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
        }
    }
    val restoreItemModifier = if (suppressRestoreScroll) {
        Modifier.bringIntoViewResponder(restoreNoScrollResponder)
    } else {
        Modifier
    }

    val layout = currentBigPictureDetailLayout()
    val cardStyle = remember(landscape, layout) {
        PosterCardStyle(
            width = layout.mediaDp(if (landscape) TvMediaRows.LANDSCAPE_WIDTH else TvMediaRows.POSTER_WIDTH),
            height = layout.mediaDp(if (landscape) TvMediaRows.LANDSCAPE_HEIGHT else TvMediaRows.POSTER_HEIGHT),
            cornerRadius = TvMediaRows.cardRadius(layout.mediaScale, wide = landscape),
            focusedBorderWidth = 0.dp,
            focusedScale = if (landscape) TvMediaRows.WIDE_FOCUS_SCALE else TvMediaRows.POSTER_FOCUS_SCALE
        )
    }

    TvMediaShelf(
        title = title,
        scale = layout.mediaScale,
        state = listState,
        cardWidth = cardStyle.width,
        bottomPadding = layout.dp(8),
        restoreFocus = false,
        enableHeldScroll = !restorePending,
        headerAlpha = headerAlpha,
        rowModifier = Modifier.detailRowNavigation()
            .then(if (sectionFocusRequester != null) Modifier.focusRequester(sectionFocusRequester) else Modifier)
            .onFocusChanged { onRowFocusChanged(it.hasFocus) }
            .focusRestorer {
                when {
                    restorePending -> restoreFocusRequester
                    blockDefaultRestore -> FocusRequester.Cancel
                    else -> lastFocusedRequester
                }
            }
            .focusGroup()
    ) {
        itemsIndexed(
            items = items,
            key = { index, item -> previewRowLazyKey(index, item.id, item.name) }
        ) { index, item ->
            val isRestoreTarget = item.id == restoreItemId
            val isFirstItem = index == 0
            val focusRequester = when {
                isRestoreTarget -> restoreFocusRequester
                isFirstItem -> firstItemFocusRequester
                else -> remember(item.id) { itemFocusRequesters.getOrPut(item.id) { FocusRequester() } }
            }

            Column(
                modifier = restoreItemModifier.then(
                    if (isRestoreTarget && suppressRestoreScroll) {
                        Modifier.onPlaced {
                            if (placedFocused) return@onPlaced
                            placedFocused = true
                            runCatching { focusRequester.requestFocus() }
                        }
                    } else {
                        Modifier
                    }
                )
            ) {
                CompositionLocalProvider(
                    LocalLandscapePosterMode provides landscape,
                    LocalAlwaysBackdropWithLogo provides true
                ) {
                    var cardCoordinates by remember(item.id) { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                    GridContentCard(
                        item = item.copy(posterShape = if (landscape) PosterShape.LANDSCAPE else PosterShape.POSTER),
                        onClick = { onItemClick(item) },
                        onLongPress = {
                            onItemLongPress(item, cardCoordinates?.takeIf { it.isAttached }?.boundsInWindow())
                        },
                        modifier = Modifier.bigPictureRailFocusTarget(focusRequester)
                            .onGloballyPositioned { cardCoordinates = it },
                        posterCardStyle = cardStyle,
                        showLabel = false,
                        showLogo = landscape,
                        shelfIndex = index,
                        imageCrossfade = false,
                        isWatched = isItemWatched(item),
                        upFocusRequester = upFocusRequester,
                        downFocusRequester = downFocusRequester,
                        onFocused = {
                            onLastFocusedItemIdChange(item.id)
                            onItemFocused(item)
                            if (isRestoreTarget && !restoreItemId.isNullOrBlank()) {
                                restorePending = false
                                onRestoreFocusHandled()
                            }
                        }
                    )
                }
            }
        }
    }
}
