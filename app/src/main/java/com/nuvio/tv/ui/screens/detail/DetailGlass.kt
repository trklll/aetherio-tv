package com.nuvio.tv.ui.screens.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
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
