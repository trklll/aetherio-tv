package com.nuvio.tv.ui.screens.home

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.components.contentRowTitleColor

internal const val BIG_PICTURE_GUTTER = 38.4f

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
    Column(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.hasFocus }
            .focusRestorer()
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
        CompositionLocalProvider(LocalBringIntoViewSpec provides horizontalBringIntoViewSpec) {
            NuvioLazyRow(
                state = state,
                contentPadding = PaddingValues(
                    start = inset,
                    end = inset,
                    top = if (preserveLandscapeGeometry) (31f * scale).dp else TvMediaRows.dp(TvMediaRows.HEADING_GAP, scale),
                    bottom = if (preserveLandscapeGeometry) (51f * scale).dp else TvMediaRows.dp(TvMediaRows.ROW_GAP, scale)
                ),
                horizontalArrangement = Arrangement.spacedBy(
                    if (preserveLandscapeGeometry) (landscapeGap * scale).dp else TvMediaRows.dp(TvMediaRows.CARD_GAP, scale)
                ),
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
    focusTitle: String? = null,
    keepFocusAppearance: Boolean = false,
    content: @Composable () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val highlighted = focused || keepFocusAppearance
    val focusScale by animateFloatAsState(
        targetValue = if (highlighted) focusedScale else 1f,
        animationSpec = tween(180),
        label = "Big Picture card focus"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val titleReveal by animateFloatAsState(
        targetValue = if (focused && !focusTitle.isNullOrBlank()) 1f else 0f,
        animationSpec = tween(if (focused) 250 else 200),
        label = "Big Picture focused poster title"
    )
    Column(Modifier.width(width).zIndex(if (highlighted) 1f else 0f)) {
        Box(
            modifier
                .size(width, height)
                .graphicsLayer {
                    scaleX = focusScale
                    scaleY = focusScale
                    translationY = if (focused && accent != null) -(3 * scale).dp.toPx() else 0f
                }
                .clip(shape)
                .background(Color(0xFF15171D))
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) onFocused()
                }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            contentAlignment = Alignment.Center
        ) {
            content()
            Box(
                Modifier.fillMaxSize().border(
                    (scale * if (highlighted) 2f else 1.2f).dp,
                    if (highlighted) Color.Transparent else Color.White.copy(alpha = 0.14f),
                    shape
                )
            )
        }
        if (!focusTitle.isNullOrBlank()) {
            Text(
                text = focusTitle,
                color = Color.White,
                fontSize = (20 * scale).sp,
                lineHeight = (24 * scale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
                    .layout { measurable, constraints ->
                        // The title uses the shelf's bottom space without changing its row pitch.
                        val title = measurable.measure(constraints.copy(minHeight = 0))
                        val focusOverhang = height.toPx() * (focusedScale - 1f) / 2f
                        layout(title.width, 0) { title.placeRelative(0, focusOverhang.toInt()) }
                    }
                    .padding(top = (6 * scale).dp, start = (2 * scale).dp, end = (2 * scale).dp)
                    .graphicsLayer {
                        alpha = titleReveal
                        translationY = ((1f - titleReveal) * 8f * scale).dp.toPx()
                    }
            )
        }
    }
}
