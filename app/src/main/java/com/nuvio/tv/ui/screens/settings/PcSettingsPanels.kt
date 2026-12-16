package com.nuvio.tv.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.R
import com.nuvio.tv.core.build.AppFeaturePolicy
import com.nuvio.tv.domain.model.AuthState
import com.nuvio.tv.domain.model.UserProfile
import com.nuvio.tv.domain.repository.AddonRepository
import com.nuvio.tv.ui.components.MemberBrandWordmark
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.components.ProfileAvatarCircle
import com.nuvio.tv.ui.screens.account.AccountSignOutConfirmationDialog
import com.nuvio.tv.ui.screens.account.AccountViewModel
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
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
    onSwitchProfile: () -> Unit,
    onClaimSyncCode: () -> Unit,
    onGenerateSyncCode: () -> Unit,
    onNavigateToSupportersContributors: () -> Unit,
    onNavigateToLicensesAttributions: () -> Unit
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
            val account: AccountViewModel = hiltViewModel()
            val state by account.uiState.collectAsStateWithLifecycle()
            val signedIn = state.authState as? AuthState.FullAccount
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
            link(
                PcSettingsPage.CONNECTION,
                if (signedIn == null) R.string.bp_settings_local else R.string.bp_settings_account,
                if (signedIn == null) R.string.bp_settings_local_help else R.string.bp_settings_account_help,
                signedIn?.email ?: stringResource(R.string.cloud_library_connect_action)
            )
            link(PcSettingsPage.PROFILES, R.string.settings_profiles, R.string.bp_settings_profiles_help)
            link(PcSettingsPage.INTEGRATIONS, R.string.settings_integrations_section, R.string.bp_settings_integrations_help)
        }

        PcSettingsPage.CONNECTION -> PcSettingsConnection(
            onClaimSyncCode = { onExternal("claim", onClaimSyncCode) },
            onGenerateSyncCode = { onExternal("generate", onGenerateSyncCode) },
            rowFocus = rowFocus
        )

        PcSettingsPage.AETHERIO_CLOUD -> AetherioCloudAccountSettingsContent(rowFocus = rowFocus)

        PcSettingsPage.PROFILES -> {
            if (activeProfileId == 1) {
                link(PcSettingsPage.MANAGE_PROFILES, R.string.profile_manage_title, R.string.profile_subtitle)
                if (canCreateProfile) {
                    action("create", R.string.profile_create_title, R.string.bp_settings_profiles_help, navigate = onCreateProfile)
                }
            }
            action("switch", R.string.bp_rail_switch_profile, R.string.bp_settings_switch_help, navigate = onSwitchProfile)
        }

        PcSettingsPage.MANAGE_PROFILES -> profiles.forEach { profile ->
            val id = "profile_${profile.id}"
            PcPillRow(
                title = profile.name,
                description = stringResource(R.string.profile_subtitle),
                value = if (profile.id == activeProfileId) stringResource(R.string.bp_settings_profile_active) else null,
                modifier = Modifier.focusRequester(rowFocus(id)),
                onClick = { onExternal(id) { onManageProfile(profile.id) } },
                leading = {
                    ProfileAvatarCircle(
                        name = profile.name,
                        colorHex = profile.avatarColorHex,
                        size = 22.dp,
                        avatarImageUrl = profileAvatars[profile.id]
                    )
                }
            )
        }

        PcSettingsPage.INTEGRATIONS -> {
            link(PcSettingsPage.MDBLIST, R.string.bp_settings_mdblist, R.string.settings_mdblist_subtitle)
            link(PcSettingsPage.ANIME_SKIP, R.string.bp_settings_anime_skip, R.string.settings_animeskip_subtitle)
            link(PcSettingsPage.LIBRARY_SYNC, R.string.bp_settings_library_sync, R.string.settings_tracking_description)
            link(PcSettingsPage.DEBRID, R.string.debrid_title, R.string.settings_debrid_subtitle)
            link(PcSettingsPage.TMDB, R.string.bp_settings_tmdb, R.string.settings_tmdb_subtitle)
        }

        PcSettingsPage.DEBRID -> DebridSettingsContent()
        PcSettingsPage.TMDB -> TmdbSettingsContent()
        PcSettingsPage.MDBLIST -> MDBListSettingsContent()
        PcSettingsPage.ANIME_SKIP -> AnimeSkipSettingsContent()
        PcSettingsPage.LIBRARY_SYNC -> TrackingSettingsContent()

        PcSettingsPage.DESIGN -> {
            link(PcSettingsPage.HOME_DESIGN, R.string.bp_settings_home, R.string.bp_settings_home_help)
            link(PcSettingsPage.DETAIL_DESIGN, R.string.bp_settings_detail, R.string.bp_settings_detail_help)
            link(PcSettingsPage.APPEARANCE, R.string.appearance_title, R.string.appearance_subtitle)
        }

        PcSettingsPage.HOME_DESIGN -> LayoutSettingsContent(
            essentialMode = essential,
            sectionFilter = { it != LayoutSection.DETAIL_PAGE && it != LayoutSection.STREAMS },
            extraContent = {
                action("catalogs", R.string.bp_settings_catalog_order, R.string.catalog_order_subtitle, navigate = onNavigateToCatalogOrder)
            }
        )
        PcSettingsPage.DETAIL_DESIGN -> LayoutSettingsContent(
            sectionFilter = { it == LayoutSection.DETAIL_PAGE },
            extraContent = { TmdbArtworkSettingsRow() }
        )
        PcSettingsPage.STREAM_DESIGN -> LayoutSettingsContent(sectionFilter = { it == LayoutSection.STREAMS })

        PcSettingsPage.APPEARANCE -> ThemeSettingsContent()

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
            onOpen = onOpen,
            onExternal = onExternal,
            onContributors = onNavigateToSupportersContributors,
            onLicenses = onNavigateToLicensesAttributions
        )
        PcSettingsPage.UPDATES -> if (AppFeaturePolicy.inAppUpdatesEnabled) {
            UpdateChannelSettings(initialFocusRequester = rowFocus("channel"))
        }
        PcSettingsPage.SYSTEM -> AdvancedSettingsContent(showExperienceMode = false, showNetworkTests = false)
        PcSettingsPage.DEBUG -> if (showPcSettingsDebug(BuildConfig.IS_DEBUG_BUILD, essential)) DebugSettingsContent()
    }
}

