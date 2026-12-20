package com.nuvio.tv.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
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
import com.nuvio.tv.domain.model.StreamBadge
import com.nuvio.tv.ui.theme.responsiveBigPictureScale
import com.nuvio.tv.ui.util.localizedGenreLabel

private val PauseMetadataRowHeight = 28.dp
private val PauseMetadataPillShape = RoundedCornerShape(50)

@Composable
fun PauseOverlay(
    visible: Boolean,
    onClose: () -> Unit,
    title: String,
    isEpisode: Boolean,
    episodeTitle: String?,
    genres: List<String>,
    season: Int?,
    episode: Int?,
    durationMinutes: Int?,
    badges: List<StreamBadge>,
    episodeThumbnailUrl: String?,
    posterUrl: String?,
    description: String?,
    ageRating: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val displayTitle = if (isEpisode) {
        episodeTitle?.takeIf(String::isNotBlank) ?: title
    } else {
        title
    }
    val artwork = remember(isEpisode, episodeThumbnailUrl, posterUrl) {
        resolvePauseSummaryArtwork(
            isEpisode = isEpisode,
            episodeThumbnailUrl = episodeThumbnailUrl,
            posterUrl = posterUrl
        )
    }
    val artworkRequest = remember(artwork.imageUrl, context) {
        artwork.imageUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .build()
        }
    }
    val artworkShape = RoundedCornerShape(12.dp)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(250)),
        exit = fadeOut(tween(200)),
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
            val posterHeight = posterWidth * 1.5f
            val artworkWidth = posterHeight * artwork.aspectRatio
            val cardGap = (maxWidth * 0.015f).coerceIn(14.dp, 24.dp)
            val cardPadding = (maxWidth * 0.014f).coerceIn(12.dp, 22.dp)
            val panelShape = RoundedCornerShape(24.dp)
            val fontSize = (maxWidth.value * 0.0125f).coerceIn(15f, 24f).sp
            val metadataFontSize = (fontSize.value * 0.58f).coerceIn(12f, 15f).sp
            val synopsis = description?.takeIf(String::isNotBlank)
                ?: stringResource(R.string.player_pause_summary_no_description)
            val genre = genres.firstOrNull(String::isNotBlank)
                ?.let { localizedGenreLabel(context, it) }
            val seasonEpisode = if (isEpisode && season != null && episode != null) {
                stringResource(R.string.player_pause_season_episode_format, season, episode)
            } else {
                null
            }
            val duration = formatPauseDurationMinutes(durationMinutes)
            val hasMetadata = ageRating != null || genre != null || seasonEpisode != null || duration != null || badges.isNotEmpty()

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = edgePadding, end = edgePadding, bottom = bottomPadding)
                    .widthIn(max = 1680.dp)
                    .fillMaxWidth()
                    .playerVideoGlassSurface(
                        shape = panelShape,
                        scale = scale,
                        shadowElevation = 18.dp,
                        borderWidth = 1.dp,
                        borderColor = Color.White.copy(alpha = 0.12f)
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
                        .width(artworkWidth)
                        .aspectRatio(artwork.aspectRatio)
                        .shadow(8.dp * scale, artworkShape)
                        .clip(artworkShape)
                        .background(Color.Black.copy(alpha = 0.24f))
                ) {
                    if (artworkRequest != null) {
                        AsyncImage(
                            model = artworkRequest,
                            contentDescription = displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = fontSize,
                            lineHeight = fontSize * 1.1f,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = synopsis,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = fontSize,
                            lineHeight = fontSize * 1.35f,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasMetadata) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PauseMetadataRowHeight),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            genre?.let {
                                PauseMetadataPill(
                                    text = it,
                                    fontSize = metadataFontSize,
                                    modifier = Modifier.widthIn(max = 180.dp)
                                )
                            }
                            seasonEpisode?.let {
                                PauseMetadataPill(text = it, fontSize = metadataFontSize)
                            }
                            duration?.let {
                                PauseMetadataPill(text = it, fontSize = metadataFontSize)
                            }
                            ageRating?.let { PauseMetadataPill(text = it, fontSize = metadataFontSize) }
                            if (badges.isNotEmpty()) {
                                PlayerBadges(
                                    badges = badges,
                                    compact = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseMetadataPill(
    text: String,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(PauseMetadataRowHeight)
            .clip(PauseMetadataPillShape)
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White.copy(alpha = 0.96f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
