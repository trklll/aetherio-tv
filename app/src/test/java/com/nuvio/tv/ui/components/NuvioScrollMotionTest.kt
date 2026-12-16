package com.nuvio.tv.ui.components

import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NuvioScrollMotionTest {

    @Test
    fun `bring into view uses a longer decelerating tween for smoother travel`() {
        val scrollSpec = NuvioScrollDefaults.smoothScrollSpec.scrollAnimationSpec

        assertTrue(scrollSpec is TweenSpec<*>)
        val tweenSpec = scrollSpec as TweenSpec<*>
        assertEquals(320, tweenSpec.durationMillis)
        assertTrue(tweenSpec.easing.transform(0.75f) > 0.75f)
    }
}
