package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.ui.components.BIG_PICTURE_GUTTER
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.nuvio.tv.ui.screens.player.StaticVideoGlass
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.TrailerPlayer
import com.nuvio.tv.ui.navigation.shelfMotionEasing
import com.nuvio.tv.ui.screens.player.playerGlassSurface
import com.nuvio.tv.ui.util.BlurTransformation
import dev.chrisbanes.haze.HazeState

private const val HOME_BLUR_DISTANCE = 240f
private const val FEATURED_DISSOLVE_MS = 360
internal const val FEATURED_TRAILER_FADE_OUT_MS = 260

private fun featuredEnter(direction: Int, distance: Int) =
    fadeIn(tween(FEATURED_DISSOLVE_MS, easing = shelfMotionEasing)) +
        slideInHorizontally(tween(FEATURED_DISSOLVE_MS, easing = shelfMotionEasing)) { it * direction / distance }

private fun featuredExit(direction: Int, distance: Int) =
    fadeOut(tween(260, easing = shelfMotionEasing)) +
        slideOutHorizontally(tween(FEATURED_DISSOLVE_MS, easing = shelfMotionEasing)) { -it * direction / distance }

@Composable
internal fun BigPictureHomeBackdrop(
    artwork: String?,
    mediaKey: String?,
    direction: Int,
    scroll: () -> Float,
    trailerUrl: String?,
    trailerAudioUrl: String?,
    onTrailerFirstFrame: () -> Unit,
    onTrailerFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxSize().clipToBounds().background(Color.Black)) {
        val physicalDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) direction else -direction
        AnimatedContent(
            targetState = mediaKey to artwork,
            transitionSpec = {
                (featuredEnter(physicalDirection, 24) togetherWith featuredExit(physicalDirection, 24))
                    .using(SizeTransform(clip = true))
            },
            modifier = Modifier.fillMaxSize(),
            label = "Featured artwork"
        ) { (_, url) ->
            if (!url.isNullOrBlank()) {
                var blurReady by remember(url) { mutableStateOf(false) }
                AsyncImage(
                    url, null,
                    Modifier.fillMaxSize().drawWithContent {
                        if (!blurReady || scroll() < HOME_BLUR_DISTANCE) drawContent()
                    },
                    contentScale = ContentScale.Crop
                )
                val context = LocalContext.current
                val blurred = remember(context, url) {
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(480, 270)
                        .transformations(BlurTransformation(radius = 12))
                        .build()
                }
                AsyncImage(
                    blurred, null,
                    Modifier.fillMaxSize().graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        alpha = (scroll() / HOME_BLUR_DISTANCE).coerceIn(0f, 1f)
                    },
                    contentScale = ContentScale.Crop,
                    onSuccess = { blurReady = true }
                )
            }
        }
        // Keep the still image underneath; the preview only becomes visible on a decoded frame.
        AnimatedVisibility(
            visible = trailerUrl != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(FEATURED_TRAILER_FADE_OUT_MS, easing = shelfMotionEasing))
        ) {
            var retainedSource by remember { mutableStateOf(trailerUrl to trailerAudioUrl) }
            LaunchedEffect(trailerUrl, trailerAudioUrl) {
                if (trailerUrl != null) retainedSource = trailerUrl to trailerAudioUrl
            }
            val (video, audio) = if (trailerUrl != null) trailerUrl to trailerAudioUrl else retainedSource
            if (video != null) {
                TrailerPlayer(
                    trailerUrl = video,
                    trailerAudioUrl = audio,
                    isPlaying = true,
                    muted = trailerUrl == null,
                    volume = 0.75f,
                    onEnded = { if (trailerUrl != null) onTrailerFinished() },
                    onError = { if (trailerUrl != null) onTrailerFinished() },
                    onFirstFrameRendered = { if (trailerUrl != null) onTrailerFirstFrame() },
                    cropToFill = true,
                    autoCropLetterbox = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Box(
            Modifier.fillMaxSize().drawWithCache {
                val xRadius = size.width * 0.55f
                val ratio = size.height * 0.85f / xRadius
                val shade = Brush.radialGradient(
                    0.44f to Color.Transparent,
                    0.68f to Color.Black.copy(alpha = 0.28f),
                    1f to Color.Black.copy(alpha = 0.9f),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = xRadius
                )
                onDrawBehind {
                    val progress = scroll()
                    val vignette = (1f - progress / 240f).coerceIn(0f, 1f)
                    val dark = (progress / 400f).coerceIn(0f, 0.55f)
                    if (vignette > 0f) {
                        scale(1f, ratio) {
                            val height = size.height / ratio
                            drawRect(shade, Offset(0f, (size.height - height) / 2f), Size(size.width, height), alpha = vignette)
                        }
                    }
                    drawRect(Color.Black.copy(alpha = dark))
                }
            }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun BigPictureHomeHero(
    item: MetaPreview,
    logo: String?,
    scale: Float,
    height: Dp,
    index: Int,
    count: Int,
    direction: Int,
    videoVisible: Boolean,
    inLibrary: Boolean,
    onLibrary: () -> Unit,
    hazeState: HazeState?,
    onCycle: (Int) -> Unit,
    onOpenRail: () -> Unit,
    onOpen: () -> Unit,
    focusRequester: FocusRequester,
    onFocused: () -> Unit
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val forward = if (rtl) Key.DirectionLeft else Key.DirectionRight
    val back = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val physicalDirection = if (rtl) -direction else direction
    val previewLowering by animateDpAsState(
        (if (videoVisible) 26f * scale else 0f).dp,
        tween(420, easing = shelfMotionEasing),
        label = "Featured preview copy"
    )
    Box(
        Modifier.fillMaxWidth().height(height)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount != 0) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonR1 -> onCycle(1)
                    Key.ButtonL1 -> onCycle(-1)
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
        contentAlignment = Alignment.BottomStart
    ) {
        Column(
            Modifier.padding(start = (BIG_PICTURE_GUTTER * scale).dp, bottom = (82 * scale).dp)
                .widthIn(max = (700 * scale).dp)
                .graphicsLayer { translationY = previewLowering.toPx() }
        ) {
            AnimatedContent(
                targetState = item,
                transitionSpec = {
                    (featuredEnter(physicalDirection, 12) togetherWith featuredExit(physicalDirection, 12))
                        .using(SizeTransform(clip = false))
                },
                contentKey = { it.apiType to it.id },
                label = "Featured title"
            ) { title ->
                BigPictureHeroCopy(title, if (title.id == item.id) logo else title.logo, scale)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((13.6f * scale).dp),
                modifier = Modifier.padding(top = (14.4f * scale).dp)
            ) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier
                        .height((49.2f * scale).dp)
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.key != back) return@onPreviewKeyEvent false
                            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onOpenRail()
                            true
                        }
                        .onFocusChanged { if (it.isFocused) onFocused() },
                    colors = ButtonDefaults.colors(
                        containerColor = StaticVideoGlass,
                        contentColor = Color.White,
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black
                    ),
                    scale = ButtonDefaults.scale(focusedScale = 1.06f),
                    contentPadding = PaddingValues(horizontal = (27f * scale).dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size((19 * scale).dp))
                    Text(
                        stringResource(R.string.big_picture_watch_now),
                        fontSize = (16.8f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = (8 * scale).dp)
                    )
                }
                FeaturedHeroButton(
                    icon = if (inLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                    label = stringResource(if (inLibrary) R.string.hero_remove_from_library else R.string.hero_add_to_library),
                    scale = scale, hazeState = hazeState, videoVisible = videoVisible,
                    onFocus = onFocused, onClick = onLibrary
                )
                FeaturedHeroButton(
                    icon = Icons.Rounded.Info, label = stringResource(R.string.tmdb_details_title),
                    scale = scale, hazeState = hazeState, videoVisible = videoVisible,
                    onFocus = onFocused, onClick = onOpen
                )
                if (count > 1) {
                    FeaturedHeroButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        label = stringResource(R.string.big_picture_next_feature),
                        scale = scale, hazeState = hazeState, videoVisible = videoVisible,
                        onFocus = onFocused, onClick = { onCycle(1) },
                        modifier = Modifier.onPreviewKeyEvent { event ->
                            if (event.key != forward) return@onPreviewKeyEvent false
                            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onCycle(1)
                            true
                        }
                    )
                }
            }
        }
        if (count > 1) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = (32 * scale).dp),
                horizontalArrangement = Arrangement.spacedBy((8 * scale).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(count) { position ->
                    val active = index == position
                    Box(
                        Modifier.size((if (active) 8 * scale else 5 * scale).dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (active) 1f else 0.38f))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun FeaturedHeroButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    scale: Float,
    hazeState: HazeState?,
    videoVisible: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.size((49.2f * scale).dp)
            .onFocusChanged { if (it.isFocused) onFocus() }
            .playerGlassSurface(
                hazeState.takeUnless { videoVisible }, CircleShape, scale,
                fallbackBackground = StaticVideoGlass
            ),
        colors = ButtonDefaults.colors(
            containerColor = Color.Transparent, contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color.Black
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        Icon(icon, label, Modifier.size((23 * scale).dp))
    }
}

@Composable
private fun BigPictureHeroCopy(item: MetaPreview, logo: String?, scale: Float) {
    val metadata = listOfNotNull(
        item.genres.firstOrNull(),
        YEAR_REGEX.find(item.releaseInfo.orEmpty())?.value,
        item.runtime?.takeUnless(String::isBlank),
        item.ageRating?.takeUnless(String::isBlank)
    ).joinToString(" · ")
    val logoUrl = logo?.takeIf(String::isNotBlank)
    var logoFailed by remember(logoUrl) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().height((300 * scale).dp)) {
        Box(
            Modifier.fillMaxWidth().height(((if (logoUrl != null && !logoFailed) 168f else 148.8f) * scale).dp)
                .semantics { heading() },
            contentAlignment = Alignment.BottomStart
        ) {
            if (logoUrl != null && !logoFailed) {
                AsyncImage(
                    logoUrl,
                    item.name,
                    modifier = Modifier.fillMaxSize(),
                    alignment = Alignment.BottomStart,
                    contentScale = ContentScale.Inside,
                    onError = { logoFailed = true }
                )
            } else {
                Text(
                    item.name,
                    color = Color.White,
                    fontSize = (31.2f * scale).sp,
                    lineHeight = (35 * scale).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            metadata,
            color = Color.White.copy(alpha = 0.55f),
            fontSize = (15.6f * scale).sp,
            lineHeight = (22 * scale).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = (9.6f * scale).dp, bottom = (9.6f * scale).dp)
        )
        Text(
            item.description.orEmpty(),
            color = Color.White.copy(alpha = 0.65f),
            fontSize = (16.8f * scale).sp,
            lineHeight = (23.52f * scale).sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height((70.8f * scale).dp)
        )
    }
}
