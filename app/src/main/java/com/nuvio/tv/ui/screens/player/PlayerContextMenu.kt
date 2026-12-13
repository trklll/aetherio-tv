@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.player

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.streams.StreamFormatBadgeCatalog
import com.nuvio.tv.domain.model.StreamBadge
import com.nuvio.tv.ui.components.StreamImportedBadgeChip
import com.nuvio.tv.ui.theme.InterFamily
import com.nuvio.tv.ui.util.languageCodeToName
import java.util.Locale

private data class PlayerMenuItem(
    val key: String,
    val label: String,
    val event: PlayerEvent,
    val selected: Boolean = false,
    val description: String? = null
)

private val bigPictureSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

@Composable
internal fun PlayerContextMenuButton(
    kind: PlayerContextMenuKind,
    uiState: PlayerUiState,
    icon: ImageVector,
    iconPainter: Painter,
    contentDescription: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester?,
    onDown: () -> Unit,
    onFocused: () -> Unit,
    onEvent: (PlayerEvent) -> Unit,
    barVisible: Boolean
) {
    val isOpen = barVisible && uiState.contextMenu == kind
    val dismiss = { onEvent(PlayerEvent.OnDismissContextMenu) }
    var wasOpen by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen) {
        if (!isOpen && wasOpen && barVisible) {
            focusRequester.requestFocus()
        }
        wasOpen = isOpen
    }

    Box {
        ControlButton(
            icon = icon,
            iconPainter = iconPainter,
            contentDescription = contentDescription,
            onClick = { onEvent(PlayerEvent.OnShowContextMenu(kind)) },
            enabled = enabled || isOpen,
            focusRequester = focusRequester,
            upFocusRequester = upFocusRequester,
            onDownKey = onDown,
            onFocused = onFocused,
            contentColor = Color.White.copy(alpha = 0.88f),
            active = isOpen,
            legacyChrome = true,
            buttonSize = 29.dp,
            iconSize = 11.dp
        )

        if (isOpen) {
            val title = stringResource(when (kind) {
                PlayerContextMenuKind.Audio -> R.string.audio_dialog_title
                PlayerContextMenuKind.Subtitles -> R.string.subtitle_dialog_title
                PlayerContextMenuKind.Speed -> R.string.player_context_speed
            })
            val audioTracks = uiState.serverAudioTracks.ifEmpty { uiState.audioTracks }
            val selectedAudioIndex = uiState.serverAudioTracks.firstOrNull { it.isSelected }?.index
                ?: uiState.selectedAudioTrackIndex
            val selectedAudioCodec = if (kind == PlayerContextMenuKind.Audio) {
                audioTracks.firstOrNull { it.index == selectedAudioIndex }?.codec?.takeIf(String::isNotBlank)
            } else null
            val audioHeaderBadges = if (kind == PlayerContextMenuKind.Audio) {
                StreamFormatBadgeCatalog.audioHeaderBadges(uiState.currentStreamFormatBadges)
            } else {
                emptyList()
            }
            PlayerContextMenu(
                header = title,
                headerDetail = selectedAudioCodec.takeIf { audioHeaderBadges.isEmpty() },
                headerBadges = audioHeaderBadges,
                items = when (kind) {
                    PlayerContextMenuKind.Audio -> audioMenuItems(audioTracks, selectedAudioIndex)
                    PlayerContextMenuKind.Subtitles -> subtitleMenuItems(uiState)
                    PlayerContextMenuKind.Speed -> bigPictureSpeeds.map { speed ->
                        PlayerMenuItem(
                            key = speed.toString(),
                            label = "${speed.toString().removeSuffix(".0")}x",
                            event = PlayerEvent.OnSetPlaybackSpeed(speed),
                            selected = uiState.playbackSpeed == speed
                        )
                    }
                },
                loading = kind == PlayerContextMenuKind.Subtitles && uiState.isLoadingAddonSubtitles,
                maxHeight = if (kind == PlayerContextMenuKind.Subtitles) 230.dp else 210.dp,
                brightness = uiState.playerControlsBrightness,
                onEvent = onEvent,
                onDismiss = dismiss
            )
        }
    }
}

@Composable
private fun audioMenuItems(tracks: List<TrackInfo>, selectedIndex: Int): List<PlayerMenuItem> {
    val labels = tracks.map { track ->
        track.language?.takeUnless { it.isBlank() || it == "und" }?.let(::languageCodeToName) ?: track.name
    }
    val counts = labels.groupingBy { it }.eachCount()
    return tracks.mapIndexed { index, track ->
        val language = labels[index]
        PlayerMenuItem(
            key = "audio:${track.index}",
            label = if (counts.getValue(language) > 1) track.name else language,
            selected = track.index == selectedIndex,
            event = PlayerEvent.OnSelectAudioTrack(track.index)
        )
    } + PlayerMenuItem(
        key = "advanced",
        label = stringResource(R.string.settings_advanced),
        event = PlayerEvent.OnShowAudioOverlay
    )
}

