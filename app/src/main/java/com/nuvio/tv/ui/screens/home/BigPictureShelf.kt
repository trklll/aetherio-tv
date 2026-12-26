package com.nuvio.tv.ui.screens.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.PrefetchDetailArtwork
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.components.contentRowTitleColor
import kotlinx.coroutines.delay

internal const val BIG_PICTURE_GUTTER = 38.4f

internal fun bigPictureShelfBottomPadding(scale: Float, landscape: Boolean): Dp =
    if (landscape) (51f * scale).dp else TvMediaRows.dp(TvMediaRows.ROW_GAP, scale)

/** A fixed-width Home shelf advances by whole card slots, including at its trailing edge. */
internal data class HomeShelfGrid(val viewportWidth: Dp, val cardSize: DpSize)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BigPictureShelf(
    title: String,
    scale: Float,
    state: LazyListState = rememberLazyListState(),
    preserveLandscapeGeometry: Boolean = false,
    landscapeGap: Float = 33.6f,
    headingAlwaysBright: Boolean = false,
    subtitle: String? = null,
    horizontalBringIntoViewSpec: BringIntoViewSpec = LocalBringIntoViewSpec.current,
    homeGrid: HomeShelfGrid? = null,
    heldFocus: ((Int) -> Boolean)? = null,
    modifier: Modifier = Modifier,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val titleLift by animateFloatAsState(
        if (focused && !preserveLandscapeGeometry) 20f else 0f,
        tween(180), label = "Shelf title focus"
    )
    val inset = if (preserveLandscapeGeometry) (BIG_PICTURE_GUTTER * scale).dp
        else TvMediaRows.dp(TvMediaRows.GUTTER, scale)
    val gap = if (preserveLandscapeGeometry) (landscapeGap * scale).dp
        else TvMediaRows.dp(TvMediaRows.CARD_GAP, scale)
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val endInset = remember(homeGrid, density, inset, gap) {
        if (homeGrid == null) inset else with(density) {
            val viewport = homeGrid.viewportWidth.roundToPx()
            val cardWidth = homeGrid.cardSize.width.roundToPx()
            val start = inset.roundToPx()
            val step = (cardWidth + gap.roundToPx()).coerceAtLeast(1)
            val lastSlot = start + ((viewport - 2 * start - cardWidth).coerceAtLeast(0) / step) * step
            (viewport - lastSlot - cardWidth).coerceAtLeast(start).toDp()
        }
    }
    val rowSpec = remember(homeGrid, density, inset, endInset, rtl, horizontalBringIntoViewSpec) {
        if (homeGrid == null) horizontalBringIntoViewSpec else with(density) {
            val start = inset.roundToPx()
            val end = endInset.roundToPx()
            val cardWidth = homeGrid.cardSize.width.roundToPx()
            val left = if (rtl) end else start
            val right = if (rtl) start else end
            object : BringIntoViewSpec by horizontalBringIntoViewSpec {
                override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                    val firstCenter = left + cardWidth / 2f
                    val lastCenter = containerSize - right - cardWidth / 2f
                    if (lastCenter < firstCenter) {
                        return horizontalBringIntoViewSpec.calculateScrollDistance(offset, size, containerSize)
                    }
                    val center = offset + size / 2f
                    return center - center.coerceIn(firstCenter, lastCenter)
                }
            }
        }
    }
    Column(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.hasFocus }
            .then(if (homeGrid == null) Modifier.focusRestorer() else Modifier)
            .focusGroup()
    ) {
        Text(
            title,
            color = contentRowTitleColor(focused),
            fontSize = if (preserveLandscapeGeometry) (24 * scale).sp else TvMediaRows.sp(32f, scale),
            lineHeight = if (preserveLandscapeGeometry) (29 * scale).sp else TvMediaRows.sp(38f, scale),
            fontWeight = if (headingAlwaysBright) FontWeight.Bold else FontWeight.ExtraBold,
            modifier = Modifier
                .padding(horizontal = inset)
                .graphicsLayer { translationY = -TvMediaRows.dp(titleLift, scale).toPx() }
                .semantics { heading() }
        )
        if (subtitle != null) {
            Text(
                subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = (15.6f * scale).sp,
                modifier = Modifier.padding(horizontal = inset)
            )
        }
        CompositionLocalProvider(LocalBringIntoViewSpec provides rowSpec) {
            NuvioLazyRow(
                state = state,
                contentPadding = PaddingValues(
                    start = inset,
                    end = endInset,
                    top = if (preserveLandscapeGeometry) (31f * scale).dp else TvMediaRows.dp(TvMediaRows.HEADING_GAP, scale),
                    bottom = bigPictureShelfBottomPadding(scale, preserveLandscapeGeometry)
                ),
                horizontalArrangement = Arrangement.spacedBy(gap),
                heldFocus = heldFocus,
                content = content
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BigPictureCard(
    width: Dp,
    height: Dp,
    scale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocused: () -> Unit = {},
    accent: Color? = null,
    cornerRadius: Dp = TvMediaRows.dp(TvMediaRows.CARD_RADIUS, scale),
    focusedScale: Float = if (width > height) TvMediaRows.LANDSCAPE_FOCUS_SCALE else TvMediaRows.POSTER_FOCUS_SCALE,
    keepFocusAppearance: Boolean = false,
    showBorder: Boolean = true,
    onContextMenu: ((Rect?) -> Unit)? = null,
    stableFocusBounds: Boolean = false,
    prefetchArtwork: String? = null,
    onFocusSettled: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    if (prefetchArtwork != null) {
        PrefetchDetailArtwork(prefetchArtwork, focused)
    }
    if (onFocusSettled != null) {
        val onSettled by rememberUpdatedState(onFocusSettled)
        LaunchedEffect(focused) {
            if (focused) {
                delay(180)
                onSettled()
            }
        }
    }
    val highlighted = focused || keepFocusAppearance
    val focusScale by animateFloatAsState(
        targetValue = if (highlighted) focusedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "Big Picture card focus"
    )
    val shape = RoundedCornerShape(cornerRadius)
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    val interaction = Modifier
        .onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) onFocused()
        }
        .combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = onClick,
            onLongClick = onContextMenu?.let { open -> { open(cardBounds) } } ?: onLongClick
        )
    Column(Modifier.width(width).zIndex(if (highlighted) 1f else 0f)) {
        Box(
            modifier
                .size(width, height)
                // Home scrolls layout slots; only the artwork should grow when focus moves.
                .then(if (stableFocusBounds) interaction else Modifier)
                .graphicsLayer {
                    scaleX = focusScale
                    scaleY = focusScale
                    translationY = if (focused && accent != null) -(3 * scale).dp.toPx() else 0f
                }
                .then(
                    if (onContextMenu == null) Modifier
                    else Modifier.onGloballyPositioned { cardBounds = it.boundsInWindow() }
                )
                .clip(shape)
                .background(Color(0xFF15171D))
                .then(if (stableFocusBounds) Modifier else interaction),
            contentAlignment = Alignment.Center
        ) {
            content()
            if (showBorder && !highlighted) {
                Box(
                    Modifier.fillMaxSize().border(
                        (scale * 1.2f).dp,
                        Color.White.copy(alpha = 0.14f),
                        shape
                    )
                )
            }
        }
    }
}
