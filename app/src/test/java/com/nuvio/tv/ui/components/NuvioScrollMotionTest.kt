package com.nuvio.tv.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NuvioScrollMotionTest {

    @Test
    fun `vertical focus scroll settles gradually without bouncing`() {
        val scrollSpec = NuvioScrollDefaults.smoothScrollSpec.scrollAnimationSpec
        assertTrue(scrollSpec is SpringSpec<*>)
        val spring = scrollSpec as SpringSpec<*>
        assertEquals(Spring.DampingRatioNoBouncy, spring.dampingRatio, 0f)
        assertEquals(110f, spring.stiffness, 0f)
    }
}
