package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.ui.components.AvatarInitials
import com.nuvio.tv.ui.components.TvMediaShelf
import com.nuvio.tv.ui.components.mediaShelfFocus
import com.nuvio.tv.ui.components.mediaCardFocusScale
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.components.contentRowTitleColor
import com.nuvio.tv.ui.util.contentTextDirection

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import com.nuvio.tv.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import com.nuvio.tv.bigPictureRailFocusTarget
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nuvio.tv.domain.model.MetaCastMember

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun CastSection(
    title: String,
    headerAlpha: () -> Float,
    cast: List<MetaCastMember>,
    listState: LazyListState,
    isCharacterCast: Boolean,
    modifier: Modifier = Modifier,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    sectionFocusRequester: FocusRequester? = null,
    restorePersonId: Int? = null,
    restoreFocusToken: Int = 0,
    blockDefaultRestore: Boolean = false,
    lastFocusedPersonKey: String? = null,
    onLastFocusedPersonKeyChange: (String) -> Unit = {},
    onRestoreFocusHandled: () -> Unit = {},
    onCastMemberFocused: (MetaCastMember) -> Unit = {},
    onCastMemberClick: (MetaCastMember) -> Unit = {},
    windowResetKey: String? = null,
    onRowFocusChanged: (Boolean) -> Unit = {}
) {
    if (cast.isEmpty()) return

    val castIds = remember(cast, isCharacterCast) {
        cast.map { member ->
            val identity = if (isCharacterCast) member.name else member.tmdbId ?: member.name
            "cast:$identity:${member.character.orEmpty()}"
        }
    }
    listState.keepDetailRowWindow(
        itemIds = castIds,
        lazyKeyAt = { index -> cast.getOrNull(index)?.let { castMemberLazyKey(index, it) } },
        resetKey = windowResetKey
    )

    val firstItemFocusRequester = remember { FocusRequester() }
    val itemFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var restoreTargetRequester by remember { mutableStateOf(firstItemFocusRequester) }
    val lastFocusedRequester = remember(lastFocusedPersonKey, castIds) {
        val key = lastFocusedPersonKey?.replaceFirst("leading:", "cast:")
        if (key == null || key == castIds.first() || key !in castIds) {
            firstItemFocusRequester
        } else {
            itemFocusRequesters.getOrPut(key) { FocusRequester() }
        }
    }

    LaunchedEffect(castIds) {
        itemFocusRequesters.keys.retainAll(castIds.toSet())
    }

    // Track whether a restore is pending so focusRestorer can use the correct fallback
    var restorePending by remember { mutableStateOf(false) }
    var holdRestoreScrollSuppress by remember { mutableStateOf(false) }
    val suppressRestoreScroll = holdRestoreScrollSuppress ||
        (restoreFocusToken > 0 && restorePersonId != null)
    val restoreNoScrollResponder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
            override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
        }
    }
    val restoreItemModifier = if (suppressRestoreScroll) {
        Modifier.bringIntoViewResponder(restoreNoScrollResponder)
    } else {
        Modifier
    }

    // Only react to restoreFocusToken changes (triggered on ON_RESUME).
    // restorePersonId/cast lists are read inside but not used as keys to avoid
    // triggering scroll at the moment of click (before navigation happens).
    LaunchedEffect(restoreFocusToken) {
        if (restoreFocusToken <= 0 || restorePersonId == null) {
            restorePending = false
            holdRestoreScrollSuppress = false
            return@LaunchedEffect
        }
        val rememberedIndex = lastFocusedPersonKey?.let(castIds::indexOf) ?: -1
        val castIndex = rememberedIndex.takeIf { cast.getOrNull(it)?.tmdbId == restorePersonId }
            ?: cast.indexOfFirst { it.tmdbId == restorePersonId }
        if (castIndex < 0) {
            restorePending = false
            holdRestoreScrollSuppress = false
            return@LaunchedEffect
        }
        val targetRequester = if (castIndex == 0) {
            firstItemFocusRequester
        } else {
            itemFocusRequesters.getOrPut(castIds[castIndex]) { FocusRequester() }
        }
        restoreTargetRequester = targetRequester
        restorePending = true
        holdRestoreScrollSuppress = true
        targetRequester.requestFocusAfterFrames()
        repeat(2) { withFrameNanos { } }
        holdRestoreScrollSuppress = false
        onRestoreFocusHandled()
    }

    val layout = currentBigPictureDetailLayout()
    val cardSize = layout.mediaDp(192f)
    val currentUpFocusRequester by rememberUpdatedState(upFocusRequester)
    val currentDownFocusRequester by rememberUpdatedState(downFocusRequester)

    val itemFocusPropertiesModifier = if (currentUpFocusRequester != null || currentDownFocusRequester != null) {
        Modifier.focusProperties {
            if (currentUpFocusRequester != null) up = currentUpFocusRequester!!
            if (currentDownFocusRequester != null) down = currentDownFocusRequester!!
        }
    } else {
        Modifier
    }

    TvMediaShelf(
        title = title,
        scale = layout.mediaScale,
        state = listState,
        cardWidth = cardSize,
        bottomPadding = layout.dp(8),
        restoreFocus = false,
        enableHeldScroll = !restorePending,
        headerAlpha = headerAlpha,
        modifier = modifier,
        rowModifier = Modifier.detailRowNavigation()
            .then(if (sectionFocusRequester != null) Modifier.focusRequester(sectionFocusRequester) else Modifier)
            .onFocusChanged { onRowFocusChanged(it.hasFocus) }
            .focusRestorer {
                when {
                    restorePending -> restoreTargetRequester
                    blockDefaultRestore -> FocusRequester.Cancel
                    else -> lastFocusedRequester
                }
            }
            .focusGroup()
    ) {
        itemsIndexed(
            items = cast,
            key = { index, member -> castMemberLazyKey(index, member) }
        ) { index, member ->
            val isRestoreTarget = member.tmdbId == restorePersonId
            val focusKey = castIds[index]
            val focusRequester = if (index == 0) {
                firstItemFocusRequester
            } else {
                remember(focusKey) { itemFocusRequesters.getOrPut(focusKey) { FocusRequester() } }
            }

            Box(modifier = restoreItemModifier) {
                CastMemberItem(
                    member = member,
                    modifier = Modifier.mediaShelfFocus(index)
                        .bigPictureRailFocusTarget(focusRequester)
                        .then(itemFocusPropertiesModifier),
                    cardSize = cardSize,
                    onFocused = {
                        onLastFocusedPersonKeyChange(focusKey)
                        onCastMemberFocused(member)
                        if (isRestoreTarget && restoreFocusToken > 0) {
                            restorePending = false
                        }
                    },
                    onClick = { onCastMemberClick(member) }
                )
            }
        }
    }
}

