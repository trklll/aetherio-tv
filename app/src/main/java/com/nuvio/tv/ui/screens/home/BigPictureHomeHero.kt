package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.ui.components.BIG_PICTURE_GUTTER
import androidx.compose.animation.Crossfade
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
import androidx.compose.ui.focus.focusProperties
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
private const val FEATURED_DISSOLVE_MS = 380

@Composable
internal fun BigPictureHomeBackdrop(
    artwork: String?,
    mediaKey: String?,
    scroll: () -> Float,
    trailerUrl: String?,
    trailerAudioUrl: String?,
    trailerMuted: Boolean,
    onTrailerFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxSize().clipToBounds().background(Color.Black)) {
        Crossfade(
            targetState = mediaKey to artwork,
            animationSpec = tween(FEATURED_DISSOLVE_MS, easing = shelfMotionEasing),
            modifier = Modifier.fillMaxSize(),
            label = "Big Picture backdrop"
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
        if (trailerUrl != null) {
            TrailerPlayer(
                trailerUrl = trailerUrl,
                trailerAudioUrl = trailerAudioUrl,
                isPlaying = true,
                muted = trailerMuted,
                onEnded = onTrailerFinished,
                onError = onTrailerFinished,
                cropToFill = true,
                modifier = Modifier.fillMaxSize()
            )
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
    hazeState: HazeState?,
    onCycle: (Int) -> Unit,
    onOpenRail: () -> Unit,
    onOpen: () -> Unit,
    focusRequester: FocusRequester,
    onFocused: () -> Unit
) {
    val nextFocus = remember { FocusRequester() }
    Box(
        Modifier.fillMaxWidth().height(height),
        contentAlignment = Alignment.BottomStart
    ) {
        Column(
            Modifier.padding(start = (BIG_PICTURE_GUTTER * scale).dp, bottom = (72 * scale).dp)
                .widthIn(max = (768 * scale).dp)
        ) {
            Crossfade(
                targetState = item to logo,
                animationSpec = tween(FEATURED_DISSOLVE_MS, easing = shelfMotionEasing),
                label = "Big Picture title"
            ) { (title, titleLogo) ->
                BigPictureHeroCopy(title, titleLogo, scale)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((21.6f * scale).dp),
                modifier = Modifier.padding(top = (14.4f * scale).dp)
            ) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier
                        .height((49.2f * scale).dp)
                        .focusRequester(focusRequester)
                        .focusProperties { if (count > 1) right = nextFocus }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionLeft -> onOpenRail()
                                Key.ButtonR1 -> if (count > 1 && event.nativeKeyEvent.repeatCount == 0) onCycle(1)
                                Key.ButtonL1 -> if (index > 0 && event.nativeKeyEvent.repeatCount == 0) onCycle(-1)
                                else -> return@onPreviewKeyEvent false
                            }
                            true
                        }
                        .onFocusChanged { if (it.isFocused) onFocused() },
                    colors = ButtonDefaults.colors(
                        containerColor = Color.White,
                        contentColor = Color.Black,
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black
                    ),
                    scale = ButtonDefaults.scale(focusedScale = 1.06f),
                    contentPadding = PaddingValues(horizontal = (31.2f * scale).dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size((19 * scale).dp))
                    Text(
                        stringResource(R.string.big_picture_watch_now),
                        fontSize = (16.8f * scale).sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(start = (9.6f * scale).dp)
                    )
                }
                if (count > 1) {
                    Button(
                        onClick = { onCycle(1) },
                        modifier = Modifier.size((52.8f * scale).dp)
                            .focusRequester(nextFocus)
                            .focusProperties { left = focusRequester }
                            .onFocusChanged { if (it.isFocused) onFocused() }
                            .onPreviewKeyEvent { event ->
                                if (event.key != Key.DirectionRight) return@onPreviewKeyEvent false
                                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                                    onCycle(1)
                                }
                                true
                            }
                            .playerGlassSurface(hazeState, CircleShape, scale),
                        colors = ButtonDefaults.colors(
                            containerColor = Color.Transparent, contentColor = Color.White,
                            focusedContainerColor = Color.White, focusedContentColor = Color.Black
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            stringResource(R.string.big_picture_next_feature),
                            Modifier.size((25 * scale).dp)
                        )
                    }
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
