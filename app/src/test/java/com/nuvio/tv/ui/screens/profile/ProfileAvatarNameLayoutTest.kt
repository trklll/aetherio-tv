package com.nuvio.tv.ui.screens.profile

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileAvatarNameLayoutTest {
    @Test
    fun `reserved name space stays constant while label animates with avatar focus`() {
        val avatarSize = 145.dp
        val unfocused = profileAvatarNameFocusLayout(avatarSize, 0f)
        val halfway = profileAvatarNameFocusLayout(avatarSize, 0.5f)
        val focused = profileAvatarNameFocusLayout(avatarSize, 1f)

        assertEquals(unfocused.reservedSpace.value, halfway.reservedSpace.value, 0.001f)
        assertEquals(unfocused.reservedSpace.value, focused.reservedSpace.value, 0.001f)
        assertEquals(-unfocused.reservedSpace.value, unfocused.translationY.value, 0.001f)
        assertEquals(-unfocused.reservedSpace.value / 2f, halfway.translationY.value, 0.001f)
        assertEquals(0f, focused.translationY.value, 0.001f)
    }
}
