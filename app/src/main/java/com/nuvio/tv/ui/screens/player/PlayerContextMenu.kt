@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.player

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
import com.nuvio.tv.ui.util.requireFreshSelectPress
import java.util.Locale

private data class PlayerMenuItem(
    val key: String,
    val label: String,
    val event: PlayerEvent,
    val selected: Boolean = false,
    val description: String? = null
)

private val bigPictureSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

internal val playerMenuEnter = fadeIn(tween(155)) + scaleIn(
    animationSpec = tween(235, easing = LinearOutSlowInEasing),
    initialScale = 0.68f,
    transformOrigin = TransformOrigin(0.93f, 1f)
)
internal val playerMenuExit = fadeOut(tween(140)) + scaleOut(
    animationSpec = tween(185, easing = FastOutSlowInEasing),
    targetScale = 0.68f,
    transformOrigin = TransformOrigin(0.93f, 1f)
)

@Composable
internal fun PlayerContextMenuButton(
    kind: PlayerContextMenuKind,
    uiState: PlayerUiState,
    icon: ImageVector,
    iconPainter: Painter,
    contentDescription: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onDown: () -> Unit,
    onFocused: () -> Unit,
    onEvent: (PlayerEvent) -> Unit,
    barVisible: Boolean,
    chromeScale: Float
) {
    val isOpen = barVisible && uiState.contextMenu == kind
    val dismiss = { onEvent(PlayerEvent.OnDismissContextMenu) }
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = isOpen
    var wasOpen by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen) {
        if (!isOpen && wasOpen && barVisible && uiState.contextMenu == null) {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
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
            onDownKey = onDown,
            onFocused = onFocused,
            contentColor = Color.White.copy(alpha = 0.88f),
            active = isOpen,
            legacyChrome = true,
            buttonSize = 68.dp * chromeScale,
            iconSize = 28.dp * chromeScale,
            brightFocus = true
        )

        if (isOpen || visibility.currentState || !visibility.isIdle) {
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
                visibility = visibility,
                isOpen = isOpen,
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
                maxHeight = (if (kind == PlayerContextMenuKind.Subtitles) 436 else 468).dp * chromeScale,
                chromeScale = chromeScale,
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
    visibility: MutableTransitionState<Boolean>,
    isOpen: Boolean,
    header: String,
    headerDetail: String?,
    headerBadges: List<StreamBadge>,
    items: List<PlayerMenuItem>,
    loading: Boolean,
    maxHeight: Dp,
    chromeScale: Float,
    brightness: Float,
    onEvent: (PlayerEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val glassScale = LocalPlayerGlassScale.current
    val position = remember(density, chromeScale) {
        with(density) {
            AbovePlayerButtonPosition(
                gap = (22.dp * chromeScale).roundToPx(),
                margin = (20.dp * chromeScale).roundToPx(),
                trailingOverhang = (5.dp * chromeScale).roundToPx()
            )
        }
    }
    val initialKey = remember { items.firstOrNull { it.selected }?.key ?: items.first().key }
    val initialIndex = items.indexOfFirst { it.key == initialKey }.coerceAtLeast(0)
    val listState = rememberLazyListState()
    val initialFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(54.dp * chromeScale)

    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = isOpen, dismissOnClickOutside = isOpen)
    ) {
        AnimatedVisibility(visibleState = visibility, enter = playerMenuEnter, exit = playerMenuExit) {
            LaunchedEffect(isOpen) {
                if (!isOpen) return@LaunchedEffect
                if (initialIndex > 4) listState.scrollToItem(initialIndex - 2)
                withFrameNanos { }
                runCatching { initialFocus.requestFocus() }
            }

            Column(
                modifier = Modifier
                    .width(452.dp * chromeScale)
                    .heightIn(max = maxHeight)
                    .playerControlsBrightness(brightness)
                    .playerVideoGlassSurface(
                        shape = shape,
                        scale = glassScale,
                        shadowElevation = 20.dp * chromeScale,
                        borderWidth = 1.dp * chromeScale,
                        borderColor = Color.White.copy(alpha = 0.07f)
                    )
                    .requireFreshSelectPress()
                    .onPreviewKeyEvent { key ->
                        if (key.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_ESCAPE) return@onPreviewKeyEvent false
                        if (key.nativeKeyEvent.action == KeyEvent.ACTION_UP) onDismiss()
                        true
                    }
                    .padding(horizontal = 16.dp * chromeScale, vertical = 12.dp * chromeScale)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(start = 28.dp * chromeScale, end = 22.dp * chromeScale, top = 10.dp * chromeScale, bottom = 8.dp * chromeScale),
                    horizontalArrangement = Arrangement.spacedBy(12.dp * chromeScale),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = header,
                        color = Color.White.copy(alpha = 0.54f),
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = (22 * chromeScale).sp,
                        lineHeight = (28 * chromeScale).sp,
                        letterSpacing = (-0.05).sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (headerBadges.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp * chromeScale)) {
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
                            fontSize = (19 * chromeScale).sp,
                            maxLines = 1
                        )
                    }
                }
                LazyColumn(state = listState) {
                    itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                        PlayerContextMenuRow(
                            item = item,
                            chromeScale = chromeScale,
                            enabled = isOpen,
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
                                fontSize = (19 * chromeScale).sp,
                                modifier = Modifier.padding(horizontal = 26.dp * chromeScale, vertical = 10.dp * chromeScale)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerContextMenuRow(
    item: PlayerMenuItem,
    chromeScale: Float,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(percent = 50)
    val foreground by animateColorAsState(
        if (focused) Color(0xFF141414) else Color.White.copy(alpha = 0.93f),
        tween(125), label = "player-menu-text"
    )
    val background by animateColorAsState(
        if (focused) Color(0xFFF0F0F0) else Color.Transparent,
        tween(125), label = "player-menu-focus"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 70.dp * chromeScale)
            .clip(shape)
            .background(background)
            .onFocusChanged { focused = it.isFocused }
            .semantics { selected = item.selected }
            .clickable(interactionSource = null, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp * chromeScale, vertical = 8.dp * chromeScale),
        horizontalArrangement = Arrangement.spacedBy(16.dp * chromeScale),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(28.dp * chromeScale), contentAlignment = Alignment.Center) {
            if (item.selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(28.dp * chromeScale)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = item.label,
                color = foreground,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (24 * chromeScale).sp,
                lineHeight = (30 * chromeScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.description.isNullOrBlank()) {
                Text(
                    text = item.description,
                    color = foreground.copy(alpha = 0.68f),
                    fontFamily = InterFamily,
                    fontSize = (19 * chromeScale).sp,
                    lineHeight = (23 * chromeScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private class AbovePlayerButtonPosition(
    private val gap: Int,
    private val margin: Int,
    private val trailingOverhang: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maximumX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        return IntOffset(
            x = (anchorBounds.right + trailingOverhang - popupContentSize.width).coerceIn(margin, maximumX),
            y = (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(margin)
        )
    }
}
