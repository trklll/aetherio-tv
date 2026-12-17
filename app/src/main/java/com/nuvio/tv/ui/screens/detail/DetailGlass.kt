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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nuvio.tv.ui.screens.player.playerGlassSurface
import dev.chrisbanes.haze.HazeState

internal class DetailGlassOverlayRegistry {
    private val activeOverlayCount = mutableIntStateOf(0)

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
internal fun DetailContextMenu(
    onDismiss: () -> Unit,
    firstItem: FocusRequester,
    hazeState: HazeState? = LocalDetailGlassHazeState.current,
    content: @Composable () -> Unit
) {
    TrackDetailGlassOverlay()
    val layout = currentBigPictureDetailLayout()
    val shape = RoundedCornerShape(layout.dp(16))
    Popup(
        popupPositionProvider = detailMenuPosition(),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        LaunchedEffect(firstItem) { firstItem.requestFocusAfterFrames() }
        Column(
            Modifier.width(layout.dp(300)).heightIn(max = layout.dp(450))
                .playerGlassSurface(
                    hazeState = hazeState,
                    shape = shape,
                    scale = layout.scale,
                    fallbackBackground = Color(0xF2262627)
                )
                .background(Color.Black.copy(alpha = 0.12f), shape)
                .padding(layout.dp(8))
                .verticalScroll(rememberScrollState())
        ) {
            content()
        }
    }
}
