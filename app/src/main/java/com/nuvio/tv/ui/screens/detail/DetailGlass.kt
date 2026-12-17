package com.nuvio.tv.ui.screens.detail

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
    if (anchor == null) return this
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin = it.positionInWindow() }.drawWithContent {
        drawContent()
        val cutout = Path().apply {
            addRoundRect(RoundRect(anchor.translate(-origin), CornerRadius(14.dp.toPx())))
        }
        clipPath(cutout, ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.34f))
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
    Popup(
        popupPositionProvider = detailMenuPosition(layout, anchor),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        LaunchedEffect(firstItem) { firstItem.requestFocusAfterFrames() }
        Column(
            Modifier.width(layout.dp(454)).heightIn(max = layout.dp(700))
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
