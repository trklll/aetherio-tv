package com.nuvio.tv.ui.screens.settings

import androidx.activity.compose.BackHandler
import com.nuvio.tv.ui.screens.profile.ProfileSelectionMode
import com.nuvio.tv.ui.screens.profile.ProfileSelectionScreen
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.domain.model.UserProfile
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.LocalSidebarExpanded
import com.nuvio.tv.domain.model.ExperienceMode
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.screens.profile.ProfileSelectionViewModel

@Composable
fun SettingsScreen(
    activeAvatarUrl: String? = null,
    onNavigateToAddons: () -> Unit,
    onNavigateToPlugins: () -> Unit,
    onNavigateToCatalogOrder: () -> Unit,
    onCreateProfile: () -> Unit,
    onSwitchProfile: () -> Unit
) {
    val profilesViewModel: ProfileSelectionViewModel = hiltViewModel()
    val profiles by profilesViewModel.profiles.collectAsStateWithLifecycle()
    val activeProfileId by profilesViewModel.activeProfileId.collectAsStateWithLifecycle()
    val avatarCatalog by profilesViewModel.avatarCatalog.collectAsStateWithLifecycle()
    val profile = profiles.firstOrNull { it.id == activeProfileId }
    val profileAvatars = remember(profiles, avatarCatalog) {
        profiles.associate { it.id to (it.avatarUrl ?: profilesViewModel.getAvatarImageUrl(it.avatarId)) }
    }
    val experienceModeViewModel: ExperienceModeSettingsViewModel = hiltViewModel()
    val mode by experienceModeViewModel.mode.collectAsStateWithLifecycle(initialValue = null)
    val essential = mode == ExperienceMode.ESSENTIAL
    var savedPage by rememberSaveable { mutableStateOf(PcSettingsPage.ROOT) }
    val page = when (savedPage) {
        PcSettingsPage.INTEGRATIONS, PcSettingsPage.MDBLIST, PcSettingsPage.ANIME_SKIP,
        PcSettingsPage.LIBRARY_SYNC, PcSettingsPage.DEBRID, PcSettingsPage.TMDB -> PcSettingsPage.ACCOUNT
        PcSettingsPage.APPEARANCE -> PcSettingsPage.DESIGN
        else -> savedPage
    }
    var rootCategory by rememberSaveable { mutableStateOf(PcSettingsCategory.ACCOUNT) }
    var profileOptionsId by rememberSaveable { mutableStateOf<Int?>(null) }
    var serverId by rememberSaveable { mutableStateOf<String?>(null) }
    // The row that opened a page or external destination is the return target.
    var returnRow by rememberSaveable { mutableStateOf<String?>(null) }
    var help by remember(page) { mutableStateOf<String?>(null) }
    val requesters = remember(page) { mutableMapOf<String, FocusRequester>() }
    val paneFocus = remember(page) { FocusRequester() }
    val contentFocus = LocalContentFocusRequester.current
    val panelState = rememberSaveableStateHolder()

    fun open(next: PcSettingsPage) {
        returnRow = null
        savedPage = next
    }

    fun leave() {
        returnRow = page.name
        savedPage = page.parent ?: PcSettingsPage.ROOT
    }

    BackHandler(enabled = page != PcSettingsPage.ROOT && profileOptionsId == null && !LocalSidebarExpanded.current) { leave() }

    LaunchedEffect(page, profileOptionsId) {
        if (profileOptionsId != null) return@LaunchedEffect
        val settingsRootRow = rootCategory.name.takeIf { page == PcSettingsPage.ROOT }
        val target = requesters[returnRow ?: settingsRootRow]
        if (target?.requestFocusAfterFrames() != true) paneFocus.requestFocusAfterFrames()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        val height = maxHeight
        val style = remember(width, page) { PcSettingsStyle(width) { help = it } }
        PcSettingsBackdrop(activeAvatarUrl ?: profile?.avatarUrl)

        CompositionLocalProvider(
            LocalPcSettingsStyle provides style,
            com.nuvio.tv.ui.components.LocalSettingsDetailDialogs provides true
        ) {
            val identityModifier = Modifier.align(Alignment.TopStart)
                .padding(start = width * 0.04f, top = height * 0.122f).fillMaxWidth(0.488f)
            SettingsIdentityPanel(
                identity = { page.identity ?: rootCategory },
                help = { help },
                modifier = identityModifier,
                profile = profile.takeIf { page == PcSettingsPage.PROFILES || page == PcSettingsPage.MANAGE_PROFILES },
                avatarUrl = activeAvatarUrl ?: profile?.avatarUrl
            )

            val simplePanel = when (page) {
                PcSettingsPage.ROOT, PcSettingsPage.ACCOUNT, PcSettingsPage.CONNECTION,
                PcSettingsPage.AETHERIO_CLOUD,
                PcSettingsPage.PROFILES, PcSettingsPage.MANAGE_PROFILES,
                PcSettingsPage.DESIGN, PcSettingsPage.HOME_DESIGN,
                PcSettingsPage.ADDONS, PcSettingsPage.ABOUT, PcSettingsPage.UPDATES -> true
                else -> false
            }
            panelState.SaveableStateProvider(page.name) {
                val top = height * 0.073f
                val panel = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = top, end = width * 0.04f, bottom = 12.dp)
                    .fillMaxWidth(0.425f)
                    .centerSettingsPanel(height * 0.386f - top)
                    .focusRequester(contentFocus)
                    .focusRequester(paneFocus)
                    .focusRestorer()
                    .focusGroup()

                @Composable
                fun panelContent() {
                    PcSettingsPageContent(
                        page = page,
                        essential = essential,
                        profiles = profiles,
                        profileAvatars = profileAvatars,
                        activeProfileId = activeProfileId,
                        canCreateProfile = profilesViewModel.canAddProfile,
                        rowFocus = { id -> requesters.getOrPut(id) { FocusRequester() } },
                        onCategoryFocused = { rootCategory = it },
                        onOpen = ::open,
                        onOpenServer = { id ->
                            serverId = id
                            open(PcSettingsPage.SERVER)
                        },
                        serverId = serverId,
                        onBack = ::leave,
                        onExternal = { id, navigate ->
                            returnRow = id
                            navigate()
                        },
                        onNavigateToAddons = onNavigateToAddons,
                        onNavigateToPlugins = onNavigateToPlugins,
                        onNavigateToCatalogOrder = onNavigateToCatalogOrder,
                        onManageProfile = { profileOptionsId = it },
                        onCreateProfile = onCreateProfile,
                        onSwitchProfile = onSwitchProfile
                    )
                }

                if (simplePanel) {
                    Column(
                        panel.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(style.rowGap)
                    ) { panelContent() }
                } else {
                    Box(panel.fillMaxSize()) { panelContent() }
                }
            }
        }
        profileOptionsId?.let { id ->
            fun dismissOptions() {
                profileOptionsId = null
            }
            ProfileSelectionScreen(
                onProfileSelected = {},
                screenMode = ProfileSelectionMode.Management,
                viewModel = profilesViewModel,
                initialOptionsProfileId = id,
                onBackPress = ::dismissOptions,
                onProfileOptionsDismiss = ::dismissOptions
            )
        }
    }
}

@Composable
private fun SettingsIdentityPanel(
    identity: () -> PcSettingsCategory,
    help: () -> String?,
    modifier: Modifier,
    profile: UserProfile?,
    avatarUrl: String?
) {
    val category = identity()
    PcSettingsIdentity(category.icon, help() ?: stringResource(category.description), modifier, profile, avatarUrl)
}

private fun Modifier.centerSettingsPanel(center: Dp): Modifier = layout { measurable, constraints ->
    val panel = measurable.measure(constraints.copy(minHeight = 0))
    val offset = (center.roundToPx() - panel.height / 2).coerceAtLeast(0)
    layout(panel.width, (panel.height + offset).coerceAtMost(constraints.maxHeight)) {
        panel.placeRelative(0, offset)
    }
}
