package com.nuvio.tv.ui.screens.detail

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class BigPictureDetailLayoutTest {
    @Test
    fun `movie hero uses the same height as series so its first detail row peeks below`() {
        val layout = BigPictureDetailLayout(scale = 0.6f)
        val viewportHeight = 540.dp

        assertEquals(488.7f, layout.heroHeight(viewportHeight).value, 0.01f)
    }
}
