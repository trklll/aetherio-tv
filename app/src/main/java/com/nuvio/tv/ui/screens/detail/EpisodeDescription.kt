package com.nuvio.tv.ui.screens.detail

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.SoftShadowText
import com.nuvio.tv.bigPictureRailFocusTarget
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.ui.components.LightweightCard
import com.nuvio.tv.ui.screens.player.playerGlassSurface
import com.nuvio.tv.ui.util.localizeEpisodeTitle
import com.nuvio.tv.ui.util.localizedGenreLabel
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import java.util.Locale
import kotlin.math.ceil

private val episodeSecondary = Color.White.copy(alpha = 0.62f)

@Composable
internal fun EpisodeDescriptionCard(
    episode: Video,
    ageRating: String?,
    thumbnailFocused: Boolean,
    enabled: Boolean,
    requester: FocusRequester,
    thumbnailRequester: FocusRequester,
    downRequester: FocusRequester?,
    onFocused: () -> Unit,
    onNavigateSideways: (KeyEvent) -> Unit,
    onClick: () -> Unit
) {
    val layout = currentBigPictureDetailLayout()
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) layout.episodeCardFocusScale else 1f, label = "episodeDescriptionScale")
    val backgroundAlpha by animateFloatAsState(
        if (focused) 0.20f else if (thumbnailFocused) 0.10f else 0f,
        label = "episodeDescriptionTint"
    )
    val shape = RoundedCornerShape(layout.dp(16))
    val thumbnailFocusOverhang = layout.episodeCardHeight * ((layout.episodeCardFocusScale - 1f) / 2f)
    LightweightCard(
        onClick = onClick,
        shape = shape,
        containerColor = Color.Transparent,
        modifier = Modifier.padding(top = thumbnailFocusOverhang + layout.dp(6))
            .width(layout.episodeCardWidth)
            .layout { measurable, constraints ->
                val card = measurable.measure(constraints)
                // The focus scale grows from the top edge; reserve its full height in the row.
                val focusedHeight = ceil(card.height * layout.episodeCardFocusScale).toInt()
                layout(card.width, focusedHeight.coerceAtMost(constraints.maxHeight)) {
                    card.placeRelative(0, 0)
                }
            }
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0f)
                scaleX = scale
                scaleY = scale
            }
            .bigPictureRailFocusTarget(requester)
            .onFocusChanged {
                focused = it.isFocused
                if (focused) onFocused()
            }
            .focusProperties {
                canFocus = enabled
                up = thumbnailRequester
                down = downRequester ?: FocusRequester.Cancel
            }
            .onPreviewKeyEvent {
                val key = it.nativeKeyEvent
                if (key.action == KeyEvent.ACTION_DOWN &&
                    (key.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || key.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)
                ) {
                    onNavigateSideways(key)
                    true
                } else {
                    false
                }
            }
    ) {
        EpisodeDescriptionContent(episode, ageRating, Modifier.background(Color.White.copy(alpha = backgroundAlpha), shape))
    }
}

@Composable
internal fun EpisodeDescriptionContent(
    episode: Video,
    ageRating: String?,
    modifier: Modifier = Modifier,
    overviewMaxLines: Int = 5,
    highlighted: Boolean = false,
) {
    val layout = currentBigPictureDetailLayout()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(episode.released, episode.tmdbAirDate, locale) {
        formatEpisodeCardDate(episode, locale)
    }
    val primary = if (highlighted) Color.Black else Color.White
    val secondary = if (highlighted) Color.Black.copy(alpha = 0.72f) else episodeSecondary

    Column(
        modifier.fillMaxWidth().padding(horizontal = layout.dp(12), vertical = layout.dp(6)),
        verticalArrangement = Arrangement.spacedBy(layout.dp(2))
    ) {
        val label = stringResource(R.string.episodes_episode)
        SoftShadowText(
            (episode.episode?.let { "$label $it" } ?: label).uppercase(),
            style = detailTextStyle(15, 18), color = secondary, drawShadow = !highlighted
        )
        SoftShadowText(
            episode.title.localizeEpisodeTitle(context),
            style = detailTextStyle(16, 20, FontWeight.Medium), color = primary, drawShadow = !highlighted,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        val overview = if (episode.available == false) stringResource(R.string.episodes_unavailable)
        else episode.overview?.trim().orEmpty()
        if (overview.isNotEmpty()) {
            SoftShadowText(
                overview, style = detailTextStyle(15, 20), color = secondary, drawShadow = !highlighted,
                maxLines = overviewMaxLines, overflow = TextOverflow.Ellipsis
            )
        }
        val rating = ageRating?.takeIf { it.isNotBlank() }
        if (date != null || rating != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(layout.dp(8)), verticalAlignment = Alignment.CenterVertically) {
                if (date != null) {
                    SoftShadowText(date, style = detailTextStyle(14, 18), color = secondary, drawShadow = !highlighted)
                }
                if (rating != null) {
                    SoftShadowText(
                        rating, modifier = Modifier.border(layout.dp(1), secondary, RoundedCornerShape(layout.dp(2)))
                            .padding(horizontal = layout.dp(4)),
                        style = detailTextStyle(14, 17), color = secondary, drawShadow = !highlighted
                    )
                }
            }
        }
    }
}

