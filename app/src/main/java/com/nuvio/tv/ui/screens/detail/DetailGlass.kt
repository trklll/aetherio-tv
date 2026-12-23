package com.nuvio.tv.ui.screens.detail

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nuvio.tv.ui.screens.player.playerGlassSurface
import com.nuvio.tv.ui.util.requireFreshSelectPress
import dev.chrisbanes.haze.HazeState

internal class DetailGlassOverlayRegistry {
    private val activeOverlayCount = mutableIntStateOf(0)
    var menuAnchor by mutableStateOf<Rect?>(null)

    val hasActiveOverlay: Boolean
        get() = activeOverlayCount.intValue > 0

    fun register() {
        activeOverlayCount.intValue += 1
    }

    fun unregister() {
        activeOverlayCount.intValue = (activeOverlayCount.intValue - 1).coerceAtLeast(0)
    }
}

internal val LocalDetailGlassHazeState = compositionLocalOf<HazeState?> { null }
internal val LocalDetailHeroHazeState = compositionLocalOf<HazeState?> { null }
internal val LocalDetailGlassOverlayRegistry = compositionLocalOf<DetailGlassOverlayRegistry?> { null }

@Composable
internal fun TrackDetailGlassOverlay() {
    val registry = LocalDetailGlassOverlayRegistry.current
    DisposableEffect(registry) {
        registry?.register()
        onDispose { registry?.unregister() }
    }
}

@Composable
internal fun Modifier.contextMenuScrim(anchor: Rect?): Modifier {
    var previousAnchor by remember { mutableStateOf<Rect?>(null) }
    SideEffect { if (anchor != null) previousAnchor = anchor }
    val shade = animateFloatAsState(
        targetValue = if (anchor != null) 0.34f else 0f,
        animationSpec = tween(if (anchor != null) 200 else 160, easing = FastOutSlowInEasing),
        label = "Context menu shade"
    )
    val cutoutBounds = anchor ?: previousAnchor ?: return this
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin = it.positionInWindow() }.drawWithContent {
        drawContent()
        if (shade.value <= 0f) return@drawWithContent
        val cutout = Path().apply {
            addRoundRect(RoundRect(cutoutBounds.translate(-origin), CornerRadius(14.dp.toPx())))
        }
        clipPath(cutout, ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = shade.value))
        }
    }
}

@Composable
internal fun DetailContextMenu(
    onDismiss: () -> Unit,
    firstItem: FocusRequester,
    hazeState: HazeState? = LocalDetailGlassHazeState.current,
    anchor: Rect? = null,
    content: @Composable () -> Unit
) {
    TrackDetailGlassOverlay()
    val registry = LocalDetailGlassOverlayRegistry.current
    DisposableEffect(registry, anchor) {
        registry?.menuAnchor = anchor
        onDispose { registry?.menuAnchor = null }
    }
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val widthDp = if (windowWidth > 0) windowWidth / LocalDensity.current.density
    else LocalConfiguration.current.screenWidthDp.toFloat()
    val layout = BigPictureDetailLayout(widthDp / 1920f)
    val shape = RoundedCornerShape(layout.dp(52))
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val originOnLeft = anchor?.let {
        val needed = with(LocalDensity.current) { layout.dp(490).toPx() }
        if (rtl) it.left < needed && windowWidth - it.right >= needed
        else windowWidth - it.right >= needed || it.left < needed
    } ?: !rtl
    var closing by remember { mutableStateOf(false) }
    val dismiss by rememberUpdatedState(onDismiss)
    Popup(
        popupPositionProvider = detailMenuPosition(layout, anchor),
        onDismissRequest = { closing = true },
        properties = PopupProperties(focusable = true)
    ) {
        var visible by remember { mutableStateOf(false) }
        val appearance = animateFloatAsState(
            if (visible && !closing) 1f else 0f,
            tween(if (closing) 170 else 260, easing = CubicBezierEasing(0.16f, 0.72f, 0.28f, 1f)),
            label = "Context menu reveal",
            finishedListener = { if (closing && it == 0f) dismiss() }
        )
        LaunchedEffect(closing) {
            if (closing && appearance.value == 0f) dismiss()
        }
        LaunchedEffect(firstItem) {
            visible = true
            firstItem.requestFocusAfterFrames()
        }
        Column(
            Modifier.width(layout.dp(454)).heightIn(max = layout.dp(700))
                .graphicsLayer {
                    alpha = appearance.value
                    val progress = appearance.value
                    transformOrigin = TransformOrigin(if (originOnLeft) 0f else 1f, 0f)
                    scaleX = 0.89f + 0.11f * progress
                    scaleY = scaleX
                    translationX = layout.dp(if (originOnLeft) -12 else 12).toPx() * (1f - progress)
                }
                .playerGlassSurface(
                    hazeState = hazeState,
                    shape = shape,
                    scale = layout.scale,
                    fallbackBackground = Color(0xF2262627)
                )
                .background(Color.Black.copy(alpha = 0.24f), shape)
                .requireFreshSelectPress()
                .padding(layout.dp(17))
                .verticalScroll(rememberScrollState())
        ) {
            CompositionLocalProvider(LocalBigPictureDetailLayout provides layout) {
                content()
            }
        }
    }
}
