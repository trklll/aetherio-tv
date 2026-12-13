package com.nuvio.tv.ui.screens.settings

import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nuvio.tv.R
import com.nuvio.tv.data.local.PlayerSettings
import com.nuvio.tv.data.local.PlayerPreference

internal object PlaybackSettingsTestTags {
    fun section(section: PlaybackSection): String = "playback_section_${section.name.lowercase()}"
}

@Composable
internal fun PlaybackSettingsSections(
    playerSettings: PlayerSettings,
    p2p: P2pSettingsUi,
    transparentLetterbox: Boolean,
    releaseDecoderOnBackground: Boolean,
    onUpdate: PlaybackSettingsUpdate,
    onOpenDialog: (PlaybackDialog) -> Unit,
    onMemorySettingChanged: () -> Unit,
    onClearTorrentCache: () -> Unit,
    initialFocusRequester: FocusRequester? = null,
    streamDesignContent: (@Composable () -> Unit)? = null,
    networkContent: (@Composable () -> Unit)? = null
) {
    val sections = visiblePlaybackSections(playerSettings)
    var expandedSections by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val listState = rememberLazyListState()
    val pcStyle = LocalPcSettingsStyle.current

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = if (pcStyle == null) {
                PaddingValues(top = NuvioTheme.spacing.xs, bottom = NuvioTheme.spacing.xxl)
            } else PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (pcStyle == null) NuvioTheme.spacing.md else 22.dp)
        ) {
            if (pcStyle != null) {
                pcPlaybackGroup(R.string.playback_section_player_title) {
                    SettingsToggleRow(
                        title = stringResource(R.string.playback_loading_overlay),
                        subtitle = stringResource(R.string.playback_loading_overlay_sub),
                        checked = playerSettings.loadingOverlayEnabled,
                        onToggle = { onUpdate { setLoadingOverlayEnabled(!playerSettings.loadingOverlayEnabled) } },
                        enabled = playerSettings.playerPreference != PlayerPreference.EXTERNAL
                    )
                    PlaybackPlayerSection(playerSettings, releaseDecoderOnBackground, onUpdate, onOpenDialog)
                    PlaybackPlayerInterfaceSection(playerSettings, onUpdate, showLoadingOverlay = false)
                }
                pcPlaybackGroup(R.string.bp_settings_subtitles_audio) {
                    PlaybackAudioLanguages(playerSettings, onOpenDialog)
                    PlaybackSubtitlesSection(playerSettings, onUpdate, onOpenDialog)
                }
                pcPlaybackGroup(R.string.bp_settings_stream_selection) {
                    PlaybackStreamSelectionSection(playerSettings, onUpdate, onOpenDialog, selectionOnly = true)
                    streamDesignContent?.invoke()
                }
                pcPlaybackGroup(R.string.bp_settings_stream_autoplay) {
                    PlaybackStreamSelectionSection(playerSettings, onUpdate, onOpenDialog, showSelection = false)
                }
                pcPlaybackGroup(R.string.bp_settings_video_audio) {
                    PlaybackVideoSection(playerSettings, transparentLetterbox, onUpdate, onOpenDialog)
                    PlaybackAudioSection(playerSettings, onUpdate, onOpenDialog, showLanguages = false)
                }
                pcPlaybackGroup(R.string.playback_section_buffer_network) {
                    if (PlaybackSection.BUFFER_NETWORK in sections) {
                        PlaybackBufferNetworkSection(playerSettings, onUpdate, onMemorySettingChanged)
                    }
                    networkContent?.invoke()
                }
                pcPlaybackGroup(R.string.settings_p2p_title) {
                    PlaybackP2pSection(p2p, onUpdate, onOpenDialog, onClearTorrentCache)
                }
                pcPlaybackGroup(R.string.bp_settings_skip_segments) {
                    PlaybackSkipSegmentsSection(
                        playerSettings,
                        onUpdate,
                        additionalProviders = { PcAnimeSkipToggle() }
                    )
                }
                pcPlaybackGroup(R.string.bp_settings_next_episode) {
                    PlaybackUpNextSection(playerSettings, onUpdate, onOpenDialog, includeRecommendations = false)
                }
                pcPlaybackGroup(R.string.bp_settings_up_next) {
                    PlaybackPostPlaySection(playerSettings, onUpdate)
                }
            } else {
                items(items = sections, key = { it.name }) { section ->
                    val expanded = section.name in expandedSections
                    SettingsCollapsibleSection(
                        title = stringResource(section.title),
                        description = stringResource(section.description),
                        icon = section.icon,
                        expanded = expanded,
                        onToggle = {
                            expandedSections = if (expanded) {
                                expandedSections - section.name
                            } else {
                                expandedSections + section.name
                            }
                        },
                        focusRequester = if (section == sections.first()) initialFocusRequester else null,
                        modifier = Modifier.testTag(PlaybackSettingsTestTags.section(section))
                    ) {
                        PlaybackSectionContent(
                            section = section,
                            playerSettings = playerSettings,
                            p2p = p2p,
                            transparentLetterbox = transparentLetterbox,
                            releaseDecoderOnBackground = releaseDecoderOnBackground,
                            onUpdate = onUpdate,
                            onOpenDialog = onOpenDialog,
                            onMemorySettingChanged = onMemorySettingChanged,
                            onClearTorrentCache = onClearTorrentCache
                        )
                    }
                }
            }
        }
        SettingsVerticalScrollIndicators(state = listState)
    }
}

