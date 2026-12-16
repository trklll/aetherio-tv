package com.nuvio.tv.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSidebarFocusPolicyTest {
    @Test
    fun restoresFocusedHomeItemWhenSidebarCloses() {
        assertEquals(
            "series-row-item-7",
            resolveHomeFocusKeyAfterSidebarTransition(
                sidebarWasExpanded = true,
                sidebarExpanded = false,
                focusedKey = "series-row-item-7",
                currentRestoreKey = null
            )
        )
    }

    @Test
    fun keepsCurrentRestoreKeyWhenSidebarDidNotJustClose() {
        assertEquals(
            "existing-key",
            resolveHomeFocusKeyAfterSidebarTransition(
                sidebarWasExpanded = false,
                sidebarExpanded = false,
                focusedKey = "new-key",
                currentRestoreKey = "existing-key"
            )
        )
    }

    @Test
    fun preservesExistingRestoreKeyWhenThereIsNoFocusedItem() {
        assertEquals(
            "existing-key",
            resolveHomeFocusKeyAfterSidebarTransition(
                sidebarWasExpanded = true,
                sidebarExpanded = false,
                focusedKey = null,
                currentRestoreKey = "existing-key"
            )
        )
    }
}
