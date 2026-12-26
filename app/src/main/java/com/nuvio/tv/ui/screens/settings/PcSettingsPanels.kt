package com.nuvio.tv.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.R
import com.nuvio.tv.core.build.AppFeaturePolicy
import com.nuvio.tv.domain.model.UserProfile
import com.nuvio.tv.domain.repository.AddonRepository
import com.nuvio.tv.ui.components.ProfileAvatarCircle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
internal class PcAddonSummaryViewModel @Inject constructor(repository: AddonRepository) : ViewModel() {
    val addons = repository.getInstalledAddons()
}

@Composable
internal fun PcSettingsPageContent(
    page: PcSettingsPage,
    essential: Boolean,
    profiles: List<UserProfile>,
    profileAvatars: Map<Int, String?>,
    activeProfileId: Int,
    canCreateProfile: Boolean,
    rowFocus: (String) -> FocusRequester,
    onCategoryFocused: (PcSettingsCategory) -> Unit,
    onOpen: (PcSettingsPage) -> Unit,
    onOpenServer: (String) -> Unit,
    serverId: String?,
    onBack: () -> Unit,
    onExternal: (String, () -> Unit) -> Unit,
    onNavigateToAddons: () -> Unit,
    onNavigateToPlugins: () -> Unit,
    onNavigateToCatalogOrder: () -> Unit,
    onManageProfile: (Int) -> Unit,
    onCreateProfile: () -> Unit,
    onSwitchProfile: () -> Unit
) {
    @Composable
    fun link(
        target: PcSettingsPage,
        @StringRes title: Int,
        @StringRes description: Int,
        value: String? = null
    ) {
        PcPillRow(
            title = stringResource(title),
            description = stringResource(description),
            value = value,
            modifier = Modifier.focusRequester(rowFocus(target.name)),
            onClick = { onOpen(target) }
        )
    }

    @Composable
    fun action(
        id: String,
        @StringRes title: Int,
        @StringRes description: Int,
        value: String? = null,
        navigate: () -> Unit
    ) {
        PcPillRow(
            title = stringResource(title),
            description = stringResource(description),
            value = value,
            modifier = Modifier.focusRequester(rowFocus(id)),
            onClick = { onExternal(id, navigate) }
        )
    }

    when (page) {
        PcSettingsPage.ROOT -> PcSettingsCategory.entries.forEach { category ->
            PcPillRow(
                title = stringResource(category.title),
                description = stringResource(category.description),
                modifier = Modifier.focusRequester(rowFocus(category.name)),
                onFocused = { onCategoryFocused(category) },
                onClick = { onOpen(PcSettingsPage.valueOf(category.name)) }
            )
        }

        PcSettingsPage.ACCOUNT -> {
            val aetherioAccount: AetherioCloudAccountViewModel = hiltViewModel()
            val aetherioState by aetherioAccount.uiState.collectAsStateWithLifecycle()
            link(
                PcSettingsPage.AETHERIO_CLOUD,
                R.string.aetherio_account_title,
                R.string.aetherio_account_description,
                stringResource(
                    if (aetherioState.status.connected) {
                        R.string.aetherio_cloud_connected
                    } else {
                        R.string.aetherio_cloud_not_connected
                    }
                )
            )
            link(PcSettingsPage.PROFILES, R.string.settings_profiles, R.string.bp_settings_profiles_help)
        }

        PcSettingsPage.CONNECTION, PcSettingsPage.AETHERIO_CLOUD ->
            AetherioCloudAccountSettingsContent(rowFocus = rowFocus)

        PcSettingsPage.PROFILES, PcSettingsPage.MANAGE_PROFILES -> {
            if (activeProfileId == 1) {
                profiles.forEach { profile ->
                    val id = "profile_${profile.id}"
                    PcPillRow(
                        title = profile.name,
                        description = stringResource(R.string.profile_edit_header),
                        value = if (profile.id == activeProfileId) stringResource(R.string.bp_settings_profile_active) else null,
                        modifier = Modifier.focusRequester(rowFocus(id)),
                        onClick = { onExternal(id) { onManageProfile(profile.id) } },
                        leading = {
                            ProfileAvatarCircle(
                                name = profile.name,
                                colorHex = profile.avatarColorHex,
                                size = 28.dp,
                                avatarImageUrl = profileAvatars[profile.id],
                                neutralFallback = true
                            )
                        }
                    )
                }
                if (canCreateProfile) {
                    action("create", R.string.profile_create_title, R.string.bp_settings_profiles_help, navigate = onCreateProfile)
                }
            }
            action("switch", R.string.bp_rail_switch_profile, R.string.bp_settings_switch_help, navigate = onSwitchProfile)
        }

        PcSettingsPage.DESIGN -> {
            link(PcSettingsPage.HOME_DESIGN, R.string.bp_settings_home, R.string.bp_settings_home_help)
            link(PcSettingsPage.DETAIL_DESIGN, R.string.bp_settings_detail, R.string.bp_settings_detail_help)
        }

        PcSettingsPage.HOME_DESIGN ->
            action("catalogs", R.string.bp_settings_catalog_order, R.string.catalog_order_subtitle, navigate = onNavigateToCatalogOrder)

        PcSettingsPage.DETAIL_DESIGN -> LayoutSettingsContent(sectionFilter = { it == LayoutSection.DETAIL_PAGE })

        PcSettingsPage.STREAM_DESIGN -> LayoutSettingsContent(sectionFilter = { it == LayoutSection.STREAMS })

        PcSettingsPage.ADDONS -> {
            val viewModel: PcAddonSummaryViewModel = hiltViewModel()
            val addons by viewModel.addons.collectAsStateWithLifecycle(initialValue = emptyList())
            PcPillRow(
                title = stringResource(R.string.bp_settings_addon_manager),
                description = stringResource(R.string.bp_settings_addon_counts, addons.count { it.enabled }, addons.size),
                value = stringResource(R.string.bp_settings_open),
                modifier = Modifier.focusRequester(rowFocus("addons")),
                onClick = { onExternal("addons", onNavigateToAddons) }
            )
            link(PcSettingsPage.SERVERS, R.string.settings_media_servers, R.string.settings_media_servers_subtitle)
            if (AppFeaturePolicy.pluginsEnabled && !essential) {
                action("plugins", R.string.plugin_title, R.string.plugin_subtitle, navigate = onNavigateToPlugins)
            }
        }

        PcSettingsPage.SERVERS -> MediaServersSettingsContent(
            initialFocusRequester = rowFocus("servers"),
            onOpenServer = onOpenServer
        )
        PcSettingsPage.SERVER -> if (serverId != null) {
            MediaServerSettingsContent(
                connectionId = serverId,
                initialFocusRequester = rowFocus("server"),
                onOpenServer = onOpenServer,
                onBack = onBack
            )
        }
        PcSettingsPage.PLAYBACK -> if (essential) {
            EssentialPlaybackSettingsContent()
        } else {
            PlaybackSettingsContent(
                streamDesignContent = {
                    link(PcSettingsPage.STREAM_DESIGN, R.string.bp_settings_stream_design, R.string.layout_section_streams_desc)
                },
                networkContent = {
                    link(PcSettingsPage.NETWORK, R.string.advanced_section_network_tests, R.string.playback_section_buffer_network_desc)
                }
            )
        }
        PcSettingsPage.NETWORK -> AdvancedSettingsContent(networkOnly = true)

        PcSettingsPage.ABOUT -> PcAboutPanel(
            essential = essential,
            rowFocus = rowFocus,
            onOpen = onOpen
        )
        PcSettingsPage.UPDATES -> if (AppFeaturePolicy.inAppUpdatesEnabled) {
            UpdateChannelSettings(initialFocusRequester = rowFocus("channel"))
        }
        PcSettingsPage.SYSTEM -> AdvancedSettingsContent(showExperienceMode = false, showNetworkTests = false)
        // Saved Settings state from older versions may still contain these pages.
        PcSettingsPage.INTEGRATIONS, PcSettingsPage.MDBLIST, PcSettingsPage.ANIME_SKIP,
        PcSettingsPage.LIBRARY_SYNC, PcSettingsPage.DEBRID, PcSettingsPage.TMDB,
        PcSettingsPage.APPEARANCE -> Unit
        PcSettingsPage.DEBUG -> if (showPcSettingsDebug(BuildConfig.IS_DEBUG_BUILD, essential)) DebugSettingsContent()
    }
}

