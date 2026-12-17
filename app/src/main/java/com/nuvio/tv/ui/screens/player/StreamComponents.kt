@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class
)

package com.nuvio.tv.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import com.nuvio.tv.core.streams.StreamBadgePlacement
import com.nuvio.tv.core.streams.StreamFormatBadgeCatalog
import com.nuvio.tv.core.streams.StreamSourceCardMetadata
import com.nuvio.tv.core.streams.StreamSourceCardPresentation
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamBadge
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.SourceChipItem
import com.nuvio.tv.ui.components.SourceChipStatus
import com.nuvio.tv.ui.components.SourceStatusFilterChip
import com.nuvio.tv.ui.components.StreamBadgeChips
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.util.toAbsoluteAlignment
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch as coroutineLaunch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.nuvio.tv.ui.components.RefreshFilterChip
import com.nuvio.tv.R
import com.nuvio.tv.ui.screens.stream.PickerSourceChip

@Composable
internal fun StreamItem(
    stream: Stream,
    focusRequester: FocusRequester? = null,
    requestInitialFocus: Boolean = true,
    isCurrentStream: Boolean = false,
    showFileSizeBadges: Boolean = true,
    showAddonLogo: Boolean = true,
    streamPickerStyle: Boolean = false,
    badgePlacement: StreamBadgePlacement = StreamBadgePlacement.BOTTOM,
    onClick: () -> Unit,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    onUpKey: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val unknownStreamLabel = stringResource(R.string.stream_unknown)
    val cardMetadata = remember(stream, streamPickerStyle) {
        if (streamPickerStyle) StreamSourceCardPresentation.from(stream) else StreamSourceCardMetadata.EMPTY
    }
    val streamName = remember(stream, cardMetadata.fileName, unknownStreamLabel, streamPickerStyle) {
        if (!streamPickerStyle) {
            return@remember stream.getDisplayNameOrNull() ?: unknownStreamLabel
        }
        cardMetadata.fileName.takeIf(String::isNotBlank) ?: unknownStreamLabel
    }
    val detectedBadges by produceState(
        initialValue = emptyList<StreamBadge>(),
        stream,
        context,
        streamPickerStyle
    ) {
        value = if (streamPickerStyle) {
            withContext(Dispatchers.Default) {
                StreamFormatBadgeCatalog.detect(context, stream)
            }
        } else {
            emptyList()
        }
    }
    val cardBadges = remember(detectedBadges, stream.badges, streamPickerStyle) {
        if (streamPickerStyle) {
            (detectedBadges + stream.badges).distinctBy { badge ->
                badge.imageURL.takeIf(String::isNotBlank) ?: badge.name.lowercase()
            }
        } else {
            stream.badges
        }
    }
    val fileSizeBytes = if (streamPickerStyle) null else stream.behaviorHints?.videoSize
    val hasBadges = if (streamPickerStyle) {
        cardBadges.isNotEmpty()
    } else {
        stream.badges.isNotEmpty() || (showFileSizeBadges && fileSizeBytes != null)
    }
    val streamDescription = remember(stream) { stream.getDisplayDescription() }
    val sourceLabel = remember(stream.addonName, stream.pluginSourceName, unknownStreamLabel) {
        val addonName = stream.addonName.trim()
        val pluginSource = stream.pluginSourceName
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(addonName, ignoreCase = true) }
        listOfNotNull(addonName.takeIf(String::isNotEmpty), pluginSource)
            .joinToString(" · ")
            .ifBlank { unknownStreamLabel }
    }
    val sourceSummary = stringResource(R.string.sources_presented_by, sourceLabel)
    val sizeLabel = when {
        cardMetadata.sizeBytes != null && cardMetadata.folderSizeBytes != null -> stringResource(
            R.string.sources_size_with_folder,
            android.text.format.Formatter.formatFileSize(context, cardMetadata.sizeBytes),
            android.text.format.Formatter.formatFileSize(context, cardMetadata.folderSizeBytes)
        )
        cardMetadata.sizeBytes != null -> stringResource(
            R.string.sources_size_detail,
            android.text.format.Formatter.formatFileSize(context, cardMetadata.sizeBytes)
        )
        cardMetadata.folderSizeBytes != null -> stringResource(
            R.string.sources_folder_size_detail,
            android.text.format.Formatter.formatFileSize(context, cardMetadata.folderSizeBytes)
        )
        else -> null
    }
    val metadataLine = listOfNotNull(
        sizeLabel,
        cardMetadata.indexer?.let { stringResource(R.string.sources_indexer_detail, it) },
        cardMetadata.durationSeconds?.let {
            stringResource(R.string.sources_duration_detail, formatStreamDuration(it))
        }
    ).joinToString(" · ")
    val languagesLabel = cardMetadata.languages
        .takeIf { it.isNotEmpty() }
        ?.let { stringResource(R.string.sources_languages_detail, it.joinToString(", ")) }
    val subtitlesLabel = cardMetadata.subtitles
        .takeIf { it.isNotEmpty() }
        ?.let { stringResource(R.string.sources_subtitles_detail, it.joinToString(", ")) }
    val languageLine = listOfNotNull(languagesLabel, subtitlesLabel).joinToString(" · ")
    val seedersColor = when {
        cardMetadata.seeders == null -> NuvioTheme.extendedColors.textSecondary
        cardMetadata.seeders == 0 -> NuvioTheme.colors.Error
        cardMetadata.seeders < 10 -> Color(0xFFFFC46B)
        else -> Color(0xFF8ED9A2)
    }
    // Pre-upscale: decode at 2× target pixels so the hardware compositor
    // has enough pixel data for smooth edges inside Card RenderNodes.
    val logoDecodeSize = remember(density) {
        with(density) { NuvioTheme.spacing.xxl.roundToPx() } * 2
    }
    val addonLogoModel = remember(context, stream.addonLogo, logoDecodeSize) {
        stream.addonLogo?.let { logo ->
            ImageRequest.Builder(context)
                .data(logo)
                .size(width = logoDecodeSize, height = logoDecodeSize)
                .memoryCacheKey("${logo}_${logoDecodeSize}x${logoDecodeSize}")
                .crossfade(true)
                .build()
        }
    }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null && requestInitialFocus) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                onFocusChanged?.invoke(it.isFocused)
            }
            .then(if (onUpKey != null) Modifier.onKeyEvent { event ->
                if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN &&
                    event.key == Key.DirectionUp) {
                    onUpKey(); true
                } else false
            } else Modifier),
        colors = CardDefaults.colors(
            containerColor = NuvioTheme.colors.BackgroundElevated,
            focusedContainerColor = NuvioTheme.colors.BackgroundElevated
        ),
        shape = CardDefaults.shape(shape = RoundedCornerShape(NuvioTheme.radii.md)),
        border = CardDefaults.border(
            border = Border(
                border = BorderStroke(
                    NuvioTheme.spacing.hairline,
                    if (isCurrentStream) NuvioTheme.colors.Primary.copy(alpha = 0.65f) else Color.Transparent
                ),
                shape = RoundedCornerShape(NuvioTheme.radii.md)
            ),
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = RoundedCornerShape(NuvioTheme.radii.md)
            )
        ),
        scale = CardDefaults.scale(focusedScale = 1.04f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NuvioTheme.spacing.lg),
            verticalAlignment = if (streamPickerStyle) Alignment.Top else Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.lg)
        ) {
            if (showAddonLogo && streamPickerStyle) {
                if (addonLogoModel != null) {
                    AsyncImage(
                        model = addonLogoModel,
                        contentDescription = null,
                        modifier = Modifier
                            .size(NuvioTheme.spacing.xxl)
                            .clip(RoundedCornerShape(NuvioTheme.radii.xs)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(NuvioTheme.spacing.xxl)
                            .clip(RoundedCornerShape(NuvioTheme.radii.xs))
                            .background(NuvioTheme.colors.BackgroundCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stream.addonName.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = NuvioTheme.extendedColors.textTertiary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs)
            ) {
                if (hasBadges && badgePlacement == StreamBadgePlacement.TOP) {
                    StreamBadgeChips(
                        badges = cardBadges,
                        fileSizeBytes = fileSizeBytes,
                        showFileSizeBadge = showFileSizeBadges
                    )
                    Spacer(modifier = Modifier.height(NuvioTheme.spacing.xxs))
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.align(streamName.contentTextDirection().toAbsoluteAlignment()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
                    ) {
                        if (streamPickerStyle && cardMetadata.isPriority) {
                            Text(
                                text = "⚡",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFFFC46B)
                            )
                            Text(
                                text = stringResource(R.string.sources_priority),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFFC46B)
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelMedium,
                                color = NuvioTheme.extendedColors.textSecondary
                            )
                        }
                        Text(
                            text = streamName,
                            modifier = if (streamPickerStyle) Modifier.weight(1f) else Modifier,
                            style = MaterialTheme.typography.titleMedium.copy(
                                textDirection = streamName.contentTextDirection()
                            ),
                            color = NuvioTheme.colors.TextPrimary,
                            maxLines = if (streamPickerStyle) 2 else Int.MAX_VALUE,
                            overflow = if (streamPickerStyle) TextOverflow.Ellipsis else TextOverflow.Clip
                        )

                        if (isCurrentStream) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(NuvioTheme.colors.Primary.copy(alpha = 0.2f))
                                    .padding(horizontal = NuvioTheme.spacing.sm, vertical = NuvioTheme.spacing.xs)
                            ) {
                                Text(
                                    text = stringResource(R.string.sources_playing),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NuvioTheme.colors.Primary
                                )
                            }
                        }
                    }
                }

                if (streamPickerStyle) {
                    Text(
                        text = sourceSummary,
                        style = MaterialTheme.typography.bodySmall.copy(
                            textDirection = sourceSummary.contentTextDirection()
                        ),
                        color = NuvioTheme.extendedColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    streamDescription?.let { description ->
                        if (description != streamName) {
                            Text(
                                text = description,
                                modifier = Modifier.align(description.contentTextDirection().toAbsoluteAlignment()),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = description.contentTextDirection()
                                ),
                                color = NuvioTheme.extendedColors.textSecondary
                            )
                        }
                    }
                }

                if (streamPickerStyle && metadataLine.isNotBlank()) {
                    Text(
                        text = metadataLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = NuvioTheme.extendedColors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (streamPickerStyle && cardMetadata.isTorrent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
                    ) {
                        Text(
                            text = cardMetadata.seeders?.let {
                                stringResource(R.string.sources_seeders_count, it)
                            } ?: stringResource(R.string.sources_seeders_unknown),
                            style = MaterialTheme.typography.labelMedium,
                            color = seedersColor
                        )
                        Text(
                            text = stringResource(R.string.sources_torrent),
                            style = MaterialTheme.typography.labelMedium,
                            color = NuvioTheme.extendedColors.textSecondary
                        )
                    }
                }

                if (streamPickerStyle && languageLine.isNotBlank()) {
                    Text(
                        text = languageLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = NuvioTheme.extendedColors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasBadges && badgePlacement == StreamBadgePlacement.BOTTOM) {
                    StreamBadgeChips(
                        badges = cardBadges,
                        fileSizeBytes = fileSizeBytes,
                        showFileSizeBadge = showFileSizeBadges,
                        modifier = Modifier.padding(top = NuvioTheme.spacing.xxs)
                    )
                }
            }

            if (showAddonLogo && !streamPickerStyle) {
                Column(horizontalAlignment = Alignment.End) {
                    if (addonLogoModel != null) {
                        AsyncImage(
                            model = addonLogoModel,
                            // Decorative; the adjacent addon label carries the provider name.
                            contentDescription = null,
                            modifier = Modifier
                                .size(NuvioTheme.spacing.xxl)
                                .clip(RoundedCornerShape(NuvioTheme.radii.xs)),
                            contentScale = ContentScale.Fit
                        )
                    }

                    Spacer(modifier = Modifier.height(NuvioTheme.spacing.xs))

                    Text(
                        text = stream.addonName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            textDirection = stream.addonName.contentTextDirection()
                        ),
                        color = NuvioTheme.extendedColors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatStreamDuration(durationSeconds: Long): String {
    val totalSeconds = durationSeconds.coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = totalSeconds % 3600 / 60
    val seconds = totalSeconds % 60
    return listOfNotNull(
        hours.takeIf { it > 0 }?.let { "${it}h" },
        minutes.takeIf { it > 0 }?.let { "${it}m" },
        seconds.takeIf { it > 0 && hours == 0L && minutes == 0L }?.let { "${it}s" }
    ).joinToString(" ").ifBlank { "0s" }
}

/**
 * Chips sit in a LazyRow, so a chip scrolled out of view has no focus node and
 * requestFocus() on it fails without moving focus. Scroll it into the row first.
 */
internal suspend fun LazyListState.focusChip(index: Int, chipFocusRequesters: List<FocusRequester>): Boolean {
    val requester = chipFocusRequesters.getOrNull(index) ?: return false
    if (layoutInfo.visibleItemsInfo.none { it.index == index }) {
        scrollToItem(index)
        withFrameNanos {}
    }
    return runCatching { requester.requestFocus() }.getOrDefault(false)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun AddonFilterChips(
    addons: List<String>,
    sourceChips: List<SourceChipItem> = emptyList(),
    selectedAddon: String?,
    isStillFetching: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onAddonSelected: (String?) -> Unit,
    externalFocusRequesters: List<FocusRequester>? = null,
    externalOrderedNames: List<String>? = null,
    onUpKey: (() -> Unit)? = null,
    onFocusIndexChanged: (Int) -> Unit = {},
    chipListState: LazyListState = rememberLazyListState(),
    debugTag: String = "AddonFilterChips",
    streamCounts: Map<String, Int> = emptyMap(),
    refreshAfterAll: Boolean = false,
    pickerStyle: Boolean = false,
    sourceLogos: Map<String, String?> = emptyMap()
) {
    val openRail = com.nuvio.tv.LocalBigPictureOpenRail.current
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val chipMap = sourceChips.associateBy { it.name }
    val orderedNames = externalOrderedNames ?: remember(addons, sourceChips) {
        buildList {
            addAll(addons)
            sourceChips.forEach { chip -> if (chip.name !in this) add(chip.name) }
        }
    }
    val hasRefresh = onRefresh != null
    val refreshChipIndex = if (!hasRefresh) -1 else if (refreshAfterAll) 1 else 0
    val allChipIndex = if (hasRefresh && !refreshAfterAll) 1 else 0
    val refreshFocusRequester = remember { FocusRequester() }
    val allFocusRequester = remember { FocusRequester() }
    val addonFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val focusRequesters = externalFocusRequesters ?: remember(orderedNames) {
        buildList {
            if (hasRefresh && !refreshAfterAll) add(refreshFocusRequester)
            add(allFocusRequester)
            if (hasRefresh && refreshAfterAll) add(refreshFocusRequester)
            orderedNames.forEach { addon ->
                add(addonFocusRequesters.getOrPut(addon) { FocusRequester() })
            }
        }
    }

    var chipRowHasFocus by remember { mutableStateOf(false) }
    var refreshHasFocus by remember { mutableStateOf(false) }
    var focusedChipIndex by remember { mutableStateOf(
        if (hasRefresh) {
            if (selectedAddon == null) allChipIndex else (orderedNames.indexOf(selectedAddon) + 2).coerceAtLeast(2)
        } else {
            if (selectedAddon == null) 0 else (orderedNames.indexOf(selectedAddon) + 1).coerceAtLeast(0)
        }
    ) }
    LaunchedEffect(selectedAddon, orderedNames) {
        if (refreshHasFocus || (hasRefresh && focusedChipIndex == refreshChipIndex)) return@LaunchedEffect
        val maxIndex = if (hasRefresh) orderedNames.size + 1 else orderedNames.size
        if (focusedChipIndex > maxIndex) {
            focusedChipIndex = maxIndex.coerceAtLeast(allChipIndex)
        }
        val currentAddonAtFocus = when {
            focusedChipIndex == allChipIndex -> null
            hasRefresh -> orderedNames.getOrNull(focusedChipIndex - 2)
            else -> orderedNames.getOrNull(focusedChipIndex - 1)
        }
        if (currentAddonAtFocus == selectedAddon) return@LaunchedEffect
        val idx = if (hasRefresh) {
            if (selectedAddon == null) allChipIndex else (orderedNames.indexOf(selectedAddon) + 2).coerceAtLeast(2)
        } else {
            if (selectedAddon == null) 0 else (orderedNames.indexOf(selectedAddon) + 1).coerceAtLeast(0)
        }
        focusedChipIndex = idx.coerceIn(0, maxIndex)
        // When orderedNames changed (new addon arrived) and chip row has focus,
        // move actual focus to the correct chip so highlight doesn't stick on the wrong one.
        if (chipRowHasFocus) {
            withFrameNanos {}
            chipListState.focusChip(idx, focusRequesters)
        }
    }
    val scope = rememberCoroutineScope()
    val lastKeyRepeatDispatchRef = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    fun moveFocusTo(targetIndex: Int) {
        focusedChipIndex = targetIndex
        if (hasRefresh && targetIndex == refreshChipIndex) {
            refreshHasFocus = true
            scope.coroutineLaunch {
                withFrameNanos {}
                chipListState.focusChip(refreshChipIndex, focusRequesters)
            }
            return
        }

        refreshHasFocus = false
        val selectedFilter = when {
            targetIndex == allChipIndex -> null
            hasRefresh -> orderedNames.getOrNull(targetIndex - 2)
            else -> orderedNames.getOrNull(targetIndex - 1)
        }
        onAddonSelected(selectedFilter)
        scope.coroutineLaunch {
            withFrameNanos {}
            chipListState.focusChip(targetIndex, focusRequesters)
        }
    }

    // While focus is in the results, keep the selected chip in view so the row
    // shows it and it can take focus again.
    LaunchedEffect(focusedChipIndex) {
        val visibleItems = chipListState.layoutInfo.visibleItemsInfo
        if (focusedChipIndex >= 0 && !chipRowHasFocus &&
            visibleItems.isNotEmpty() && visibleItems.none { it.index == focusedChipIndex }
        ) {
            chipListState.scrollToItem(focusedChipIndex)
        }
    }

    // When the selected addon is removed, switch filter to the last available addon
    LaunchedEffect(selectedAddon, orderedNames) {
        if (selectedAddon != null && selectedAddon !in orderedNames) {
            val fallbackIndex = if (orderedNames.isEmpty()) {
                allChipIndex
            } else {
                orderedNames.size + if (hasRefresh) 1 else 0
            }
            moveFocusTo(fallbackIndex)
        }
    }

    NuvioLazyRow(
        state = chipListState,
        horizontalArrangement = Arrangement.spacedBy(if (pickerStyle) 8.dp else NuvioTheme.spacing.lg),
        contentPadding = if (pickerStyle) PaddingValues() else PaddingValues(horizontal = NuvioTheme.spacing.sm, vertical = NuvioTheme.spacing.xs),
        modifier = Modifier
            .onFocusChanged { focusState ->
                val hasFocus = focusState.hasFocus
                if (hasFocus && !chipRowHasFocus && isRtl) {
                    scope.coroutineLaunch {
                        withFrameNanos {}
                        chipListState.focusChip(focusedChipIndex, focusRequesters)
                    }
                }
                chipRowHasFocus = hasFocus
            }
            .onKeyEvent { event ->
                if (event.nativeKeyEvent.action != android.view.KeyEvent.ACTION_DOWN) return@onKeyEvent false

                // Throttle rapid key repeats (long-press)
                if (event.nativeKeyEvent.repeatCount > 0) {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastKeyRepeatDispatchRef.get() < 112L) return@onKeyEvent true
                    lastKeyRepeatDispatchRef.set(now)
                }

                if (event.key == androidx.compose.ui.input.key.Key.DirectionUp && onUpKey != null) {
                    onUpKey()
                    return@onKeyEvent true
                }

                val lastIndex = if (hasRefresh) orderedNames.size + 1 else orderedNames.size
                val currentIdx = focusedChipIndex.coerceIn(0, lastIndex)
                when (event.key) {
                    androidx.compose.ui.input.key.Key.DirectionLeft -> {
                        if (isRtl) {
                            if (currentIdx < lastIndex) { moveFocusTo(currentIdx + 1); true } else true
                        } else {
                            if (currentIdx > 0) {
                                moveFocusTo(currentIdx - 1)
                            } else if (pickerStyle && event.nativeKeyEvent.repeatCount == 0) {
                                openRail()
                            }
                            true
                        }
                    }
                    androidx.compose.ui.input.key.Key.DirectionRight -> {
                        if (isRtl) {
                            if (currentIdx > 0) {
                                moveFocusTo(currentIdx - 1)
                            } else if (pickerStyle && event.nativeKeyEvent.repeatCount == 0) {
                                openRail()
                            }
                            true
                        } else {
                            if (currentIdx < lastIndex) { moveFocusTo(currentIdx + 1); true } else true
                        }
                    }
                    else -> false
                }
            }
    ) {
        if (onRefresh != null && !refreshAfterAll) {
            item {
                RefreshFilterChip(
                    onClick = onRefresh,
                    isLoading = isStillFetching,
                    onFocusChanged = { isFocused ->
                        refreshHasFocus = isFocused
                        if (isFocused) {
                            focusedChipIndex = refreshChipIndex
                            onFocusIndexChanged(refreshChipIndex)
                        }
                    },
                    modifier = Modifier
                        .focusRequester(focusRequesters[refreshChipIndex])
                        .focusProperties { canFocus = focusedChipIndex == refreshChipIndex }
                )
            }
        }

        item {
            val isAllSelected = selectedAddon == null && !refreshHasFocus
            if (pickerStyle) {
                PickerSourceChip(
                    name = stringResource(R.string.picker_all_sources),
                    count = streamCounts.values.sum().takeIf { streamCounts.isNotEmpty() },
                    logo = null,
                    selected = isAllSelected,
                    selectable = true,
                    modifier = Modifier.focusRequester(focusRequesters[allChipIndex])
                        .onFocusChanged {
                            if (it.isFocused) {
                                focusedChipIndex = allChipIndex
                                onFocusIndexChanged(allChipIndex)
                            }
                        },
                    onClick = { onAddonSelected(null) }
                )
                return@item
            }
            SourceStatusFilterChip(
                name = stringResource(R.string.stream_filter_all),
                count = streamCounts.values.sum().takeIf { streamCounts.isNotEmpty() },
                isSelected = isAllSelected,
                status = SourceChipStatus.SUCCESS,
                isSelectable = true,
                onClick = { onAddonSelected(null) },
                modifier = Modifier
                    .focusRequester(focusRequesters[allChipIndex])
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedChipIndex = allChipIndex
                            refreshHasFocus = false
                            onFocusIndexChanged(allChipIndex)
                        }
                    }
            )
        }

        if (onRefresh != null && refreshAfterAll) {
            item {
                RefreshFilterChip(
                    onClick = onRefresh,
                    isLoading = isStillFetching,
                    onFocusChanged = { isFocused ->
                        refreshHasFocus = isFocused
                        if (isFocused) {
                            focusedChipIndex = refreshChipIndex
                            onFocusIndexChanged(refreshChipIndex)
                        }
                    },
                    modifier = Modifier
                        .focusRequester(focusRequesters[refreshChipIndex])
                        .focusProperties { canFocus = focusedChipIndex == refreshChipIndex }
                )
            }
        }

        items(orderedNames.size) { i ->
            val addon = orderedNames[i]
            val chipStatus = chipMap[addon]?.status ?: SourceChipStatus.SUCCESS
            val isSelectable = addon in addons && chipStatus == SourceChipStatus.SUCCESS
            val requesterIdx = if (hasRefresh) i + 2 else i + 1
            if (pickerStyle) {
                PickerSourceChip(
                    name = addon,
                    count = streamCounts[addon],
                    logo = sourceLogos[addon],
                    selected = selectedAddon == addon,
                    selectable = isSelectable,
                    modifier = Modifier.focusRequester(focusRequesters[requesterIdx])
                        .onFocusChanged {
                            if (it.isFocused) {
                                focusedChipIndex = requesterIdx
                                onFocusIndexChanged(requesterIdx)
                            }
                        },
                    onClick = { onAddonSelected(addon) }
                )
                return@items
            }
            SourceStatusFilterChip(
                name = addon,
                count = streamCounts[addon],
                isSelected = selectedAddon == addon,
                status = chipStatus,
                isSelectable = isSelectable,
                onClick = { if (isSelectable) onAddonSelected(addon) },
                modifier = Modifier
                    .focusRequester(focusRequesters[requesterIdx])
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedChipIndex = requesterIdx
                            refreshHasFocus = false
                            onFocusIndexChanged(requesterIdx)
                        }
                    }
            )
        }
    }
}
