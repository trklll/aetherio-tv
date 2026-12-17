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
import com.nuvio.tv.ui.components.contentRowTitleColor

internal const val BIG_PICTURE_GUTTER = 38.4f
internal const val BIG_PICTURE_POSTER_WIDTH = 260.4f
internal const val BIG_PICTURE_POSTER_HEIGHT = 391.2f

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BigPictureShelf(
    title: String,
    scale: Float,
    state: LazyListState = rememberLazyListState(),
    gap: Float = 21.6f,
    headingAlwaysBright: Boolean = false,
    subtitle: String? = null,
    compact: Boolean = false,
    horizontalBringIntoViewSpec: BringIntoViewSpec = LocalBringIntoViewSpec.current,
    modifier: Modifier = Modifier,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    var focused by remember { mutableStateOf(false) }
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
            fontSize = (24 * scale).sp,
            lineHeight = (29 * scale).sp,
            fontWeight = if (headingAlwaysBright) FontWeight.Bold else FontWeight.ExtraBold,
            modifier = Modifier
                .padding(horizontal = (BIG_PICTURE_GUTTER * scale).dp)
                .semantics { heading() }
        )
        if (subtitle != null) {
            Text(
                subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = (15.6f * scale).sp,
                modifier = Modifier.padding(horizontal = (BIG_PICTURE_GUTTER * scale).dp)
            )
        }
        CompositionLocalProvider(LocalBringIntoViewSpec provides horizontalBringIntoViewSpec) {
            NuvioLazyRow(
                state = state,
                contentPadding = PaddingValues(
                    start = (BIG_PICTURE_GUTTER * scale).dp,
                    end = (BIG_PICTURE_GUTTER * scale).dp,
                    top = ((if (compact) 20f else 31f) * scale).dp,
                    bottom = ((if (compact) 44f else 51f) * scale).dp
                ),
                horizontalArrangement = Arrangement.spacedBy((gap * scale).dp),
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
    cornerRadius: Float = if (accent != null) 21.6f else 14.4f,
    focusTitle: String? = null,
    keepFocusAppearance: Boolean = false,
    content: @Composable () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val highlighted = focused || keepFocusAppearance
    val focusScale by animateFloatAsState(
        targetValue = if (highlighted) (if (accent != null) 1.07f else 1.045f) else 1f,
        animationSpec = tween(180),
        label = "Big Picture card focus"
    )
    val shape = RoundedCornerShape((cornerRadius * scale).dp)
    val titleReveal by animateFloatAsState(
        targetValue = if (focused && !focusTitle.isNullOrBlank()) 1f else 0f,
        animationSpec = tween(if (focused) 250 else 200),
        label = "Big Picture focused poster title"
    )
    Column(Modifier.width(width)) {
        Box(
            modifier
                .size(width, height)
                .zIndex(if (highlighted) 1f else 0f)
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
                    .padding(top = (10 * scale).dp, start = (2 * scale).dp, end = (2 * scale).dp)
                    .graphicsLayer {
                        alpha = titleReveal
                        translationY = ((1f - titleReveal) * 8f * scale).dp.toPx()
                    }
            )
        }
    }
}
