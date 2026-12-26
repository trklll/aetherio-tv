package com.nuvio.tv.ui.screens.profile

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileAvatarNameLayoutTest {
    @Test
    fun `reserved name space stays constant while label animates with avatar focus`() {
        val avatarSize = 145.dp
        val baseGap = 22.dp
        val unfocused = profileAvatarNameFocusLayout(avatarSize, baseGap, 0f)
        val halfway = profileAvatarNameFocusLayout(avatarSize, baseGap, 0.5f)
        val focused = profileAvatarNameFocusLayout(avatarSize, baseGap, 1f)

        assertEquals(unfocused.reservedSpace.value, halfway.reservedSpace.value, 0.001f)
        assertEquals(unfocused.reservedSpace.value, focused.reservedSpace.value, 0.001f)
        val focusGap = avatarSize.value * 0.135f
        assertEquals(baseGap.value + focusGap, unfocused.reservedSpace.value, 0.001f)
        assertEquals(-focusGap, unfocused.translationY.value, 0.001f)
        assertEquals(-focusGap / 2f, halfway.translationY.value, 0.001f)
        assertEquals(0f, focused.translationY.value, 0.001f)
    }
}
