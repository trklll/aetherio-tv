package com.nuvio.tv.ui.theme

import androidx.compose.animation.core.SnapSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NuvioQualityPolicyTest {

    @Test
    fun `low ram devices always resolve to low`() {
        assertEquals(NuvioQuality.Low, NuvioQualityPolicy.resolveDefault(isLowRamDevice = true, sdkInt = 34))
    }

    @Test
    fun `blur availability gates the medium tier`() {
        assertEquals(NuvioQuality.Low, NuvioQualityPolicy.resolveDefault(isLowRamDevice = false, sdkInt = 30))
        assertEquals(NuvioQuality.Medium, NuvioQualityPolicy.resolveDefault(isLowRamDevice = false, sdkInt = 31))
        assertEquals(NuvioQuality.Medium, NuvioQualityPolicy.resolveDefault(isLowRamDevice = false, sdkInt = 32))
    }

    @Test
    fun `modern devices get the high tier`() {
        assertEquals(NuvioQuality.High, NuvioQualityPolicy.resolveDefault(isLowRamDevice = false, sdkInt = 33))
        assertEquals(NuvioQuality.High, NuvioQualityPolicy.resolveDefault(isLowRamDevice = false, sdkInt = 36))
    }

    @Test
    fun `quality resolution is monotonic in api level`() {
        val tiers = listOf(28, 31, 33).map { NuvioQualityPolicy.resolveDefault(false, it) }
        assertEquals(listOf(NuvioQuality.Low, NuvioQuality.Medium, NuvioQuality.High), tiers)
    }
}

class NuvioMaterialTest {

    @Test
    fun `regular material blurs and dithers on the high tier`() {
        val resolved = NuvioMaterials.resolve(
            level = NuvioMaterialLevel.Regular,
            tone = NuvioMaterialTone.Dark,
            quality = NuvioQuality.High,
            blurSupported = true,
            reducedTransparency = false,
        )
        assertTrue(resolved.hasBlur)
        assertEquals(NuvioMaterials.spec(NuvioMaterialLevel.Regular, NuvioMaterialTone.Dark).highBlur, resolved.blurRadius)
        assertTrue(resolved.dithers)
        assertNull(resolved.opaqueFallback)
    }

    @Test
    fun `medium tier uses the reduced blur and no dither`() {
        val resolved = NuvioMaterials.resolve(
            level = NuvioMaterialLevel.Regular,
            tone = NuvioMaterialTone.Dark,
            quality = NuvioQuality.Medium,
            blurSupported = true,
            reducedTransparency = false,
        )
        assertEquals(NuvioMaterials.spec(NuvioMaterialLevel.Regular, NuvioMaterialTone.Dark).mediumBlur, resolved.blurRadius)
        assertFalse(resolved.dithers)
    }

    @Test
    fun `unsupported blur collapses to the opaque fallback`() {
        val resolved = NuvioMaterials.resolve(
            level = NuvioMaterialLevel.UltraThin,
            tone = NuvioMaterialTone.Dark,
            quality = NuvioQuality.High,
            blurSupported = false,
            reducedTransparency = false,
        )
        assertFalse(resolved.hasBlur)
        assertFalse(resolved.dithers)
        assertNotNull(resolved.opaqueFallback)
        assertEquals(resolved.tint, resolved.opaqueFallback)
    }

    @Test
    fun `low tier and reduced transparency share the fallback path`() {
        listOf(
            NuvioMaterials.resolve(NuvioMaterialLevel.Thick, NuvioMaterialTone.Dark, NuvioQuality.Low, true, false),
            NuvioMaterials.resolve(NuvioMaterialLevel.Thick, NuvioMaterialTone.Dark, NuvioQuality.High, true, true),
        ).forEach { resolved ->
            assertFalse(resolved.hasBlur)
            assertFalse(resolved.dithers)
            assertEquals(NuvioMaterials.spec(NuvioMaterialLevel.Thick, NuvioMaterialTone.Dark).fallback, resolved.tint)
        }
    }

    @Test
    fun `ultra thick material never dithers even on high`() {
        val resolved = NuvioMaterials.resolve(
            level = NuvioMaterialLevel.UltraThick,
            tone = NuvioMaterialTone.Dark,
            quality = NuvioQuality.High,
            blurSupported = true,
            reducedTransparency = false,
        )
        assertTrue(resolved.hasBlur)
        assertFalse(resolved.dithers)
    }
}

class NuvioMotionTokensTest {

    @Test
    fun `focus in is faster than focus out`() {
        assertTrue(NuvioInteractions.FOCUS_IN_MILLIS < NuvioInteractions.FOCUS_OUT_MILLIS)
    }

    @Test
    fun `menu show is slower than its dismissal`() {
        assertTrue(NuvioInteractions.MENU_SHOW_MILLIS > NuvioInteractions.MENU_HIDE_MILLIS)
    }

    @Test
    fun `spring presets stay within their documented damping bands`() {
        assertEquals(1.22f, NuvioSprings.Standard.dampingRatio, 0f)
        assertEquals(1.00f, NuvioSprings.Slow.dampingRatio, 0f)
        assertEquals(0.95f, NuvioSprings.Menu.dampingRatio, 0f)
        assertEquals(0.99f, NuvioSprings.Drawer.dampingRatio, 0f)
        assertEquals(18.5f, NuvioSprings.Sidebar.dampingRatio, 0f)
    }

    @Test
    fun `disabled motion snaps instead of animating`() {
        val spec = NuvioSprings.animation<Float>(NuvioSpringPreset.Standard, enabled = false)
        assertTrue(spec is SnapSpec<*>)
    }

    @Test
    fun `every preset is retrievable through the enum`() {
        NuvioSpringPreset.values().forEach { preset ->
            assertNotNull(NuvioSprings.of(preset))
        }
    }
}

class NuvioFocusModelTest {

    @Test
    fun `card focus models reuse the component token scales`() {
        assertEquals(NuvioComponents.tokens.posterCard.focusedScale, NuvioFocusModels.Poster.zoom, 0f)
        assertEquals(NuvioComponents.tokens.backdropCard.focusedScale, NuvioFocusModels.Backdrop.zoom, 0f)
        assertEquals(NuvioComponents.tokens.collectionCard.focusedScale, NuvioFocusModels.Collection.zoom, 0f)
        assertEquals(NuvioComponents.tokens.continueWatchingCard.focusedScale, NuvioFocusModels.ContinueWatching.zoom, 0f)
        assertEquals(NuvioComponents.tokens.episodeCard.focusedScale, NuvioFocusModels.Episode.zoom, 0f)
    }

    @Test
    fun `focus models never shrink the surface`() {
        listOf(
            NuvioFocusModels.Poster,
            NuvioFocusModels.Backdrop,
            NuvioFocusModels.Collection,
            NuvioFocusModels.ContinueWatching,
            NuvioFocusModels.Episode,
        ).forEach { model ->
            assertTrue(model.zoom >= 1f)
            assertTrue(model.focusedElevation >= model.idleElevation)
        }
    }

    @Test
    fun `hover candidate is a fraction of the focused state`() {
        assertTrue(NuvioFocusModels.Default.candidateFraction in 0f..1f)
    }
}
