package com.nuvio.tv.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Immutable

/**
 * Named spring presets.
 *
 * [dampingRatio] is the physical damping ratio (zeta) and maps directly onto Compose's
 * `spring(dampingRatio = ...)`. [stiffness] is preserved from the preset it was derived
 * from; Compose normalizes mass to 1.
 */
@Immutable
data class NuvioSpringSpec(
    val name: String,
    val dampingRatio: Float,
    val stiffness: Float,
)

enum class NuvioSpringPreset { Standard, Slow, Menu, Drawer, Sidebar }

object NuvioSprings {
    val Standard = NuvioSpringSpec("standard", dampingRatio = 1.22f, stiffness = 150f)
    val Slow = NuvioSpringSpec("slow", dampingRatio = 1.00f, stiffness = 100f)
    val Menu = NuvioSpringSpec("menu", dampingRatio = 0.95f, stiffness = 250f)
    val Drawer = NuvioSpringSpec("drawer", dampingRatio = 0.99f, stiffness = 280f)

    /** Heavily overdamped glide used for large navigation surfaces. */
    val Sidebar = NuvioSpringSpec("sidebar", dampingRatio = 18.5f, stiffness = 25f)

    fun of(preset: NuvioSpringPreset): NuvioSpringSpec = when (preset) {
        NuvioSpringPreset.Standard -> Standard
        NuvioSpringPreset.Slow -> Slow
        NuvioSpringPreset.Menu -> Menu
        NuvioSpringPreset.Drawer -> Drawer
        NuvioSpringPreset.Sidebar -> Sidebar
    }

    fun <T> animation(preset: NuvioSpringPreset, enabled: Boolean = true): AnimationSpec<T> {
        if (!enabled) return snap()
        val spec = of(preset)
        return spring(
            dampingRatio = spec.dampingRatio,
            stiffness = spec.stiffness,
        )
    }
}

/** Interaction durations shared by focus, menus and overlays. */
object NuvioInteractions {
    const val FOCUS_IN_MILLIS = 100
    const val FOCUS_OUT_MILLIS = 200
    const val DWELL_GROW_MILLIS = 150
    const val DWELL_SHRINK_MILLIS = 150
    const val DWELL_RELEASE_DELAY_MILLIS = 100
    const val MENU_SHOW_MILLIS = 380
    const val MENU_HIDE_MILLIS = 210
    const val HERO_ZOOM_MILLIS = 300
    const val CHEVRON_MILLIS = 300
    const val TRAILER_IN_MILLIS = 500
    const val TRAILER_OUT_MILLIS = 400
    const val ARTWORK_DELAY_MILLIS = 2_500L
    const val MIN_LOADING_MILLIS = 300L
    const val PAGE_SCROLL_STEP_FRACTION = 0.30f
}