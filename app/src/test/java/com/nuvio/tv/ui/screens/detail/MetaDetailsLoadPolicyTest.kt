package com.nuvio.tv.ui.screens.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetaDetailsLoadPolicyTest {
    @Test
    fun `TMDB identities are not mistaken for addon metadata URLs`() {
        assertNull(preferredAddonBaseUrlForDetail("tmdb:326247", "https://trkll.aetherio.workers.dev/"))
        assertNull(preferredAddonBaseUrlForDetail("TMDB:326247", "https://addon.example/"))
    }

    @Test
    fun `real addon URLs remain preferred for addon items`() {
        assertEquals(
            "https://addon.example/",
            preferredAddonBaseUrlForDetail("tt1234567", " https://addon.example/ ")
        )
        assertNull(preferredAddonBaseUrlForDetail("tt1234567", "  "))
    }
}