@Composable
private fun PcAboutPanel(
    essential: Boolean,
    rowFocus: (String) -> FocusRequester,
    onOpen: (PcSettingsPage) -> Unit
) {
    var showVersion by remember { mutableStateOf(false) }
    val version = stringResource(R.string.about_version, BuildConfig.VERSION_NAME)
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        PcPillRow(
            title = "Aetherio",
            description = stringResource(R.string.bp_settings_version_help),
            value = version,
            modifier = Modifier.focusRequester(rowFocus("version")),
            onClick = { showVersion = true }
        )
        if (AppFeaturePolicy.inAppUpdatesEnabled) {
            PcSettingsBlock(title = stringResource(R.string.bp_settings_updates)) {
                PcPillRow(
                    title = stringResource(R.string.bp_settings_app_updates),
                    description = stringResource(R.string.about_check_updates_subtitle),
                    modifier = Modifier.focusRequester(rowFocus(PcSettingsPage.UPDATES.name)),
                    onClick = { onOpen(PcSettingsPage.UPDATES) }
                )
            }
        }
        PcSettingsBlock {
            if (!essential) {
                PcPillRow(
                    title = stringResource(R.string.bp_settings_system),
                    description = stringResource(R.string.settings_advanced_subtitle),
                    modifier = Modifier.focusRequester(rowFocus(PcSettingsPage.SYSTEM.name)),
                    onClick = { onOpen(PcSettingsPage.SYSTEM) }
                )
            }
            if (showPcSettingsDebug(BuildConfig.IS_DEBUG_BUILD, essential)) {
                PcPillRow(
                    title = stringResource(R.string.settings_debug),
                    description = stringResource(R.string.debug_subtitle),
                    modifier = Modifier.focusRequester(rowFocus(PcSettingsPage.DEBUG.name)),
                    onClick = { onOpen(PcSettingsPage.DEBUG) }
                )
            }
        }
    }
    if (showVersion) {
        AetherioVersionDialog(onDismiss = { showVersion = false })
    }
}
