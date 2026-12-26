package com.nuvio.tv.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

internal const val BIG_PICTURE_GUTTER = 38.4f

internal fun mediaShelfBottomPadding(scale: Float, landscape: Boolean): Dp =
    TvMediaRows.dp(TvMediaRows.ROW_GAP * (if (landscape) 0.82f else 1f), scale)

private val LocalShelfCardRequesters = staticCompositionLocalOf<MutableMap<Int, FocusRequester>?> { null }
internal val LocalShelfCardFocusBoundsReporter =
    staticCompositionLocalOf<((Rect?, Float, Float) -> Unit)?> { null }
private val tvMediaFocusSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)

private data class ShelfCardFocusGeometry(
    val bounds: Rect,
    val focusedScale: Float,
    val translationY: Float
)

internal fun mediaShelfPosterOverlapsHeading(
    headingBounds: Rect,
    posterBounds: Rect,
    focusedScale: Float,
    translationY: Float = 0f
): Boolean = mediaShelfPosterHeadingLift(headingBounds, posterBounds, focusedScale, translationY) > 0f

internal fun mediaShelfPosterHeadingLift(
    headingBounds: Rect,
    posterBounds: Rect,
    focusedScale: Float,
    translationY: Float = 0f
): Float {
    if (focusedScale <= 1f) return 0f
    val centerX = posterBounds.center.x
    val centerY = posterBounds.center.y + translationY
    val expanded = Rect(
        left = centerX - posterBounds.width * focusedScale / 2f,
        top = centerY - posterBounds.height * focusedScale / 2f,
        right = centerX + posterBounds.width * focusedScale / 2f,
        bottom = centerY + posterBounds.height * focusedScale / 2f
    )
    val expandedIntersects = expanded.left < headingBounds.right && expanded.right > headingBounds.left &&
        expanded.top < headingBounds.bottom && expanded.bottom > headingBounds.top
    val unscaledIntersects = posterBounds.left < headingBounds.right && posterBounds.right > headingBounds.left &&
        posterBounds.top < headingBounds.bottom && posterBounds.bottom > headingBounds.top
    if (!expandedIntersects || unscaledIntersects) return 0f
    return (headingBounds.bottom - expanded.top).coerceAtLeast(0f)
}

@Composable
internal fun mediaCardFocusScale(focused: Boolean, focusedScale: Float) =
    animateFloatAsState(if (focused) focusedScale else 1f, tvMediaFocusSpring, label = "Media card focus")

/** Gives held scrolling a landing target without replacing a screen's Back/entry requester. */
@Composable
internal fun Modifier.mediaShelfFocus(index: Int): Modifier {
    val requesters = LocalShelfCardRequesters.current ?: return this
    val requester = remember { FocusRequester() }
    DisposableEffect(requesters, index, requester) {
        requesters[index] = requester
        onDispose { requesters.remove(index, requester) }
    }
    return focusRequester(requester)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TvMediaShelf(
    title: String?,
    scale: Float,
    state: LazyListState = rememberLazyListState(),
    preserveLandscapeGeometry: Boolean = false,
    landscapeGap: Float = TvMediaRows.WIDE_CARD_GAP,
    subtitle: String? = null,
    horizontalBringIntoViewSpec: BringIntoViewSpec = LocalBringIntoViewSpec.current,
    cardWidth: Dp? = null,
    startInset: Dp = if (preserveLandscapeGeometry) (BIG_PICTURE_GUTTER * scale).dp
        else TvMediaRows.dp(TvMediaRows.GUTTER, scale),
    topPadding: Dp = if (preserveLandscapeGeometry) (31f * scale).dp
        else TvMediaRows.dp(TvMediaRows.HEADING_GAP, scale),
    bottomPadding: Dp = mediaShelfBottomPadding(scale, preserveLandscapeGeometry),
    restoreFocus: Boolean = true,
    enableHeldScroll: Boolean = true,
    heldFocus: ((Int) -> Boolean)? = null,
    headerAlpha: () -> Float = { 1f },
    modifier: Modifier = Modifier,
    rowModifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var heldScrolling by remember { mutableStateOf(false) }
    var headingBounds by remember { mutableStateOf<Rect?>(null) }
    var focusedCardGeometry by remember { mutableStateOf<ShelfCardFocusGeometry?>(null) }
    val reportFocusedCardBounds = remember {
        { bounds: Rect?, focusedScale: Float, translationY: Float ->
            focusedCardGeometry = bounds?.let { ShelfCardFocusGeometry(it, focusedScale, translationY) }
        }
    }
    val requesters = remember(state) { mutableMapOf<Int, FocusRequester>() }
    val gap = TvMediaRows.dp(if (preserveLandscapeGeometry) landscapeGap else TvMediaRows.CARD_GAP, scale)
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .onFocusChanged {
                focused = it.hasFocus
                if (!it.hasFocus) focusedCardGeometry = null
            }
            .then(if (restoreFocus) Modifier.focusRestorer() else Modifier)
            .focusGroup()
    ) {
        val viewportWidth = maxWidth
        val endInset = remember(cardWidth, viewportWidth, density, startInset, gap) {
            if (cardWidth == null || viewportWidth == Dp.Infinity) startInset else with(density) {
                val viewport = viewportWidth.roundToPx()
                val width = cardWidth.roundToPx()
                val start = startInset.roundToPx()
                val step = (width + gap.roundToPx()).coerceAtLeast(1)
                val lastSlot = start + ((viewport - 2 * start - width).coerceAtLeast(0) / step) * step
                (viewport - lastSlot - width).coerceAtLeast(start).toDp()
            }
        }
        val rowSpec = remember(cardWidth, density, startInset, endInset, rtl, horizontalBringIntoViewSpec) {
            if (cardWidth == null) horizontalBringIntoViewSpec else with(density) {
                val start = startInset.roundToPx()
                val end = endInset.roundToPx()
                val halfWidth = cardWidth.roundToPx() / 2f
                val left = if (rtl) end else start
                val right = if (rtl) start else end
                object : BringIntoViewSpec by horizontalBringIntoViewSpec {
                    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                        val firstCenter = left + halfWidth
                        val lastCenter = containerSize - right - halfWidth
                        if (lastCenter < firstCenter) {
                            return horizontalBringIntoViewSpec.calculateScrollDistance(offset, size, containerSize)
                        }
                        val center = offset + size / 2f
                        return center - center.coerceIn(firstCenter, lastCenter)
                    }
                }
            }
        }
        Column {
            if (!title.isNullOrBlank()) {
                val headingLiftPx = focusedCardGeometry?.let { geometry ->
                    headingBounds?.let { header ->
                        mediaShelfPosterHeadingLift(
                            header, geometry.bounds, geometry.focusedScale, geometry.translationY
                        )
                    }
                } ?: 0f
                TvMediaShelfHeading(
                    title = title,
                    scale = scale,
                    focused = focused || heldScrolling,
                    modifier = Modifier.padding(horizontal = startInset).onGloballyPositioned {
                        headingBounds = it.boundsInWindow()
                    },
                    subtitle = subtitle,
                    headerAlpha = headerAlpha,
                    shouldLift = headingLiftPx > 0f,
                    focusLiftPx = headingLiftPx
                )
            }
            CompositionLocalProvider(
                LocalBringIntoViewSpec provides rowSpec,
                LocalKeepShelfFocusInsidePadding provides false,
                LocalShelfCardRequesters provides requesters,
                LocalShelfCardFocusBoundsReporter provides reportFocusedCardBounds
            ) {
                NuvioLazyRow(
                    modifier = rowModifier.fillMaxWidth(),
                    state = state,
                    contentPadding = PaddingValues(start = startInset, end = endInset, top = topPadding, bottom = bottomPadding),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    heldFocus = if (!enableHeldScroll) null else heldFocus ?: { index ->
                        runCatching { requesters[index]?.requestFocus() == true }.getOrDefault(false)
                    },
                    onHeldScrollChanged = { heldScrolling = it },
                    content = content
                )
            }
        }
    }
}

