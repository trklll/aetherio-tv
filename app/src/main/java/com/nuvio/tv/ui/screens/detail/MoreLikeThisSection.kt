package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.GridContentCard
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.PosterCardStyle

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun MoreLikeThisSection(
    items: List<MetaPreview>,
    listState: LazyListState,
    sourceLabel: String? = null,
    posterCardCornerRadius: Dp = NuvioTheme.spacing.md,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    sectionFocusRequester: FocusRequester? = null,
    restoreItemId: String? = null,
    restoreFocusToken: Int = 0,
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
    val cardStyle = remember(posterCardCornerRadius, layout) {
        PosterCardStyle(
            width = layout.mediaDp(TvMediaRows.POSTER_WIDTH),
            height = layout.mediaDp(TvMediaRows.POSTER_HEIGHT),
            cornerRadius = posterCardCornerRadius,
            focusedBorderWidth = 0.dp,
            focusedScale = TvMediaRows.POSTER_FOCUS_SCALE
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        NuvioLazyRow(
            state = listState,
            heldFocus = if (restorePending) null else { index ->
                val item = items.getOrNull(index)
                val requester = when {
                    item == null -> null
                    item.id == restoreItemId -> restoreFocusRequester
                    index == 0 -> firstItemFocusRequester
                    else -> itemFocusRequesters[item.id]
                }
                runCatching { requester?.requestFocus() == true }.getOrDefault(false)
            },
            modifier = Modifier
                .fillMaxWidth()
                .detailRowNavigation()
                .then(if (sectionFocusRequester != null) Modifier.focusRequester(sectionFocusRequester) else Modifier)
                .onFocusChanged { onRowFocusChanged(it.hasFocus) }
                .focusRestorer {
                    when {
                        restorePending -> restoreFocusRequester
                        blockDefaultRestore -> FocusRequester.Cancel
                        else -> lastFocusedRequester
                    }
                }
                .focusGroup(),
            contentPadding = PaddingValues(
                horizontal = layout.shelfGutter,
                vertical = cardStyle.height * ((cardStyle.focusedScale - 1f) / 2f) + layout.dp(4)
            ),
            horizontalArrangement = Arrangement.spacedBy(layout.shelfItemGap)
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
                    androidx.compose.runtime.CompositionLocalProvider(LocalLandscapePosterMode provides false) {
                        var cardCoordinates by remember(item.id) { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                        GridContentCard(
                            item = item.copy(posterShape = PosterShape.POSTER),
                            onClick = { onItemClick(item) },
                            onLongPress = {
                                onItemLongPress(item, cardCoordinates?.takeIf { it.isAttached }?.boundsInWindow())
                            },
                            modifier = Modifier.bigPictureRailFocusTarget(focusRequester)
                                .onGloballyPositioned { cardCoordinates = it },
                            posterCardStyle = cardStyle,
                            showLabel = false,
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

        sourceLabel
            ?.takeIf { it.isNotBlank() }
            ?.let { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = NuvioTheme.colors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(androidx.compose.ui.Alignment.End)
                        .padding(end = 10.dp, top = NuvioTheme.spacing.xxs, bottom = NuvioTheme.spacing.xxs)
                )
            }
    }
}
