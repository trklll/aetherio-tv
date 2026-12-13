package com.nuvio.tv.ui.navigation

import com.nuvio.tv.domain.model.StreamingPlatform
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerRouteNavigationPolicyTest {
    @Test
    fun `platform drawer selection requires a fresh destination`() {
        assertTrue(
            requiresFreshPlatformNavigation(
                targetRoute = Screen.Platform.createRoute(StreamingPlatform.HBO_MAX)
            )
        )
    }

    @Test
    fun `non-platform routes keep normal drawer restoration`() {
        assertFalse(
            requiresFreshPlatformNavigation(
                targetRoute = Screen.Home.route
            )
        )
    }
}