@Composable
internal fun Modifier.mediaShelfHeadingMotion(
    scale: Float,
    focused: Boolean,
    headerAlpha: () -> Float = { 1f },
    focusLiftPx: Float? = null
): Modifier {
    val density = LocalDensity.current
    val defaultLiftPx = with(density) { TvMediaRows.dp(TvMediaRows.HEADING_FOCUS_LIFT, scale).toPx() }
    // The heading rises only as far as the focused artwork actually overlaps it.
    val lift by animateFloatAsState(
        focusLiftPx ?: if (focused) defaultLiftPx else 0f,
        tvMediaFocusSpring,
        label = "Media shelf heading lift"
    )
    return graphicsLayer {
        translationY = -lift
        alpha = headerAlpha()
    }
}

@Composable
internal fun TvMediaShelfHeading(
    title: String,
    scale: Float,
    focused: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerAlpha: () -> Float = { 1f },
    shouldLift: Boolean = focused,
    focusLiftPx: Float? = null
) {
    Column(modifier.mediaShelfHeadingMotion(scale, shouldLift, headerAlpha, focusLiftPx)) {
        Text(
            title, color = contentRowTitleColor(focused),
            fontSize = TvMediaRows.sp(TvMediaRows.HEADING_SIZE, scale),
            lineHeight = TvMediaRows.sp(TvMediaRows.HEADING_LINE_HEIGHT, scale),
            fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() }
        )
        if (subtitle != null) {
            Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = (15.6f * scale).sp)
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
    cornerRadius: Dp = TvMediaRows.cardRadius(scale, wide = width > height),
    focusedScale: Float = if (width > height) TvMediaRows.WIDE_FOCUS_SCALE else TvMediaRows.POSTER_FOCUS_SCALE,
    keepFocusAppearance: Boolean = false,
    showBorder: Boolean = true,
    onContextMenu: ((Rect?) -> Unit)? = null,
    prefetchArtwork: String? = null,
    onFocusSettled: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val focusBoundsReporter = LocalShelfCardFocusBoundsReporter.current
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
    val focusScale by mediaCardFocusScale(highlighted, focusedScale)
    val shape = RoundedCornerShape(cornerRadius)
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    var unscaledCardBounds by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current
    val focusedTranslationY = if (accent != null) with(density) { -(3 * scale).dp.toPx() } else 0f
    val interaction = Modifier
        .onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) {
                onFocused()
                unscaledCardBounds?.let { bounds ->
                    focusBoundsReporter?.invoke(bounds, focusedScale, focusedTranslationY)
                }
            } else {
                focusBoundsReporter?.invoke(null, 1f, 0f)
            }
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
                // Scroll layout slots; only the artwork should grow when focus moves.
                .then(interaction)
                .then(
                    if (focusBoundsReporter == null) Modifier
                    else Modifier.onGloballyPositioned {
                        unscaledCardBounds = it.boundsInWindow()
                        if (focused) {
                            focusBoundsReporter(unscaledCardBounds, focusedScale, focusedTranslationY)
                        }
                    }
                )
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
                .background(Color(0xFF15171D)),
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
