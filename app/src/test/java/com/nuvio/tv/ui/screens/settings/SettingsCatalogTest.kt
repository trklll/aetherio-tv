package com.nuvio.tv.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCatalogTest {

    @Test
    fun `root follows the five Big Picture categories`() {
        assertEquals(
            listOf(PcSettingsPage.ACCOUNT, PcSettingsPage.DESIGN, PcSettingsPage.ADDONS, PcSettingsPage.PLAYBACK, PcSettingsPage.ABOUT),
            PcSettingsPage.entries.filter { it.parent == PcSettingsPage.ROOT }
        )
    }

    @Test
    fun `nested pages retain the category identity`() {
        assertEquals(PcSettingsCategory.ACCOUNT, PcSettingsPage.PROFILES.identity)
        assertEquals(PcSettingsCategory.ACCOUNT, PcSettingsPage.MDBLIST.identity)
        assertEquals(PcSettingsCategory.ADDONS, PcSettingsPage.SERVER.identity)
        assertEquals(PcSettingsCategory.ABOUT, PcSettingsPage.DEBUG.identity)
    }

    @Test
    fun `debug is only available inside About on advanced debug builds`() {
        assertEquals(PcSettingsPage.ABOUT, PcSettingsPage.DEBUG.parent)
        assertTrue(showPcSettingsDebug(debugBuild = true, essential = false))
        assertFalse(showPcSettingsDebug(debugBuild = false, essential = false))
        assertFalse(showPcSettingsDebug(debugBuild = true, essential = true))
    }
}