private fun castMemberLazyKey(index: Int, member: MetaCastMember): String =
    index.toString() + "|" + (member.tmdbId?.toString() ?: member.name) + "|" +
        (member.character ?: "") + "|" + (member.photo ?: "")

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CastMemberItem(
    member: MetaCastMember,
    modifier: Modifier = Modifier,
    cardSize: Dp,
    onFocused: () -> Unit = {},
    onClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val cardSizePx = remember(cardSize, density) {
        with(density) { (cardSize * CAST_FOCUS_SCALE).roundToPx() }.coerceAtLeast(1)
    }
    val layout = currentBigPictureDetailLayout()
    val nameStyle = detailTextStyle(19, 24, androidx.compose.ui.text.font.FontWeight.Medium)
    val characterStyle = detailTextStyle(16, 20, androidx.compose.ui.text.font.FontWeight.Medium)
    val photo = member.photo
    val photoModel = remember(context, photo, cardSizePx) {
        photo?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(false)
                .size(width = cardSizePx, height = cardSizePx)
                .build()
        }
    }

    var isFocused by remember { mutableStateOf(false) }
    var unscaledCardBounds by remember(member.tmdbId, member.name) { mutableStateOf<Rect?>(null) }
    val shelfFocusBoundsReporter = com.nuvio.tv.ui.components.LocalShelfCardFocusBoundsReporter.current
    var photoFailed by remember(photo) { mutableStateOf(false) }
    val focusScale by mediaCardFocusScale(isFocused, CAST_FOCUS_SCALE)
    val labelDrop = cardSize * ((CAST_FOCUS_SCALE - 1f) / 2f)

    Column(
        modifier = Modifier.width(cardSize).zIndex(if (isFocused) 1f else 0f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // The visible name/character live in the sibling Column below and the portrait carries the
        // photo's description, so the focusable card replaces all of them with one stable name:
        // the person plus their character. With no photo the card would otherwise degrade to the
        // fallback initial ("N" or "?").
        val cardDescription = member.character
            ?.takeIf { it.isNotBlank() }
            ?.let { "${member.name}, $it" }
            ?: member.name
        Card(
            onClick = onClick,
            modifier = modifier
                .size(cardSize)
                .align(Alignment.CenterHorizontally)
                .then(
                    if (shelfFocusBoundsReporter == null) Modifier
                    else Modifier.onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInWindow()
                        unscaledCardBounds = bounds
                        if (isFocused) {
                            shelfFocusBoundsReporter(bounds, CAST_FOCUS_SCALE, 0f)
                        }
                    }
                )
                .onFocusChanged { state ->
                    isFocused = state.isFocused
                    if (state.isFocused) {
                        onFocused()
                        unscaledCardBounds?.let { bounds ->
                            shelfFocusBoundsReporter?.invoke(bounds, CAST_FOCUS_SCALE, 0f)
                        }
                    } else {
                        shelfFocusBoundsReporter?.invoke(null, 1f, 0f)
                    }
                }
                .graphicsLayer { scaleX = focusScale; scaleY = focusScale }
                .clearAndSetSemantics {
                    contentDescription = cardDescription
                    role = Role.Button
                },
            shape = CardDefaults.shape(
                shape = CircleShape
            ),
            colors = CardDefaults.colors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            border = CardDefaults.border(focusedBorder = Border.None),
            scale = CardDefaults.scale(focusedScale = 1f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(layout.mediaDp(8f), CircleShape)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val currentBgColor = Color(0xFF797979)
                val bgPainter = remember(currentBgColor) { androidx.compose.ui.graphics.painter.ColorPainter(currentBgColor) }

                if (photoModel != null && !photoFailed) {
                    AsyncImage(
                        model = photoModel,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        placeholder = bgPainter,
                        onError = { photoFailed = true }
                    )
                } else {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.fillMaxSize().background(currentBgColor),
                        contentAlignment = Alignment.Center
                    ) {
                        AvatarInitials(member.name, cardSize)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(layout.mediaDp(12f)))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = labelDrop)
                .offset { IntOffset(x = 0, y = (cardSize.toPx() * (focusScale - 1f) / 2f).roundToInt()) }
        ) {
            Text(
                text = member.name,
                style = nameStyle,
                color = contentRowTitleColor(isFocused),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val character = member.character
            if (!character.isNullOrBlank()) {
                val displayCharacter = when {
                    character.equals("Creator", ignoreCase = true) -> stringResource(R.string.cast_role_creator)
                    character.equals("Director", ignoreCase = true) -> stringResource(R.string.cast_role_director)
                    character.equals("Writer", ignoreCase = true) -> stringResource(R.string.cast_role_writer)
                    else -> character
                }
                Spacer(modifier = Modifier.height(layout.mediaDp(3f)))
                Text(
                    text = displayCharacter,
                    style = characterStyle.copy(
                        textDirection = displayCharacter.contentTextDirection()
                    ),
                    color = Color.White.copy(alpha = if (isFocused) 1f else 0.56f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private const val CAST_FOCUS_SCALE = 300f / 260f
