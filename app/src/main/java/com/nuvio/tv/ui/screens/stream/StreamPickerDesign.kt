package com.nuvio.tv.ui.screens.stream

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.data.trailer.TrailerPlaybackSource
import com.nuvio.tv.domain.model.StreamBadge
import com.nuvio.tv.ui.components.TrailerPlayer
import com.nuvio.tv.ui.theme.InterFamily
import java.util.Date
import kotlinx.coroutines.delay

internal fun pickerText(size: Int, weight: Int = 700) =
    TextStyle(fontFamily = InterFamily, fontSize = size.sp, fontWeight = FontWeight(weight), lineHeight = (size + 5).sp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StreamPickerPreview(
    state: StreamScreenUiState,
    onResolveTrailer: suspend (StreamScreenUiState) -> TrailerPlaybackSource?,
    modifier: Modifier
) {
    val context = LocalContext.current
    val runtime = state.runtime?.takeIf { it > 0 }
    val now by produceState(System.currentTimeMillis(), runtime) {
        if (runtime == null) return@produceState
        while (true) {
            value = System.currentTimeMillis()
            delay(60_000L - value % 60_000L)
        }
    }
    val endTime = remember(runtime, context, now) {
        runtime?.let {
            android.text.format.DateFormat.getTimeFormat(context).format(Date(now + it * 60_000L))
        }
    }
    val releaseDate = remember(state.previewDate, state.year, state.isEpisode) {
        state.previewDate?.let { date ->
            val parts = date.take(10).split('-').mapNotNull(String::toIntOrNull)
            if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else date
        } ?: state.year.takeUnless { state.isEpisode }
    }
    val stillIndex by produceState(0, state.previewImages, state.isEpisode) {
        value = 0
        if (!state.isEpisode || state.previewImages.size < 2) return@produceState
        while (true) {
            delay(6_200)
            value = (value + 1) % state.previewImages.size
        }
    }
    val trailer by produceState<TrailerPlaybackSource?>(null, state.previewTrailerIds, state.videoId) {
        value = onResolveTrailer(state)
    }
    var trailerFailed by remember(trailer) { mutableStateOf(false) }
    var logoFailed by remember(state.logo) { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val frame = RoundedCornerShape(16.dp)
        Box(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().aspectRatio(16f / 9)
                .clip(frame).background(Color.Black).border(1.dp, Color.White.copy(alpha = 0.08f), frame),
            contentAlignment = Alignment.Center
        ) {
            val still = state.previewImages.getOrNull(stillIndex) ?: state.backdrop ?: state.poster
            if (still == null) {
                Icon(Icons.Default.Movie, null, Modifier.size(40.dp), tint = Color.White.copy(alpha = 0.42f))
            } else {
                Crossfade(targetState = still, animationSpec = tween(650), label = "Picker still") { image ->
                    AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            if (trailer != null && !trailerFailed) {
                TrailerPlayer(
                    trailerUrl = trailer?.videoUrl,
                    isPlaying = true,
                    muted = true,
                    loop = true,
                    onEnded = {},
                    onError = { trailerFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (state.logo != null && !logoFailed) {
            AsyncImage(
                model = state.logo,
                contentDescription = state.title,
                modifier = Modifier.padding(top = 32.dp).widthIn(max = 500.dp).fillMaxWidth().height(90.dp),
                contentScale = ContentScale.Fit,
                onError = { logoFailed = true }
            )
        } else {
            Text(
                text = state.title,
                modifier = Modifier.padding(top = 32.dp),
                style = pickerText(44, 400),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (state.isEpisode) {
            val episodeLabel = stringResource(R.string.stream_episode_label, state.season ?: 0, state.episode ?: 0)
            Text(
                text = state.episodeName ?: episodeLabel,
                modifier = Modifier.padding(top = 8.dp),
                style = pickerText(17),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        FlowRow(
            modifier = Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
        ) {
            val color = Color.White.copy(alpha = 0.72f)
            releaseDate?.let { Text(it, color = color, style = pickerText(14)) }
            runtime?.let { Text(formatPickerRuntime(it), color = color, style = pickerText(14)) }
            endTime?.let { Text(stringResource(R.string.picker_ends_at, it), color = color, style = pickerText(14)) }
        }
    }
}

internal fun formatPickerRuntime(minutes: Int): String = buildList {
    if (minutes >= 60) add("${minutes / 60}h")
    if (minutes % 60 > 0 || minutes < 60) add("${minutes % 60}min")
}.joinToString(" ")

@Composable
internal fun PickerDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
}


@Composable
internal fun PickerIconButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier.size(36.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (focused) 0.19f else 0.07f))
            .border(1.dp, Color.White.copy(alpha = if (focused) 0.68f else 0.09f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, Modifier.size(17.dp), tint = Color.White.copy(alpha = 0.9f))
    }
}

@Composable
internal fun PickerSourceChip(
    name: String,
    count: Int?,
    logo: String?,
    selected: Boolean,
    selectable: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier.height(34.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (selected || focused) 0.13f else 0.05f))
            .border(1.dp, Color.White.copy(alpha = if (focused) 0.67f else if (selected) 0.21f else 0.07f), CircleShape)
            .selectable(selected = selected, enabled = selectable, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (logo != null) AsyncImage(logo, null, Modifier.size(16.dp), contentScale = ContentScale.Fit)
        val alpha = if (selected || focused) 0.96f else if (selectable) 0.72f else 0.46f
        Text(name, color = Color.White.copy(alpha = alpha), style = pickerText(12), maxLines = 1)
        count?.let {
            Text(
                it.toString(),
                modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.1f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                color = Color.White.copy(alpha = alpha),
                style = pickerText(10, 800)
            )
        }
    }
}

@Composable
internal fun PickerProviderLogo(model: Any?) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.32f)),
        contentAlignment = Alignment.Center
    ) {
        if (model == null) {
            Icon(Icons.Default.Movie, null, Modifier.size(16.dp), tint = Color.White.copy(alpha = 0.6f))
        } else {
            AsyncImage(model, null, Modifier.size(24.dp), contentScale = ContentScale.Fit)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PickerFormatBadges(badges: List<StreamBadge>) {
    FlowRow(
        modifier = Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val shape = RoundedCornerShape(11.dp)
        badges.filter { it.imageURL.isNotBlank() }.forEach {
            Box(
                Modifier.height(36.dp).border(BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)), shape)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(it.imageURL, it.name, Modifier.height(24.dp).widthIn(min = 30.dp, max = 112.dp), contentScale = ContentScale.Fit)
            }
        }
    }
}