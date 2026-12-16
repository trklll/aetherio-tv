@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.NuvioDialog

@Composable
internal fun DetailArtworkDialog(
    title: String,
    logo: Boolean,
    currentArtwork: String?,
    load: suspend () -> List<String>,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    val layout = currentBigPictureDetailLayout()
    TrackDetailGlassOverlay()
    val hazeState = LocalDetailGlassHazeState.current
    val entryFocus = remember { FocusRequester() }
    var images by remember { mutableStateOf<List<String>?>(null) }
    var failure by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }

    LaunchedEffect(attempt) {
        failure = false
        images = null
        try {
            images = load()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failure = true
            images = emptyList()
        }
    }

    NuvioDialog(
        onDismiss = onDismiss, width = layout.dp(920), usePlatformDefaultWidth = false,
        glassSurface = true, glassHazeState = hazeState, glassScale = layout.scale,
        title = stringResource(if (logo) R.string.big_picture_detail_logo_title else R.string.big_picture_detail_backdrop_title),
        subtitle = stringResource(
            if (logo) R.string.big_picture_detail_choose_logo else R.string.big_picture_detail_choose_backdrop, title
        ),
        contentPadding = layout.dp(28), contentSpacing = layout.dp(20)
    ) {
        val artwork = images
        if (artwork == null) {
            Box(Modifier.fillMaxWidth().padding(layout.dp(24)), contentAlignment = Alignment.Center) {
                LoadingIndicator()
            }
        } else {
            val options = buildList {
                addAll(listOfNotNull(currentArtwork).filter(String::isNotBlank))
                addAll(artwork)
                if (logo) add(0, "")
                add(null)
            }.distinct()
            val current = if (logo) currentArtwork.orEmpty() else currentArtwork
            val selectedIndex = options.indexOf(current).coerceAtLeast(0)
            val gridState = rememberLazyGridState()
            LaunchedEffect(artwork, failure, selectedIndex) {
                gridState.scrollToItem(if (failure) 0 else selectedIndex)
                entryFocus.requestFocusAfterFrames()
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = ((maxWidth + layout.dp(12)) / layout.dp(if (logo) 192 else 232))
                    .toInt().coerceAtLeast(1)
                val maxGridHeight = minOf(LocalConfiguration.current.screenHeightDp.dp * 0.78f, layout.dp(680)) -
                    layout.dp(128)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(layout.dp(12)),
                    verticalArrangement = Arrangement.spacedBy(layout.dp(12)),
                    contentPadding = PaddingValues(layout.dp(4)),
                    modifier = Modifier.fillMaxWidth().heightIn(max = maxGridHeight.coerceAtLeast(layout.dp(122)))
                ) {
                    if (failure) {
                        item("retry") {
                            val retry = stringResource(R.string.action_retry)
                            ArtworkChoice(Modifier.focusRequester(entryFocus), null, retry, logo, false) { attempt++ }
                        }
                    }
                    itemsIndexed(options, key = { _, image -> image ?: "default" }) { index, image ->
                        val label = when (image) {
                            null -> stringResource(R.string.big_picture_detail_artwork_default)
                            "" -> stringResource(R.string.big_picture_detail_text_logo)
                            currentArtwork -> stringResource(R.string.big_picture_detail_artwork_current)
                            else -> stringResource(R.string.big_picture_detail_artwork_option, index + 1)
                        }
                        ArtworkChoice(
                            if (!failure && index == selectedIndex) Modifier.focusRequester(entryFocus) else Modifier,
                            image, label, logo, index == selectedIndex
                        ) { onSelect(image) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtworkChoice(
    modifier: Modifier, image: String?, label: String, logo: Boolean, selected: Boolean, onClick: () -> Unit
) {
    val layout = currentBigPictureDetailLayout()
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().aspectRatio(16f / 9f),
        shape = CardDefaults.shape(RoundedCornerShape(layout.dp(14))),
        colors = CardDefaults.colors(
            containerColor = Color(0xFF151515), focusedContainerColor = Color(0xFF292929)
        ),
        scale = CardDefaults.scale(focusedScale = 1.05f)
    ) {
        Box(Modifier.fillMaxSize()) {
            if (!image.isNullOrEmpty()) {
                AsyncImage(
                    if (logo) image else image.replace("https://image.tmdb.org/t/p/original/", "https://image.tmdb.org/t/p/w780/"),
                    null, Modifier.fillMaxSize().padding(if (logo) layout.dp(12) else 0.dp),
                    contentScale = if (logo) ContentScale.Fit else ContentScale.Crop
                )
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                    .padding(horizontal = layout.dp(10), vertical = layout.dp(9))
            ) {
                Text(
                    label, modifier = Modifier.padding(end = if (selected) layout.dp(19) else 0.dp),
                    color = Color.White, style = detailTextStyle(12, 17, FontWeight.SemiBold).copy(
                        fontSize = layout.sp(12), lineHeight = layout.sp(17)
                    ),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (selected) {
                    Icon(Icons.Rounded.Check, null, Modifier.align(Alignment.CenterEnd).size(layout.dp(16)), tint = Color.White)
                }
            }
        }
    }
}