@Composable
private fun PcAboutPanel(
    essential: Boolean,
    rowFocus: (String) -> FocusRequester,
    onOpen: (PcSettingsPage) -> Unit,
    onExternal: (String, () -> Unit) -> Unit,
    onContributors: () -> Unit,
    onLicenses: () -> Unit
) {
    val context = LocalContext.current
    val style = checkNotNull(LocalPcSettingsStyle.current)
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
            if (AppFeaturePolicy.supportNuvioEnabled) {
                PcPillRow(
                    title = stringResource(R.string.bp_settings_contributors),
                    description = stringResource(R.string.about_supporters_contributors_subtitle),
                    modifier = Modifier.focusRequester(rowFocus("contributors")),
                    onClick = { onExternal("contributors", onContributors) }
                )
            }
            PcPillRow(
                title = stringResource(R.string.about_licenses_attributions),
                description = stringResource(R.string.about_licenses_attributions_subtitle),
                modifier = Modifier.focusRequester(rowFocus("licenses")),
                onClick = { onExternal("licenses", onLicenses) }
            )
            PcPillRow(
                title = stringResource(R.string.about_privacy_policy),
                description = stringResource(R.string.about_privacy_policy_subtitle),
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://nuvio.tv/privacy-policy"))
                    if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
                }
            )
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
        val doneFocus = remember { FocusRequester() }
        NuvioDialog(title = "Aetherio", subtitle = version, onDismiss = { showVersion = false }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(style.rowGap)) {
                MemberBrandWordmark(height = 40.dp, contentDescription = null)
                Text(stringResource(R.string.about_made_with_love))
                PcPillRow(
                    title = stringResource(R.string.action_close),
                    description = null,
                    modifier = Modifier.focusRequester(doneFocus),
                    chevron = false,
                    onClick = { showVersion = false }
                )
            }
            LaunchedEffect(Unit) { doneFocus.requestFocusAfterFrames() }
        }
    }
}

@Composable
private fun PcSettingsConnection(
    onClaimSyncCode: () -> Unit,
    onGenerateSyncCode: () -> Unit,
    rowFocus: (String) -> FocusRequester,
    viewModel: AccountViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val account = state.authState as? AuthState.FullAccount
    var showQr by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    if (account == null) {
        PcPillRow(
            title = stringResource(R.string.cloud_library_connect_action),
            description = stringResource(R.string.qr_login_scan_prompt),
            modifier = Modifier.focusRequester(rowFocus("connect")),
            enabled = state.authState != AuthState.Loading,
            onClick = { showQr = true }
        )
    } else {
        PcPillRow(
            title = stringResource(R.string.bp_settings_generate_code),
            description = stringResource(R.string.account_sync_code_description),
            modifier = Modifier.focusRequester(rowFocus("generate")),
            onClick = onGenerateSyncCode
        )
        PcPillRow(
            title = stringResource(R.string.bp_settings_enter_code),
            description = stringResource(R.string.account_sync_code_description),
            modifier = Modifier.focusRequester(rowFocus("claim")),
            onClick = onClaimSyncCode
        )
        PcPillRow(
            title = stringResource(R.string.account_sign_out),
            description = stringResource(R.string.account_sign_out_confirm_subtitle),
            value = account.email,
            modifier = Modifier.focusRequester(rowFocus("sign_out")),
            onClick = { confirmSignOut = true }
        )
    }

    if (confirmSignOut) {
        AccountSignOutConfirmationDialog(
            onConfirm = { viewModel.signOut(); confirmSignOut = false },
            onDismiss = { confirmSignOut = false }
        )
    }
    if (showQr && account == null) {
        val closeFocus = remember { FocusRequester() }
        DisposableEffect(viewModel) {
            viewModel.startQrLogin()
            onDispose { viewModel.clearQrLoginSession() }
        }
        NuvioDialog(
            title = stringResource(R.string.cloud_library_connect_action),
            subtitle = stringResource(R.string.qr_login_scan_prompt),
            onDismiss = { showQr = false }
        ) {
            state.qrLoginBitmap?.let { bitmap ->
                Image(
                    bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                    contentDescription = stringResource(R.string.cd_qr_login),
                    modifier = Modifier.align(Alignment.CenterHorizontally).size(144.dp)
                )
            }
            Text(state.error ?: state.qrLoginStatus ?: stringResource(R.string.qr_login_preparing))
            PcPillRow(
                title = stringResource(R.string.action_close),
                description = null,
                modifier = Modifier.focusRequester(closeFocus),
                chevron = false,
                onClick = { showQr = false }
            )
            LaunchedEffect(Unit) { closeFocus.requestFocusAfterFrames() }
        }
    }
}
