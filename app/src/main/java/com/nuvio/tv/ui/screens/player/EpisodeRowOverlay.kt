@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.player

import android.view.KeyEvent
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.screens.detail.formatReleaseDate
import com.nuvio.tv.ui.util.localizeEpisodeTitle

private val EpisodeCardFocusEasing = Easing { fraction ->
    1f - (1f - fraction) * (1f - fraction)
}

@Composable
internal fun EpisodeRowOverlay(
    uiState: PlayerUiState,
    scale: Float,
    focusRequester: FocusRequester,
    listState: LazyListState,
    onEpisodeSelected: (Video) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val selectedSeason = uiState.episodesSelectedSeason ?: uiState.currentSeason
    val episodes = remember(uiState.episodes, uiState.tmdbEpisodeEnrichments, selectedSeason) {
        PlayerEpisodeRowPolicy.episodesForSeason(
            PlayerEpisodeRowPolicy.mergeTmdbMetadata(uiState.episodes, uiState.tmdbEpisodeEnrichments),
            selectedSeason,
        )
    }
    val initialEpisode = uiState.currentEpisode.takeIf { selectedSeason == uiState.currentSeason }
    val initialFocusIndex = remember(episodes, selectedSeason, initialEpisode) {
        PlayerEpisodeRowPolicy.initialFocusIndex(episodes, selectedSeason, initialEpisode)
    }
    val episodeIds = remember(episodes) { episodes.map { it.id } }
    val cardWidth = 451.dp * scale
    val cardHeight = 458.dp * scale
    val gap = 29.dp * scale
    val horizontalInset = 28.dp * scale

    LaunchedEffect(episodeIds, initialFocusIndex) {
        if (episodes.isEmpty() || initialFocusIndex < 0) return@LaunchedEffect
        listState.scrollToItem(initialFocusIndex)
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        onClose()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> true
                    else -> false
                }
            }
            .focusGroup()
            .padding(top = 10.dp * scale),
        verticalArrangement = Arrangement.spacedBy(8.dp * scale),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp * scale),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.episodes_panel_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = (20f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                )
                if (selectedSeason != null) {
                    Text(
                        text = stringResource(R.string.episodes_season, selectedSeason),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = (14f * scale).sp),
                        color = Color.White.copy(alpha = 0.64f),
                        maxLines = 1,
                    )
                }
            }
        }

        when {
            uiState.isLoadingEpisodes && episodes.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp * scale),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator()
                }
            }

            uiState.episodesError != null && episodes.isEmpty() -> {
                Text(
                    text = uiState.episodesError,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = (18f * scale).sp),
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.padding(horizontal = horizontalInset, vertical = 20.dp * scale),
                )
            }

            episodes.isEmpty() -> {
                Text(
                    text = stringResource(R.string.episodes_panel_no_episodes),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = (18f * scale).sp),
                    color = Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.padding(horizontal = horizontalInset, vertical = 20.dp * scale),
                )
            }

            else -> {
                NuvioLazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    contentPadding = PaddingValues(
                        start = horizontalInset,
                        end = horizontalInset,
                        top = 14.dp * scale,
                        bottom = 30.dp * scale,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight + 44.dp * scale),
                ) {
                    itemsIndexed(
                        items = episodes,
                        key = { _, episode -> "${episode.season}:${episode.episode}:${episode.id}" },
                    ) { index, episode ->
                        val isCurrent = episode.season == uiState.currentSeason &&
                            episode.episode == uiState.currentEpisode
                        val episodeTitle = episode.title.localizeEpisodeTitle(context)
                            .ifBlank { stringResource(R.string.episodes_episode) }
                        val episodeNumber = episode.episode
                        val episodeLabel = stringResource(R.string.episodes_episode)
                        val displayedTitle = episodeNumber?.let { "$it. $episodeTitle" } ?: episodeTitle
                        val imageUrl = episode.thumbnail?.takeIf(String::isNotBlank)
                            ?: (if (isCurrent) {
                                uiState.tmdbEpisodeThumbnailUrl ?: uiState.episodeThumbnailUrl
                            } else {
                                null
                            })
                            ?: uiState.backdrop?.takeIf(String::isNotBlank)
                        val runtime = formatPauseDurationMinutes(
                            episode.runtime?.takeIf { it > 0 }
                                ?: if (isCurrent) uiState.pauseRuntimeMinutes else null,
                        )
                        val date = remember(episode.released) {
                            episode.released?.let(::formatReleaseDate)?.takeIf(String::isNotBlank)
                        }
                        val overview = episode.overview?.trim()?.takeIf(String::isNotEmpty) ?: date
                        val shape = RoundedCornerShape(14.dp * scale)
                        var isFocused by remember { mutableStateOf(false) }
                        val focusProgress by animateFloatAsState(
                            targetValue = if (isFocused) 1f else 0f,
                            animationSpec = tween(280, easing = EpisodeCardFocusEasing),
                            label = "episode-card-focus",
                        )
                        val mediaShadowElevation = if (isFocused) 18.dp * scale else 0.dp

                        Card(
                            onClick = { onEpisodeSelected(episode) },
                            modifier = Modifier
                                .width(cardWidth)
                                .height(cardHeight)
                                .then(
                                    if (index == initialFocusIndex) Modifier.focusRequester(focusRequester)
                                    else Modifier
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .graphicsLayer {
                                    val focusScale = 1f + 0.03f * focusProgress
                                    scaleX = focusScale
                                    scaleY = focusScale
                                    translationY = -(3.dp * scale).toPx() * focusProgress
                                }
                                .zIndex(focusProgress)
                                .semantics {
                                    role = Role.Button
                                    selected = isCurrent
                                },
                            shape = CardDefaults.shape(shape = shape),
                            colors = CardDefaults.colors(
                                containerColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                            ),
                            border = CardDefaults.border(
                                border = Border(
                                    border = BorderStroke(
                                        0.dp,
                                        Color.Transparent,
                                    ),
                                    shape = shape,
                                ),
                                focusedBorder = Border(
                                    border = BorderStroke(0.dp, Color.Transparent),
                                    shape = shape,
                                ),
                            ),
                            scale = CardDefaults.scale(focusedScale = 1f),
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .shadow(
                                            elevation = mediaShadowElevation,
                                            shape = shape,
                                            ambientColor = Color.Black.copy(alpha = 0.42f),
                                            spotColor = Color.Black.copy(alpha = 0.42f),
                                        )
                                        .clip(shape)
                                        .background(Color(0xFF2B2B2D), shape),
                                ) {
                                    if (imageUrl != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(imageUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = episodeTitle,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop,
                                        )
                                    } else if (episode.season != null && episodeNumber != null) {
                                        Text(
                                            text = stringResource(
                                                R.string.season_episode_format,
                                                episode.season,
                                                episodeNumber,
                                            ),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = (22f * scale).sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.74f),
                                            modifier = Modifier.align(Alignment.Center),
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(72.dp * scale)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.76f)),
                                                ),
                                            ),
                                    )

                                    if (runtime != null) {
                                        Text(
                                            text = runtime,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = (20f * scale).sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = Color.White.copy(alpha = 0.96f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(12.dp * scale),
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 2.dp * scale)
                                        .padding(top = 23.dp * scale),
                                ) {
                                    Text(
                                        text = episodeNumber?.let { "$episodeLabel $it" } ?: episodeLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = (18f * scale).sp,
                                            lineHeight = (22f * scale).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        ),
                                        color = Color.White.copy(alpha = 0.62f),
                                        maxLines = 1,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp * scale))
                                    Text(
                                        text = displayedTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = (26f * scale).sp,
                                            lineHeight = (30f * scale).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    overview?.let {
                                        Spacer(modifier = Modifier.height(8.dp * scale))
                                        Text(
                                            text = it,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = (20f * scale).sp,
                                                lineHeight = (25f * scale).sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.62f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
