package com.nuvio.tv.ui.screens.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.nuvio.tv.R

internal enum class PcSettingsCategory(@StringRes val title: Int, @StringRes val description: Int, @DrawableRes val icon: Int) {
    ACCOUNT(R.string.bp_settings_account, R.string.bp_settings_account_help, R.drawable.bp_settings_account),
    DESIGN(R.string.settings_layout, R.string.bp_settings_design_help, R.drawable.bp_settings_design),
    ADDONS(R.string.bp_settings_addons, R.string.bp_settings_addons_help, R.drawable.bp_settings_addons),
    PLAYBACK(R.string.settings_playback, R.string.bp_settings_playback_help, R.drawable.bp_settings_playback),
    ABOUT(R.string.about_title, R.string.bp_settings_about_help, R.drawable.bp_settings_about)
}

internal enum class PcSettingsPage(
    val category: PcSettingsCategory? = null,
    val parent: PcSettingsPage? = null
) {
    ROOT,
    ACCOUNT(PcSettingsCategory.ACCOUNT, ROOT),
    DESIGN(PcSettingsCategory.DESIGN, ROOT),
    ADDONS(PcSettingsCategory.ADDONS, ROOT),
    PLAYBACK(PcSettingsCategory.PLAYBACK, ROOT),
    ABOUT(PcSettingsCategory.ABOUT, ROOT),
    CONNECTION(parent = ACCOUNT), // Restored from older saved Settings state.
    AETHERIO_CLOUD(parent = ACCOUNT),
    PROFILES(parent = ACCOUNT),
    MANAGE_PROFILES(parent = PROFILES),
    INTEGRATIONS(parent = ACCOUNT),
    DEBRID(parent = INTEGRATIONS),
    TMDB(parent = INTEGRATIONS),
    MDBLIST(parent = INTEGRATIONS),
    ANIME_SKIP(parent = INTEGRATIONS),
    LIBRARY_SYNC(parent = INTEGRATIONS),
    HOME_DESIGN(parent = DESIGN),
    DETAIL_DESIGN(parent = DESIGN),
    APPEARANCE(parent = DESIGN),
    SERVERS(parent = ADDONS),
    SERVER(parent = SERVERS),
    STREAM_DESIGN(parent = PLAYBACK),
    NETWORK(parent = PLAYBACK),
    UPDATES(parent = ABOUT),
    SYSTEM(parent = ABOUT),
    DEBUG(parent = ABOUT);

    val identity: PcSettingsCategory? get() = category ?: parent?.identity
}

internal fun showPcSettingsDebug(debugBuild: Boolean, essential: Boolean): Boolean =
    debugBuild && !essential
