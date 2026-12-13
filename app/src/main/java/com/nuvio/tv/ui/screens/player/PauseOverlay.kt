package com.nuvio.tv.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.responsiveBigPictureScale
import dev.chrisbanes.haze.HazeState

@Composable
fun PauseOverlay(
    visible: Boolean,
    onClose: () -> Unit,
    title: String,
    posterUrl: String?,
    description: String?,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val posterRequest = remember(posterUrl, context) {
        posterUrl?.takeIf(String::isNotBlank)?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .build()
        }
    }
    val posterShape = RoundedCornerShape(12.dp)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(250)) + slideInVertically(
            animationSpec = tween(250),
            initialOffsetY = { it / 10 }
        ),
        exit = fadeOut(tween(200)) + slideOutVertically(
            animationSpec = tween(200),
            targetOffsetY = { it / 10 }
        ),
        modifier = modifier
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(onClose) {
                    detectTapGestures(onTap = { onClose() })
                }
        ) {
            val scale = responsiveBigPictureScale(maxWidth, 1920.dp, minimum = 0.35f)
            val edgePadding = (maxWidth * 0.025f).coerceIn(12.dp, 40.dp)
            val bottomPadding = (maxHeight * 0.051f).coerceIn(16.dp, 46.dp)
            val posterWidth = (maxWidth * 0.0825f).coerceIn(88.dp, 132.dp)
            val cardGap = (maxWidth * 0.015f).coerceIn(14.dp, 24.dp)
            val cardPadding = (maxWidth * 0.014f).coerceIn(12.dp, 22.dp)
            val panelShape = RoundedCornerShape(24.dp)
            val fontSize = (maxWidth.value * 0.0125f).coerceIn(15f, 24f).sp
            val synopsis = description?.takeIf(String::isNotBlank)
                ?: stringResource(R.string.player_pause_summary_no_description)

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = edgePadding, end = edgePadding, bottom = bottomPadding)
                    .widthIn(max = 1680.dp)
                    .fillMaxWidth()
                    .playerGlassSurface(
                        hazeState = hazeState,
                        shape = panelShape,
                        scale = scale
                    )
                    .padding(cardPadding)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {})
                    },
                horizontalArrangement = Arrangement.spacedBy(cardGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(posterWidth)
                        .aspectRatio(2f / 3f)
                        .shadow(8.dp * scale, posterShape)
                        .clip(posterShape)
                        .background(Color.Black.copy(alpha = 0.24f))
                ) {
                    if (posterRequest != null) {
                        AsyncImage(
                            model = posterRequest,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Text(
                    text = synopsis,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSize,
                        lineHeight = fontSize * 1.35f,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