@Composable
internal fun EpisodeDescriptionOverlay(
    episode: Video?,
    meta: Meta,
    haze: HazeState?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val title = episode?.title?.localizeEpisodeTitle(context) ?: meta.name
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(episode, meta.released, meta.releaseInfo, locale) {
        if (episode != null) formatEpisodeCardDate(episode, locale)
        else formatDetailReleaseDate(meta.released, meta.releaseInfo, locale)
            ?: detailReleaseYear(meta.releaseInfo ?: meta.released)
    }
    val runtime = if (episode != null) episode.runtime?.takeIf { it > 0 }?.let { formatRuntime(it.toString()) }
        else meta.runtime?.let(::formatRuntime)
    val rating = meta.ageRating?.takeIf { it.isNotBlank() }
    val country = remember(meta.country, context) {
        val locale = context.resources.configuration.locales[0]
        meta.country?.takeIf { it.isNotBlank() }?.split(',')?.joinToString(", ") {
            val region = it.trim()
            if (region.length == 2 && region.all { it in 'a'..'z' || it in 'A'..'Z' }) Locale.Builder().setRegion(region).build().getDisplayCountry(locale)
            else region
        }
    }
    val facts = listOfNotNull(
        date?.let { stringResource(R.string.episode_details_release) to it },
        runtime?.let { stringResource(R.string.episode_details_duration) to it },
        rating?.let { stringResource(R.string.episode_details_rating) to it },
        country?.let { stringResource(R.string.episode_details_origin) to it }
    )
    val genres = meta.genres.joinToString(" · ") { localizedGenreLabel(context, it) }
    val code = if (episode?.season != null && episode.episode != null) {
        stringResource(R.string.season_episode_format, episode.season, episode.episode)
    } else {
        null
    }
    val overview = (if (episode != null) episode.overview else meta.description)?.trim().orEmpty()
    DetailDescriptionOverlay(
        key = episode?.id ?: meta.id,
        title = title,
        overview = overview,
        haze = haze,
        genres = genres,
        code = code,
        date = date,
        runtime = runtime,
        facts = facts,
        onDismiss = onDismiss
    )
}

@Composable
internal fun DetailDescriptionOverlay(
    key: String,
    title: String,
    overview: String,
    haze: HazeState?,
    genres: String = "",
    code: String? = null,
    date: String? = null,
    runtime: String? = null,
    facts: List<Pair<String, String>> = emptyList(),
    onDismiss: () -> Unit
) {
    val layout = currentBigPictureDetailLayout()
    val density = LocalDensity.current
    val focus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    var scrollTarget by remember { mutableStateOf(0) }
    val backdropDim by animateFloatAsState(
        targetValue = 0.44f,
        animationSpec = tween(180),
        label = "episodeDescriptionBackdropDim"
    )

    BackHandler(onBack = onDismiss)
    LaunchedEffect(key) { focus.requestFocusAfterFrames() }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = backdropDim)),
        contentAlignment = Alignment.Center
    ) {
        val shape = RoundedCornerShape(layout.dp(54))
        Box(
            Modifier.width(minOf(layout.dp(600), maxWidth * 0.9f))
                .heightIn(max = maxHeight * 0.86f)
                .playerGlassSurface(haze, shape, layout.scale)
                .background(Color.Black.copy(alpha = if (haze != null) 0.38f else 0.20f))
                .semantics { paneTitle = title }
                .focusRequester(focus)
                .focusProperties {
                    up = FocusRequester.Cancel
                    down = FocusRequester.Cancel
                    left = FocusRequester.Cancel
                    right = FocusRequester.Cancel
                }
                .onPreviewKeyEvent {
                    val key = it.nativeKeyEvent
                    if (key.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    val sign = when (key.keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP -> -1
                        KeyEvent.KEYCODE_DPAD_DOWN -> 1
                        else -> return@onPreviewKeyEvent false
                    }
                    val start = if (scrollJob?.isActive == true) scrollTarget else scroll.value
                    val step = with(density) { layout.dp(96).roundToPx() }
                    scrollTarget = (start + step * sign).coerceIn(0, scroll.maxValue)
                    scrollJob?.cancel()
                    scrollJob = scope.launch {
                        scroll.animateScrollTo(scrollTarget, tween(320, easing = LinearOutSlowInEasing))
                    }
                    true
                }
                .focusable()
        ) {
            Column(
                Modifier.verticalScroll(scroll).padding(horizontal = layout.dp(53), vertical = layout.dp(49))
            ) {
                Text(title, style = detailTextStyle(26, 31, FontWeight.Bold), color = Color.White)
                if (genres.isNotEmpty()) {
                    Text(genres, style = detailTextStyle(16, 20), color = episodeSecondary)
                }
                if (overview.isNotEmpty()) {
                    Spacer(Modifier.height(layout.dp(24)))
                    Text(
                        buildAnnotatedString {
                            if (code != null) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$code: ") }
                            append(overview)
                        },
                        style = detailTextStyle(20, 25), color = Color.White,
                        maxLines = Int.MAX_VALUE,
                        overflow = TextOverflow.Clip
                    )
                }
                if (date != null || runtime != null) {
                    Spacer(Modifier.height(layout.dp(10)))
                    Text(listOfNotNull(date, runtime).joinToString(" · "), style = detailTextStyle(16, 20),
                        color = episodeSecondary)
                }
                if (facts.isNotEmpty()) {
                    Spacer(Modifier.height(layout.dp(24)))
                    Text(stringResource(R.string.episode_details_information),
                        style = detailTextStyle(21, 26, FontWeight.Bold), color = Color.White)
                    facts.forEach { (label, value) ->
                        Spacer(Modifier.height(layout.dp(17)))
                        Text(label, style = detailTextStyle(16, 20, FontWeight.Medium), color = Color.White)
                        Text(value, style = detailTextStyle(16, 20), color = episodeSecondary)
                    }
                }
            }
        }
    }
}