@Composable
private fun subtitleMenuItems(state: PlayerUiState): List<PlayerMenuItem> {
    val tracks = state.serverSubtitleTracks.ifEmpty { state.subtitleTracks }
    val selectedIndex = if (state.serverSubtitleTracks.isEmpty()) {
        state.selectedSubtitleTrackIndex
    } else {
        tracks.firstOrNull { it.isSelected }?.index ?: -1
    }
    val selectedAddon = state.selectedAddonSubtitle
    val forcedLabel = stringResource(R.string.sub_forced_lang)
    val addons = state.addonSubtitles.distinctBy { it.lang to it.url }
    val internalItems = tracks.map { track ->
        val language = track.language?.takeUnless { it.isBlank() || it == "und" }
            ?.let(::languageCodeToName) ?: track.name
        PlayerMenuItem(
            key = "subtitle:${track.index}",
            label = language,
            description = if (track.isForced) forcedLabel else track.name.takeUnless { it == language },
            selected = selectedAddon == null && track.index == selectedIndex,
            event = PlayerEvent.OnSelectSubtitleTrack(track.index)
        )
    }
    val addonItems = addons.map { subtitle ->
        PlayerMenuItem(
            key = "addon:${subtitle.lang}:${subtitle.url}",
            label = subtitle.getDisplayLanguage(),
            description = if (subtitle.isStreamProvided) stringResource(R.string.subtitle_built_in) else subtitle.addonName,
            selected = selectedAddon?.let { it.url == subtitle.url && it.lang == subtitle.lang } == true,
            event = PlayerEvent.OnSelectAddonSubtitle(subtitle)
        )
    }
    return listOf(
        PlayerMenuItem("advanced", stringResource(R.string.settings_advanced), PlayerEvent.OnShowSubtitleOverlay),
        PlayerMenuItem(
            "off",
            stringResource(R.string.player_context_subtitles_off),
            PlayerEvent.OnDisableSubtitles,
            selected = selectedAddon == null && selectedIndex < 0
        )
    ) + internalItems + addonItems
}

@Composable
private fun PlayerContextMenu(
    header: String,
    headerDetail: String?,
    headerBadges: List<StreamBadge>,
    items: List<PlayerMenuItem>,
    loading: Boolean,
    maxHeight: Dp,
    brightness: Float,
    onEvent: (PlayerEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val playerHazeState = LocalPlayerHazeState.current
    val glassScale = LocalPlayerGlassScale.current
    val position = remember(density) {
        with(density) { AbovePlayerButtonPosition(5.dp.roundToPx(), 5.dp.roundToPx()) }
    }
    val initialKey = remember { items.firstOrNull { it.selected }?.key ?: items.first().key }
    val initialIndex = items.indexOfFirst { it.key == initialKey }.coerceAtLeast(0)
    val listState = rememberLazyListState()
    val initialFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(12.dp)

    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        LaunchedEffect(Unit) {
            if (initialIndex > 4) listState.scrollToItem(initialIndex - 2)
            withFrameNanos { }
            initialFocus.requestFocus()
        }

        Column(
            modifier = Modifier
                .width(170.dp)
                .heightIn(max = maxHeight)
                .playerControlsBrightness(brightness)
                .playerGlassSurface(
                    hazeState = playerHazeState,
                    shape = shape,
                    scale = glassScale,
                    shadowElevation = 10.dp,
                    borderWidth = 0.5.dp,
                    borderColor = Color(0xFFE1E6EE).copy(alpha = 0.09f),
                    fallbackBackground = Color(0xFF141518).copy(alpha = 0.85f)
                )
                .onPreviewKeyEvent { key ->
                    if (key.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_ESCAPE) return@onPreviewKeyEvent false
                    if (key.nativeKeyEvent.action == KeyEvent.ACTION_UP) onDismiss()
                    true
                }
                .padding(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = header,
                    color = Color.White.copy(alpha = 0.62f),
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    lineHeight = 13.sp,
                    letterSpacing = (-0.05).sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (headerBadges.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        headerBadges.forEach { badge ->
                            StreamImportedBadgeChip(badge = badge, compact = true)
                        }
                    }
                } else if (headerDetail != null) {
                    Text(
                        text = headerDetail.uppercase(Locale.ROOT),
                        color = Color.White.copy(alpha = 0.86f),
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        maxLines = 1
                    )
                }
            }
            LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                    PlayerContextMenuRow(
                        item = item,
                        onClick = { onEvent(item.event) },
                        modifier = Modifier
                            .then(if (index == initialIndex) Modifier.focusRequester(initialFocus) else Modifier)
                            .focusProperties {
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                                if (index == 0) up = FocusRequester.Cancel
                                if (index == items.lastIndex) down = FocusRequester.Cancel
                            }
                    )
                }
                if (loading) {
                    item {
                        Text(
                            text = stringResource(R.string.subtitle_loading_addon),
                            color = Color.White.copy(alpha = 0.62f),
                            fontFamily = InterFamily,
                            fontSize = 7.5.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerContextMenuRow(item: PlayerMenuItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(7.dp)
    val foreground = if (item.selected) Color(0xFF0B0B0D) else Color.White.copy(alpha = 0.88f)
    val background = when {
        item.selected -> Color.White.copy(alpha = 0.94f)
        focused -> Color.White.copy(alpha = 0.18f)
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 22.dp)
            .clip(shape)
            .background(background)
            .then(if (focused && !item.selected) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.42f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .semantics { selected = item.selected }
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = item.label,
                color = foreground,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 8.5.sp,
                lineHeight = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.description.isNullOrBlank()) {
                Text(
                    text = item.description,
                    color = foreground.copy(alpha = 0.68f),
                    fontFamily = InterFamily,
                    fontSize = 6.5.sp,
                    lineHeight = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (item.selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(8.5.dp)
            )
        }
    }
}

private class AbovePlayerButtonPosition(
    private val gap: Int,
    private val margin: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maximumX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        return IntOffset(
            x = (anchorBounds.right - popupContentSize.width).coerceIn(margin, maximumX),
            y = (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(margin)
        )
    }
}
