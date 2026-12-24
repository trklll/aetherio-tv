package com.nuvio.tv.ui.screens.detail

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import com.nuvio.tv.bigPictureRailFocusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.remote.api.FeaturedDetailAward
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.EpisodeShuffleSettings
import com.nuvio.tv.domain.model.MDBListRatings
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.NextToWatch
import com.nuvio.tv.domain.model.StreamingPlatform
import com.nuvio.tv.ui.components.MDBListRatingsRow
import com.nuvio.tv.ui.theme.NuvioMotion
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.screens.player.playerGlassSurface
import com.nuvio.tv.ui.util.rememberLongPressKeyTracker
import com.nuvio.tv.ui.util.rememberRawSvgPainter

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun HeroContentSection(
    meta: Meta,
    isSeries: Boolean,
    nextToWatch: NextToWatch?,
    onPlayClick: () -> Unit,
    isPlayEnabled: Boolean,
    onPlayLongPress: (() -> Unit)?,
    isInLibrary: Boolean,
    onToggleLibrary: () -> Unit,
    isMovieWatched: Boolean,
    isMovieWatchedPending: Boolean,
    onToggleMovieWatched: () -> Unit,
    seriesMarkedWatched: Boolean,
    onToggleWholeSeries: ((Boolean) -> Unit)?,
    trailerAvailable: Boolean,
    onTrailerClick: () -> Unit,
    showRandomEpisodeButton: Boolean,
    episodeShuffle: EpisodeShuffleSettings,
    shuffleActionPending: Boolean,
    onRandomEpisodeClick: () -> Unit,
    hideLogoDuringTrailer: Boolean,
    mdbListRatings: MDBListRatings?,
    mdbListRatingOrder: List<String>,
    personalRating: Int?,
    featuredAward: FeaturedDetailAward?,
    onRate: (Int) -> Unit,
    onLoadArtwork: suspend (Boolean) -> List<String>,
    onSetArtwork: (Boolean, String?) -> Unit,
    isTrailerPlaying: Boolean,
    isBackgroundTrailerPlaying: Boolean,
    entryRevealElapsed: State<Float>,
    playButtonFocusRequester: FocusRequester,
    restorePlayFocusToken: Int,
    onHeroActionFocused: () -> Unit,
    onPlayFocusRestored: () -> Unit,
    onShowFullDescription: (FocusRequester) -> Unit,
    scrollFade: () -> Float,
    onEnterContent: () -> Boolean,
    onPlayManually: (() -> Unit)? = null,
    sourcePlatform: StreamingPlatform? = null
) {
    val layout = currentBigPictureDetailLayout()
    val heroContentBottomPadding = layout.dp(37)
    val viewportHeight = detailViewportHeight()
    val detailHeroHeight = if (isSeries) {
        layout.seriesHeroHeight(viewportHeight)
    } else {
        layout.heroHeight(viewportHeight)
    }
    val density = LocalDensity.current
    var heroLogoTop by remember(meta.id, detailHeroHeight) { mutableStateOf<Dp?>(null) }
    var trailerCopyHeight by remember(meta.id) { mutableStateOf(layout.dp(112)) }
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    val trailerViewportHeight = if (windowHeightPx > 0) with(density) { windowHeightPx.toDp() } else viewportHeight
    val heroHeight by animateDpAsState(
        if (isTrailerPlaying) viewportHeight else detailHeroHeight,
        tween(500), label = "detailHeroHeight"
    )
    val trailerLogoProgress by animateFloatAsState(
        targetValue = if (isTrailerPlaying && !hideLogoDuringTrailer) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "detailTrailerLogo"
    )
    val backgroundTrailerOffset by animateDpAsState(
        targetValue = if (isBackgroundTrailerPlaying) layout.dp(96) else 0.dp,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "detailBackgroundTrailerCopy"
    )
    val menuFocus = remember { FocusRequester() }
    val firstMenuItem = remember { FocusRequester() }
    val synopsisFocus = remember { FocusRequester() }
    val canReadMore = !meta.description.isNullOrBlank()
    var menuAnchor by remember(meta.id) { mutableStateOf<Rect?>(null) }
    var menuOpen by remember(meta.id) { mutableStateOf(false) }
    var pickLogo by remember(meta.id) { mutableStateOf<Boolean?>(null) }
    var synopsisFocused by remember { mutableStateOf(false) }
    val enterContent = Modifier.onPreviewKeyEvent {
        val key = it.nativeKeyEvent
        key.action == AndroidKeyEvent.ACTION_DOWN &&
            key.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN && onEnterContent()
    }
    val titleFade = Modifier.graphicsLayer {
        val progress = scrollFade()
        alpha = 1f - progress
        translationY = backgroundTrailerOffset.toPx() -
            layout.dp(26).toPx() * progress
    }
    val resumePosition = nextToWatch?.takeIf { it.isResume }?.watchProgress?.position?.takeIf { it > 0 }
    val playLabel = when {
        !isPlayEnabled -> stringResource(R.string.playback_unavailable)
        resumePosition != null -> stringResource(R.string.big_picture_detail_resume, formatDetailResumeTime(resumePosition))
        else -> stringResource(R.string.hero_play)
    }

    Box(Modifier.fillMaxWidth().height(heroHeight)) {
        if (isTrailerPlaying) {
            if (!hideLogoDuringTrailer) {
                val logoTop = heroLogoTop ?: detailHeroHeight - layout.dp(195)
                Column(
                    Modifier.align(Alignment.TopStart)
                        .padding(start = layout.gutter)
                        .onSizeChanged { trailerCopyHeight = with(density) { it.height.toDp() } }
                        .graphicsLayer {
                            val start = logoTop.coerceAtLeast(0.dp)
                            val end = (trailerViewportHeight - trailerCopyHeight - layout.dp(64))
                                .coerceAtLeast(start)
                            translationY = (start + (end - start) * trailerLogoProgress).toPx()
                        }
                ) {
                    DetailHeroArtworkTitle(meta.name, meta.logo)
                    Text(
                        stringResource(R.string.hero_press_back_trailer),
                        color = Color.White.copy(alpha = 0.7f), style = detailTextStyle(13, 19)
                    )
                }
            }
        } else {
            DetailHeroCopy(
                title = meta.name, logo = meta.logo,
                typeLabel = detailMediaType(meta.type, meta.apiType), genres = meta.genres,
                description = meta.description, year = formatDetailReleaseDate(
                    meta.released, meta.releaseInfo, LocalConfiguration.current.locales[0]
                ) ?: detailReleaseYear(meta.releaseInfo ?: meta.released),
                runtime = meta.runtime?.let(::formatRuntime),
                fullScreenHero = true,
                ageRating = meta.ageRating,
                platform = sourcePlatform ?: StreamingPlatform.entries.firstOrNull { platform ->
                    meta.networks.any { it.name.equals(platform.title, ignoreCase = true) }
                },
                modifier = Modifier.align(Alignment.BottomStart)
                    .padding(
                        start = layout.dp(53),
                        bottom = heroContentBottomPadding + (heroHeight - detailHeroHeight).coerceAtLeast(0.dp)
                    )
                    .onPlaced { coordinates ->
                        heroLogoTop = with(density) { coordinates.positionInParent().y.toDp() }
                    }
                    .then(titleFade),
                synopsis = { description ->
                    val shape = RoundedCornerShape(layout.dp(16))
                    val focusModifier = if (canReadMore) {
                        Modifier.bigPictureRailFocusTarget(synopsisFocus)
                            .onFocusChanged {
                                synopsisFocused = it.isFocused
                                if (it.isFocused) onHeroActionFocused()
                            }
                            .focusProperties { down = playButtonFocusRequester }
                    } else {
                        Modifier
                    }
                    DetailHeroSynopsis(
                        description = description,
                        focused = synopsisFocused,
                        modifier = focusModifier.background(
                            if (synopsisFocused) Color.White else DetailDescriptionTint, shape
                        ).clip(shape)
                            .then(
                                if (canReadMore) {
                                    Modifier.clickable(role = Role.Button) { onShowFullDescription(synopsisFocus) }
                                } else Modifier
                            )
                            .padding(horizontal = layout.dp(12), vertical = layout.dp(6))
                    )
                },
                reveal = { delayMs ->
                    Modifier.revealDetailElement(entryRevealElapsed, delayMs, layout.dp(7))
                },
                ratings = {
                    if (mdbListRatings?.isEmpty() == false) {
                        MDBListRatingsRow(ratings = mdbListRatings, order = mdbListRatingOrder)
                    }
                }
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(layout.dp(12)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayButton(
                        text = playLabel,
                        enabled = isPlayEnabled, onClick = onPlayClick, onLongPress = onPlayLongPress,
                        focusRequester = playButtonFocusRequester, restoreFocusToken = restorePlayFocusToken,
                        onFocusRestored = {
                            onHeroActionFocused()
                            onPlayFocusRestored()
                        },
                        modifier = enterContent.height(layout.dp(42)),
                        detailLayout = layout,
                        upFocus = synopsisFocus.takeIf { canReadMore }
                    )
                    Box {
                        DetailHeroIcon(
                            icon = Icons.Rounded.MoreHoriz,
                            label = stringResource(R.string.big_picture_detail_options),
                modifier = enterContent
                                .onGloballyPositioned { menuAnchor = it.boundsInWindow() }
                                .bigPictureRailFocusTarget(menuFocus).onFocusChanged {
                                if (it.isFocused) onHeroActionFocused()
                            },
                            onClick = { menuOpen = true }
                        )
                        if (menuOpen) {
                            fun closeMenu() {
                                menuOpen = false
                                runCatching { menuFocus.requestFocus() }
                            }
                            DetailContextMenu(onDismiss = ::closeMenu, firstItem = firstMenuItem, anchor = menuAnchor) {
                                DetailMenuItem(
                                    icon = if (isInLibrary) Icons.Default.Check else Icons.Default.Add,
                                    label = stringResource(
                                        if (isInLibrary) R.string.hero_remove_from_library
                                        else R.string.hero_add_to_library
                                    ),
                                    modifier = Modifier.focusRequester(firstMenuItem)
                                ) {
                                    closeMenu()
                                    onToggleLibrary()
                                }
                                onPlayManually?.let { playManually ->
                                    DetailMenuItem(
                                        Icons.Rounded.PlayArrow,
                                        stringResource(R.string.play_manually)
                                    ) {
                                        closeMenu()
                                        playManually()
                                    }
                                }
                                DetailMenuItem(Icons.Default.Image, stringResource(R.string.big_picture_detail_background)) {
                                    closeMenu()
                                    pickLogo = false
                                }
                                DetailMenuItem(Icons.Default.Image, stringResource(R.string.big_picture_detail_logo)) {
                                    closeMenu()
                                    pickLogo = true
                                }
                                if (meta.type == ContentType.MOVIE) {
                                    DetailMenuItem(
                                        icon = if (isMovieWatched) Icons.Default.VisibilityOff else Icons.Default.Check,
                                        label = stringResource(
                                            if (isMovieWatched) R.string.hero_mark_unwatched
                                            else R.string.hero_mark_watched
                                        ),
                                        enabled = !isMovieWatchedPending
                                    ) {
                                        closeMenu()
                                        onToggleMovieWatched()
                                    }
                                }
                                onToggleWholeSeries?.let { toggle ->
                                    DetailMenuItem(
                                        icon = if (seriesMarkedWatched) Icons.Default.VisibilityOff else Icons.Default.Check,
                                        label = stringResource(
                                            if (seriesMarkedWatched) R.string.big_picture_detail_series_unwatch
                                            else R.string.big_picture_detail_series_watch
                                        )
                                    ) {
                                        closeMenu()
                                        toggle(!seriesMarkedWatched)
                                    }
                                }
                                if (trailerAvailable) {
                                    DetailMenuItem(Icons.Rounded.PlayArrow, stringResource(R.string.hero_play_trailer)) {
                                        closeMenu()
                                        onTrailerClick()
                                    }
                                }
                                if (showRandomEpisodeButton) {
                                    DetailMenuItem(
                                        icon = if (episodeShuffle.enabled) Icons.Default.Stop else Icons.Default.Shuffle,
                                        label = stringResource(
                                            if (episodeShuffle.enabled) R.string.shuffle_stop else R.string.random_episode_title
                                        ),
                                        enabled = !shuffleActionPending
                                    ) {
                                        closeMenu()
                                        onRandomEpisodeClick()
                                    }
                                }
                            }
                        }
                    }
                    DetailRatingControl(personalRating, onRate, onHeroActionFocused, onEnterContent)
                }
            }
            DetailHeroCredits(
                cast = (meta.director + meta.cast.ifEmpty {
                    meta.castMembers.filterNot { it.character in listOf("Creator", "Director", "Writer") }.map { it.name }
                }).distinct(),
                directors = meta.director, awards = meta.awards, featuredAward = featuredAward,
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(end = layout.dp(53), bottom = heroContentBottomPadding)
                    .then(titleFade)
                    .revealDetailElement(entryRevealElapsed, DETAIL_ACTION_REVEAL_DELAY_MS, layout.dp(7))
            )
        }
    }

    pickLogo?.let { logo ->
        DetailArtworkDialog(
            title = meta.name, logo = logo, currentArtwork = if (logo) meta.logo else meta.backdropUrl,
            load = { onLoadArtwork(logo) }, onDismiss = { pickLogo = null },
            onSelect = { value ->
                onSetArtwork(logo, value)
                pickLogo = null
            }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun DetailHeroIcon(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val layout = currentBigPictureDetailLayout()
    val hazeState = LocalDetailHeroHazeState.current
    var focused by remember { mutableStateOf(false) }
    IconButton(
        onClick = onClick,
        modifier = modifier.size(layout.dp(42)).onFocusChanged { focused = it.isFocused },
        colors = IconButtonDefaults.colors(
            containerColor = Color.Transparent, contentColor = Color.White,
            focusedContainerColor = Color.Transparent, focusedContentColor = Color.White
        ),
        scale = IconButtonDefaults.scale(focusedScale = 1.08f),
        shape = IconButtonDefaults.shape(shape = CircleShape)
    ) {
        Box(
            Modifier.fillMaxSize()
                .playerGlassSurface(hazeState, CircleShape, layout.scale)
                .background(Color.White.copy(alpha = if (focused) 0.14f else 0f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, Modifier.size(layout.dp(20)))
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun DetailMenuItem(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val layout = currentBigPictureDetailLayout()
    var focused by remember { mutableStateOf(false) }
    val shape = CircleShape
    val contentColor = if (focused) Color(0xFF141414) else Color.White.copy(alpha = if (enabled) 1f else 0.45f)
    Row(
        modifier.fillMaxWidth().height(layout.dp(71))
            .onFocusChanged { focused = it.isFocused }
            .background(if (focused) Color(0xFFEEEEEE) else Color.Transparent, shape)
            .semantics { contentDescription = label }
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = layout.dp(20)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(layout.dp(28)), tint = contentColor)
        Spacer(Modifier.width(layout.dp(18)))
        Text(
            label, Modifier.weight(1f), color = contentColor,
            style = detailTextStyle(24, 27, FontWeight.Medium).copy(shadow = null),
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun PlayButton(
    text: String?,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    restoreFocusToken: Int = 0,
    onFocusRestored: () -> Unit = {},
    detailLayout: BigPictureDetailLayout? = null,
    upFocus: FocusRequester? = null
) {
    var longPressTriggered by remember { mutableStateOf(false) }
    val longPressKeyTracker = rememberLongPressKeyTracker()
    val playFallbackLabel = stringResource(R.string.hero_play)

    LaunchedEffect(restoreFocusToken) {
        if (restoreFocusToken > 0 && focusRequester != null) {
            focusRequester.requestFocusAfterFrames()
        }
    }
    val playPainter = rememberRawSvgPainter(rawIconRes = com.nuvio.tv.R.raw.ic_player_play)

    Button(
        enabled = enabled,
        onClick = {
            if (longPressTriggered) {
                longPressTriggered = false
            } else {
                onClick()
            }
        },
        modifier = modifier
            .bigPictureRailFocusTarget(focusRequester)
            .onFocusChanged {
                if (it.isFocused) {
                    onFocusRestored()
                }
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_DOWN && native.repeatCount == 0 && isSelectKey(native.keyCode)) {
                    longPressTriggered = false
                }
                if (enabled && onLongPress != null && native.action == AndroidKeyEvent.ACTION_DOWN) {
                    if (native.keyCode == AndroidKeyEvent.KEYCODE_MENU) {
                        longPressTriggered = true
                        if (native.repeatCount == 0) onLongPress()
                        return@onPreviewKeyEvent true
                    }
                }
                if (enabled && onLongPress != null &&
                    longPressKeyTracker.handle(native, ::isSelectKey) {
                        longPressTriggered = true
                        onLongPress()
                    }
                ) {
                    if (native.action == AndroidKeyEvent.ACTION_UP) {
                        longPressTriggered = false
                    }
                    return@onPreviewKeyEvent true
                }

                if (native.action == AndroidKeyEvent.ACTION_UP && longPressTriggered) {
                    if (isSelectOrMenuKey(native.keyCode)) {
                        longPressTriggered = false
                        return@onPreviewKeyEvent true
                    }
                }
                false
            }
            .focusProperties { up = upFocus ?: FocusRequester.Cancel }
            .then(
                if (text == null) {
                    Modifier.semantics { this.contentDescription = playFallbackLabel }
                } else {
                    Modifier
                }
            ),
        colors = ButtonDefaults.colors(
            containerColor = androidx.compose.ui.graphics.Color.White,
            focusedContainerColor = androidx.compose.ui.graphics.Color.White,
            contentColor = androidx.compose.ui.graphics.Color.Black,
            focusedContentColor = androidx.compose.ui.graphics.Color.Black
        ),
        shape = ButtonDefaults.shape(
            shape = if (detailLayout == null) RoundedCornerShape(NuvioTheme.spacing.xxl) else CircleShape
        ),
        border = ButtonDefaults.border(
            focusedBorder = if (detailLayout != null) Border.None else Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = RoundedCornerShape(NuvioTheme.spacing.xxl)
            )
        ),
        scale = ButtonDefaults.scale(focusedScale = if (detailLayout != null) 1.07f else 1.1f),
        contentPadding = if (detailLayout != null) {
            PaddingValues(horizontal = detailLayout.dp(30))
        } else PaddingValues(horizontal = NuvioTheme.spacing.xl, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(detailLayout?.dp(8) ?: NuvioTheme.spacing.sm),
            modifier = Modifier.animateContentSize(
                animationSpec = tween(
                    durationMillis = NuvioMotion.tokens.durations.fast,
                    easing = NuvioMotion.tokens.easings.standard
                )
            )
        ) {
            Icon(
                painter = playPainter,
                contentDescription = null,
                modifier = Modifier.size(detailLayout?.dp(16) ?: 18.dp)
            )
            AnimatedVisibility(
                visible = text != null,
                enter = fadeIn(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
                exit = fadeOut(animationSpec = tween(NuvioMotion.tokens.durations.quick))
            ) {
                Text(
                    text = text ?: "",
                    style = if (detailLayout != null) detailTextStyle(15, 20, FontWeight.Bold).copy(shadow = null)
                    else MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

private fun isSelectKey(keyCode: Int): Boolean {
    return keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
}

private fun isSelectOrMenuKey(keyCode: Int): Boolean {
    return isSelectKey(keyCode) || keyCode == AndroidKeyEvent.KEYCODE_MENU
}


/**
 * Null when the runtime is zero or unparseable-as-positive.
 *
 * TMDB answers with runtime 0, not null, for a title whose length it does not know yet, so
 * every branch below could reach the end with a total of zero and render a literal "0m" in the
 * metadata row. The caller already drops a null.
 */
internal fun formatRuntime(runtime: String): String? {
    val trimmed = runtime.trim()
    // Already in "Xh Ym" or "Xh" format
    if (trimmed.contains('h') || trimmed.contains('m')) {
        val hours = Regex("(\\d+)\\s*h").find(trimmed)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val mins = Regex("(\\d+)\\s*m").find(trimmed)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val total = hours * 60 + mins
        if (total > 0) return if (total >= 60) {
            val h = total / 60; val m = total % 60
            if (m > 0) "${h} h ${m} min" else "${h} h"
        } else "${total} min"
    }
    // "H:MM" or "HH:MM" format
    if (trimmed.contains(':')) {
        val parts = trimmed.split(':')
        val hours = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val mins = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val total = hours * 60 + mins
        if (total > 0) return if (total >= 60) {
            val m = total % 60
            if (m > 0) "${hours} h ${m} min" else "${hours} h"
        } else "${total} min"
    }
    // Plain number (minutes)
    val minutes = trimmed.filter { it.isDigit() }.toIntOrNull() ?: return runtime
    if (minutes <= 0) return null
    return if (minutes >= 60) {
        val hours = minutes / 60
        val mins = minutes % 60
        if (mins > 0) "${hours} h ${mins} min" else "${hours} h"
    } else {
        "${minutes} min"
    }
}

private fun formatDetailResumeTime(positionMs: Long): String {
    val minutes = positionMs / 60_000
    val hours = minutes / 60
    return if (hours > 0) "${hours}h ${(minutes % 60).toString().padStart(2, '0')}m"
    else "${minutes}m"
}