private fun LazyListScope.pcPlaybackGroup(
    @androidx.annotation.StringRes title: Int,
    content: @Composable () -> Unit
) {
    item(key = title) {
        PcSettingsBlock(title = stringResource(title).uppercase()) { content() }
    }
}

@Composable
private fun PlaybackSectionContent(
    section: PlaybackSection,
    playerSettings: PlayerSettings,
    p2p: P2pSettingsUi,
    transparentLetterbox: Boolean,
    releaseDecoderOnBackground: Boolean,
    onUpdate: PlaybackSettingsUpdate,
    onOpenDialog: (PlaybackDialog) -> Unit,
    onMemorySettingChanged: () -> Unit,
    onClearTorrentCache: () -> Unit
) {
    when (section) {
        PlaybackSection.PLAYER -> PlaybackPlayerSection(playerSettings, releaseDecoderOnBackground, onUpdate, onOpenDialog)
        PlaybackSection.STREAM_SELECTION -> PlaybackStreamSelectionSection(playerSettings, onUpdate, onOpenDialog)
        PlaybackSection.UP_NEXT -> PlaybackUpNextSection(playerSettings, onUpdate, onOpenDialog)
        PlaybackSection.SKIP_SEGMENTS -> PlaybackSkipSegmentsSection(playerSettings, onUpdate)
        PlaybackSection.PLAYER_INTERFACE -> PlaybackPlayerInterfaceSection(playerSettings, onUpdate)
        PlaybackSection.AUDIO -> PlaybackAudioSection(playerSettings, onUpdate, onOpenDialog)
        PlaybackSection.SUBTITLES -> PlaybackSubtitlesSection(playerSettings, onUpdate, onOpenDialog)
        PlaybackSection.VIDEO -> PlaybackVideoSection(playerSettings, transparentLetterbox, onUpdate, onOpenDialog)
        PlaybackSection.BUFFER_NETWORK -> PlaybackBufferNetworkSection(playerSettings, onUpdate, onMemorySettingChanged)
        PlaybackSection.P2P -> PlaybackP2pSection(p2p, onUpdate, onOpenDialog, onClearTorrentCache)
    }
}

@Composable
internal fun PlaybackSettingsDialogs(
    dialog: PlaybackDialog?,
    settings: PlayerSettings,
    p2p: P2pSettingsUi,
    installedAddonNames: List<String>,
    enabledPluginNames: List<String>,
    onUpdate: PlaybackSettingsUpdate,
    onDismiss: () -> Unit
) {
    when (dialog) {
        null -> Unit
        PlaybackDialog.PLAYER_PREFERENCE -> PlayerPreferenceDialog(
            currentPreference = settings.playerPreference,
            onPreferenceSelected = { preference ->
                onUpdate { setPlayerPreference(preference) }
                onDismiss()
            },
            onDismiss = onDismiss
        )
        PlaybackDialog.INTERNAL_ENGINE -> InternalPlayerEngineDialog(
            currentEngine = settings.internalPlayerEngine,
            onEngineSelected = { engine ->
                onUpdate { setInternalPlayerEngine(engine) }
                onDismiss()
            },
            onDismiss = onDismiss
        )
        else -> {
            AutoPlaySettingsDialogs(dialog, settings, installedAddonNames, enabledPluginNames, onUpdate, onDismiss)
            AudioSettingsDialogs(dialog, settings, onUpdate, onDismiss)
            SubtitleSettingsDialogs(dialog, settings, onUpdate, onDismiss)
            VideoSettingsDialogs(dialog, settings, onUpdate, onDismiss)
            P2pSettingsDialogs(dialog, p2p, onUpdate, onDismiss)
        }
    }
}
