@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.ui.theme.responsiveBigPictureScale

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.core.tmdb.TmdbEnrichment
import com.nuvio.tv.data.local.DetailCustomization
import com.nuvio.tv.data.remote.api.FeaturedDetailAward
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.core.tmdb.tmdbContentTypeFromApiType
import com.nuvio.tv.R
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import com.nuvio.tv.ui.screens.detail.BigPictureDetailLayout
import com.nuvio.tv.ui.screens.detail.DetailHeroCopy
import com.nuvio.tv.ui.screens.detail.DetailHeroCredits
import com.nuvio.tv.ui.screens.detail.DetailHeroSynopsis
import com.nuvio.tv.ui.screens.detail.LocalBigPictureDetailLayout
import com.nuvio.tv.ui.screens.detail.currentBigPictureDetailLayout
import com.nuvio.tv.ui.screens.detail.detailMediaType
import com.nuvio.tv.ui.screens.detail.detailReleaseYear
import com.nuvio.tv.ui.screens.detail.detailTextStyle
import com.nuvio.tv.ui.screens.detail.drawDetailVignette
import com.nuvio.tv.ui.screens.detail.formatRuntime
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PreviewEase = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
private val PreviewCloseEase = CubicBezierEasing(0.55f, 0.06f, 0.68f, 0.19f)
private val CarouselEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
internal fun BigPictureTitlePreview(
    items: List<ModernCarouselItem>,
    selectedIndex: Int,
    source: Rect?,
    returning: Boolean,
    viewModel: HomeViewModel,
    onMove: (Int) -> Unit,
    onDismiss: () -> Unit,
    onExpand: (String?) -> Unit
) {
    val focus = remember { FocusRequester() }
    val motion = remember { Animatable(if (returning || source == null) 1f else 0f) }
    val trackPosition = remember { Animatable(selectedIndex.toFloat()) }
    var settledPosition by remember { mutableIntStateOf(selectedIndex) }
    val scope = rememberCoroutineScope()
    var moving by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var revealed by remember(selectedIndex, closing) { mutableStateOf(returning || source == null) }
    val titleCard = items[selectedIndex]
    val catalogItem = titleCard.payload as? ModernPayload.Catalog
    val customizationStore = viewModel.detailCustomizationStore
    val customizationFlow = remember(catalogItem) {
        catalogItem?.let { customizationStore.observe(customizationStore.mediaKey(it.itemType, it.itemId)) }
    }
    val customization = customizationFlow?.collectAsStateWithLifecycle(DetailCustomization())?.value ?: DetailCustomization()
    var compactDetail by remember(titleCard.key) { mutableStateOf<CompactDetail?>(null) }
    LaunchedEffect(titleCard.key) {
        try {
            viewModel.loadCompactDetail(titleCard) { compactDetail = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keep the catalog data visible if optional preview metadata is unavailable.
        }
    }

    val expansion = remember { Animatable(if (returning) 1f else 0f) }
    val expandedProgress = expansion.value
    val openDetail by rememberUpdatedState(onExpand)
    val activeBackdrop by rememberUpdatedState(
        customization.backdrop ?: compactDetail?.metadata?.detailBackdrop ?: titleCard.heroPreview.backdrop
    )
    LaunchedEffect(expanded) {
        expansion.animateTo(if (expanded) 1f else 0f, tween(if (expanded) 500 else 460, easing = PreviewEase))
        if (expanded) openDetail(activeBackdrop)
    }

    fun move(step: Int) {
        if (moving || motion.value < 1f || items.size < 2) return
        moving = true
        scope.launch {
            val destination = settledPosition + step
            trackPosition.animateTo(destination.toFloat(), tween(720, easing = CarouselEase))
            settledPosition = destination
            onMove(destination.mod(items.size))
            moving = false
        }
    }

    LaunchedEffect(closing) {
        if (closing) {
            if (source != null) motion.animateTo(0f, tween(260, easing = PreviewCloseEase))
            onDismiss()
        } else {
            motion.animateTo(1f, tween(450, easing = PreviewEase))
        }
    }
    LaunchedEffect(selectedIndex, closing) {
        if (!closing) {
            delay(if (source == null) 450 else 1350)
            revealed = true
        }
    }

    Dialog(
        onDismissRequest = { if (expanded) expanded = false else closing = true },
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        LaunchedEffect(focus) {
            withFrameNanos { }
            focus.requestFocus()
        }
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setWindowAnimations(0)
            window?.setDimAmount(0f)
        }
        BoxWithConstraints(
            Modifier.fillMaxSize().clipToBounds()
                .background(Color(0xFF1E1E1E).copy(alpha = motion.value))
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (closing) return@onPreviewKeyEvent true
                    when (event.key) {
                        Key.DirectionLeft -> if (expanded) Unit else move(-1)
                        Key.DirectionRight -> if (expanded) Unit else move(1)
                        Key.DirectionUp, Key.Escape -> {
                            if (expanded) expanded = false else closing = true
                        }
                        Key.DirectionDown, Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            if (!moving && event.nativeKeyEvent.repeatCount == 0) {
                                expanded = true
                            }
                        }
                        else -> return@onPreviewKeyEvent false
                    }
                    true
                }
                .focusable()
        ) {
            val layout = BigPictureDetailLayout(responsiveBigPictureScale(maxWidth, 1600.dp))
            val viewportHeight = maxHeight
            val density = LocalDensity.current
            val scale = minOf(
                responsiveBigPictureScale(maxWidth, 960.dp),
                responsiveBigPictureScale(maxHeight, 540.dp)
            )
            val panelWidth = minOf(maxWidth - (168 * scale).dp, maxWidth * 0.84f)
            val panelLeft = (maxWidth - panelWidth) / 2
            val panelTop = (28 * scale).dp
            val panelHeight = maxHeight - panelTop
            val detailLeft = lerp(panelLeft, 0.dp, expandedProgress)
            val detailTop = lerp(panelTop, 0.dp, expandedProgress)
            val detailWidth = lerp(panelWidth, maxWidth, expandedProgress)
            val detailHeight = lerp(panelHeight, maxHeight, expandedProgress)
            val radius = (14 * scale * (1f - expandedProgress) * motion.value).dp
            val panelShape = RoundedCornerShape(topStart = radius, topEnd = radius)
            val gap = (12 * scale).dp
            val sourceWidth = source?.let { with(density) { it.width.toDp() } } ?: panelWidth
            val sourceHeight = source?.let { with(density) { it.height.toDp() } } ?: panelHeight
            val sourceLeft = source?.let { with(density) { it.left.toDp() } } ?: panelLeft
            val sourceTop = source?.let { with(density) { it.top.toDp() } } ?: panelTop

            // Absolute slots keep the artwork mounted as it moves across the viewport.
            val center = trackPosition.value.roundToInt()
            val neighbours = when {
                items.size > 1 -> (center - 2)..(center + 2)
                else -> center..center
            }
            for (slot in neighbours) {
                val active = slot == settledPosition
                val card = items[slot.mod(items.size)]
                val displacement = slot - trackPosition.value
                val x = if (active) {
                    lerp(sourceLeft, detailLeft, motion.value) + (detailWidth + gap) * displacement
                } else {
                    detailLeft + (detailWidth + gap + panelLeft * (1f - motion.value)) * displacement
                }
                val y = if (active) lerp(sourceTop, detailTop, motion.value) else detailTop
                key(slot, card.key) {
                    Box(
                        Modifier.offset(x, y)
                            .size(
                                if (active) lerp(sourceWidth, detailWidth, motion.value) else detailWidth,
                                if (active) lerp(sourceHeight, detailHeight, motion.value) else detailHeight
                            )
                            .clip(panelShape)
                            .background(Color.Black)
                            .then(
                                if (active) {
                                    Modifier.semantics { contentDescription = card.title }
                                        .focusProperties { canFocus = false }.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null, role = Role.Button,
                                            onClick = {
                                                if (!closing && !moving) {
                                                    expanded = true
                                                }
                                            }
                                        )
                                } else Modifier
                            )
                    ) {
                        val metadata = compactDetail?.metadata.takeIf { active && card.key == titleCard.key }
                        PreviewArtwork(card, dimmed = active && revealed && !moving, resolvedBackdrop = if (active) customization.backdrop ?: metadata?.detailBackdrop else null)
                        if (!active) return@Box
                        val item = card.metaPreview
                        AnimatedVisibility(
                            visible = revealed && !moving && !closing,
                            enter = EnterTransition.None,
                            exit = ExitTransition.None,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            CompositionLocalProvider(LocalBigPictureDetailLayout provides layout) {
                                val heroHeight = layout.heroHeight(lerp(panelHeight, viewportHeight, expandedProgress))
                                Box(Modifier.fillMaxSize()) {
                                    Box(Modifier.fillMaxSize().then(previewReveal(0, returning))) {
                                        compactDetail?.let { CompactDetailPeek(it, heroHeight) }
                                    }
                                    Box(
                                        Modifier.fillMaxWidth()
                                            .height(heroHeight)
                                    ) {
                                        DetailHeroCopy(
                                            title = metadata?.localizedTitle ?: card.title,
                                            logo = customization.logo ?: metadata?.logo ?: item?.logo ?: card.heroPreview.logo,
                                            typeLabel = item?.let { detailMediaType(it.type, it.apiType) }
                                                ?: card.heroPreview.contentTypeText.orEmpty(),
                                            genres = metadata?.genres?.takeIf { it.isNotEmpty() } ?: item?.genres.orEmpty(),
                                            description = metadata?.description ?: item?.description,
                                            year = detailReleaseYear(metadata?.releaseInfo ?: item?.releaseInfo ?: item?.released),
                                            runtime = (metadata?.runtimeMinutes?.toString() ?: item?.runtime)?.let(::formatRuntime),
                                            modifier = Modifier.align(Alignment.BottomStart)
                                                .padding(start = layout.gutter, bottom = layout.dp(16)),
                                            synopsis = {
                                                DetailHeroSynopsis(it, moreLabel = stringResource(R.string.big_picture_detail_more))
                                            },
                                            reveal = { delay -> previewReveal(delay, returning) }
                                        ) {
                                            PreviewHeroActions(customization.rating != null)
                                        }
                                        DetailHeroCredits(
                                            cast = (metadata?.director.orEmpty() +
                                                metadata?.castMembers.orEmpty().map { it.name }).distinct(),
                                            directors = metadata?.director ?: item?.director.orEmpty(), awards = null,
                                            featuredAward = compactDetail?.featuredAward,
                                            modifier = Modifier.align(Alignment.BottomEnd)
                                                .padding(end = layout.gutter, bottom = layout.dp(16))
                                                .then(previewReveal(360, returning))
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

@Composable
private fun previewReveal(delayMillis: Int, returning: Boolean): Modifier {
    val layout = currentBigPictureDetailLayout()
    val reveal = remember { Animatable(if (returning) 1f else 0f) }
    LaunchedEffect(reveal) {
        reveal.animateTo(1f, tween(520, delayMillis, PreviewEase))
    }
    return Modifier.graphicsLayer {
        alpha = reveal.value
        translationY = layout.dp(10).toPx() * (1f - reveal.value)
    }
}

@Composable
private fun PreviewArtwork(card: ModernCarouselItem, dimmed: Boolean, resolvedBackdrop: String?) {
    val backdrop = (resolvedBackdrop ?: card.heroPreview.backdrop)?.takeUnless { it == card.imageUrl }
    var backdropReady by remember(backdrop) { mutableStateOf(false) }
    if (!backdropReady) {
        AsyncImage(card.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    if (backdrop != null) {
        AsyncImage(
            backdrop, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            onSuccess = { backdropReady = true }
        )
    }
    if (dimmed) {
        Box(Modifier.fillMaxSize().drawBehind { drawDetailVignette() })
    }
}

@Composable
private fun PreviewHeroActions(rated: Boolean) {
    val layout = currentBigPictureDetailLayout()
    Row(
        horizontalArrangement = Arrangement.spacedBy(layout.dp(12)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.height(layout.dp(42)).clip(RoundedCornerShape(50))
                .background(Color.White).padding(horizontal = layout.dp(30)),
            horizontalArrangement = Arrangement.spacedBy(layout.dp(8)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(layout.dp(16)), tint = Color.Black)
            Text(
                stringResource(R.string.hero_play), color = Color.Black,
                style = detailTextStyle(15, 20, FontWeight.Bold).copy(shadow = null)
            )
        }
        PreviewHeroIcon(Icons.Rounded.MoreHoriz)
        PreviewHeroIcon(if (rated) Icons.Rounded.Star else Icons.Rounded.StarBorder)
    }
}

@Composable
private fun PreviewHeroIcon(icon: ImageVector) {
    val layout = currentBigPictureDetailLayout()
    Box(
        Modifier.size(layout.dp(42)).background(Color.White.copy(alpha = 0.08f), CircleShape)
            .border(layout.dp(1), Color.White.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(layout.dp(20)), tint = Color.White)
    }
}

private data class CompactDetail(
    val metadata: TmdbEnrichment,
    val episodeArtwork: List<String?> = emptyList(),
    val hasSeasonTabs: Boolean = false,
    val featuredAward: FeaturedDetailAward? = null
)

private suspend fun HomeViewModel.loadCompactDetail(
    card: ModernCarouselItem,
    publish: (CompactDetail) -> Unit
) = coroutineScope {
    val item = card.metaPreview ?: return@coroutineScope
    val type = tmdbContentTypeFromApiType(item.apiType) ?: return@coroutineScope
    val id = tmdbService.ensureTmdbId(item.id, item.apiType, fallbackImdbId = item.imdbId) ?: return@coroutineScope
    val language = tmdbSettingsDataStore.settings.value.language
    val metadata = tmdbMetadataService.fetchEnrichment(id, type, language) ?: return@coroutineScope
    val seasons = metadata.seasonEpisodeCounts.keys.filter { it > 0 }.sorted()
    var detail = CompactDetail(metadata, hasSeasonTabs = seasons.size > 1)
    publish(detail)
    launch {
        val kind = when {
            item.apiType.equals("anime", ignoreCase = true) -> "anime"
            type == com.nuvio.tv.domain.model.ContentType.MOVIE -> "movie"
            else -> "tv"
        }
        val award = try {
            tmdbMetadataService.fetchFeaturedDetailAward(id.toIntOrNull(), item.imdbId, kind)
        } catch (_: java.io.IOException) {
            null
        }
        detail = detail.copy(featuredAward = award)
        publish(detail)
    }
    launch {
        val episodes = seasons.firstOrNull()?.let { season ->
            tmdbMetadataService.fetchEpisodeEnrichment(id, listOf(season), language)
                .entries.sortedBy { it.key.second }.take(5).map { it.value.thumbnail ?: metadata.detailBackdrop }
        }.orEmpty()
        detail = detail.copy(episodeArtwork = episodes)
        publish(detail)
    }
    Unit
}

@Composable
private fun CompactDetailPeek(detail: CompactDetail, heroHeight: Dp) {
    val layout = currentBigPictureDetailLayout()
    val trailerId = detail.metadata.trailers.firstNotNullOfOrNull { it.ytId?.takeIf(String::isNotBlank) }
    val episodes = detail.episodeArtwork
    val artwork = if (episodes.isNotEmpty()) episodes
    else listOfNotNull(trailerId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" })
    if (artwork.isEmpty()) return

    val width = layout.dp(if (episodes.isEmpty()) 399 else 347)
    val gap = layout.dp(22)
    val top = when {
        episodes.isEmpty() -> layout.dp(34)
        detail.hasSeasonTabs -> layout.dp(74)
        else -> layout.dp(52)
    }
    artwork.forEachIndexed { index, url ->
        val shape = RoundedCornerShape(layout.dp(14))
        AsyncImage(
            model = url, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier
                .offset(x = layout.gutter + (width + gap) * index, y = heroHeight + top)
                .size(width, width * (9f / 16f))
                .clip(shape).background(Color(0xFF2B2B2D))
                .border(layout.dp(1), Color.White.copy(alpha = 0.12f), shape)
        )
    }
}
