@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nuvio.tv.ui.components.contentRowTitleColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupPositionProvider
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.R
import com.nuvio.tv.data.remote.api.FeaturedDetailAward
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.StreamingPlatform
import com.nuvio.tv.ui.screens.platform.titleArt
import com.nuvio.tv.ui.components.TvMediaRows
import com.nuvio.tv.ui.components.SoftShadowText
import com.nuvio.tv.ui.util.localizedGenreLabel

/** Responsive detail layout; popup surfaces share the same app-wide UI scale. */
@Immutable
internal data class BigPictureDetailLayout(val scale: Float) {
    fun dp(cssPx: Number) = (cssPx.toFloat() * scale).dp
    fun sp(cssPx: Number) = (cssPx.toFloat() * scale).sp

    val gutter get() = dp(32)
    fun mediaDp(pixels: Float) = TvMediaRows.dp(pixels, scale * (1600f / 1920f))

    val shelfGutter get() = mediaDp(TvMediaRows.GUTTER)
    val shelfItemGap get() = mediaDp(TvMediaRows.CARD_GAP)
    val episodeCardWidth get() = mediaDp(410f)
    val episodeCardHeight get() = mediaDp(232f)
    val episodeCardFocusScale get() = 1.10f
    val rowGap get() = mediaDp(TvMediaRows.ROW_GAP)
    fun heroHeight(viewportHeight: Dp): Dp = viewportHeight * 0.905f

    fun seriesHeroHeight(viewportHeight: Dp): Dp = heroHeight(viewportHeight)
}

internal class DetailMenuPosition(
    private val margin: Int,
    private val gap: Int,
    private val anchor: Rect?
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
        val bounds = anchor?.let { IntRect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
            ?: anchorBounds
        val right = bounds.right + gap
        val left = bounds.left - popupContentSize.width - gap
        val side = if (layoutDirection == LayoutDirection.Rtl) {
            listOf(left, right).firstOrNull { it in margin..maxX }
        } else {
            listOf(right, left).firstOrNull { it in margin..maxX }
        }
        val x = side ?: bounds.right - popupContentSize.width
        val y = if (side == null) bounds.bottom + gap else bounds.top
        return IntOffset(x.coerceIn(margin, maxX), y.coerceIn(margin, maxY))
    }
}

@Composable
internal fun detailMenuPosition(layout: BigPictureDetailLayout, anchor: Rect?): DetailMenuPosition {
    return with(LocalDensity.current) {
        DetailMenuPosition(layout.dp(16).roundToPx(), layout.dp(20).roundToPx(), anchor)
    }
}

internal val LocalBigPictureDetailLayout = staticCompositionLocalOf<BigPictureDetailLayout?> { null }

@Composable
internal fun currentBigPictureDetailLayout(): BigPictureDetailLayout =
    LocalBigPictureDetailLayout.current
        ?: BigPictureDetailLayout(LocalConfiguration.current.screenWidthDp / 1600f)

@Composable
internal fun detailViewportHeight(): Dp {
    val height = LocalWindowInfo.current.containerSize.height
    return if (height > 0) with(LocalDensity.current) { height.toDp() }
    else LocalConfiguration.current.screenHeightDp.dp
}

@Composable
internal fun detailTextStyle(size: Number, lineHeight: Number, weight: FontWeight = FontWeight.Normal): TextStyle {
    val layout = currentBigPictureDetailLayout()
    val density = LocalDensity.current
    val shadow = with(density) { layout.dp(2).toPx() }
    return MaterialTheme.typography.bodyMedium.copy(
        fontSize = layout.sp(size),
        lineHeight = layout.sp(lineHeight),
        fontWeight = weight,
        letterSpacing = 0.sp,
        shadow = Shadow(Color.Black.copy(alpha = 0.9f), Offset(0f, shadow / 2f), shadow * 2f)
    )
}

@Composable
internal fun detailMediaType(type: ContentType, rawType: String): String =
    when {
        type == ContentType.MOVIE -> stringResource(R.string.type_movie)
        rawType.equals("anime", ignoreCase = true) -> "Anime"
        else -> stringResource(R.string.big_picture_detail_tv_show)
    }

@Composable
internal fun DetailHeroArtworkTitle(
    title: String,
    logo: String?,
    modifier: Modifier = Modifier,
    contentHeader: Boolean = false,
    fullScreenHero: Boolean = false
) {
    val layout = currentBigPictureDetailLayout()
    val context = LocalContext.current
    var failed by remember(logo) { mutableStateOf(false) }
    val displayLogo = remember(logo) { logo?.let(::tmdbLogoUrlForDisplay) }
    val fallbackAlpha = animateFloatAsState(
        targetValue = if (failed) 1f else 0f,
        animationSpec = tween(220),
        label = "Detail title fallback"
    )
    if (!displayLogo.isNullOrBlank() && !failed) {
        val request = remember(context, displayLogo) {
            ImageRequest.Builder(context).data(displayLogo).crossfade(220).build()
        }
        val alignment = when {
            contentHeader -> Alignment.Center
            fullScreenHero -> Alignment.BottomStart
            else -> Alignment.CenterStart
        }
        Box(
            modifier.height(layout.dp(if (contentHeader) 81 else 100))
                .widthIn(max = layout.dp(if (contentHeader) 504 else if (fullScreenHero) 280 else 300)),
            contentAlignment = alignment
        ) {
            AsyncImage(
                model = request,
                modifier = Modifier.fillMaxWidth(),
                contentDescription = if (contentHeader) null else title,
                onError = { failed = true },
                contentScale = ContentScale.Fit,
                alignment = alignment
            )
        }
    } else {
        SoftShadowText(
            title,
            modifier = if (failed) modifier.graphicsLayer { alpha = fallbackAlpha.value } else modifier,
            color = Color.White,
            style = if (contentHeader) detailTextStyle(22, 24, FontWeight.ExtraBold)
            else detailTextStyle(41.6, 44, FontWeight.Black),
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DetailHeroCopy(
    title: String,
    logo: String?,
    typeLabel: String,
    genres: List<String>,
    description: String?,
    year: String?,
    runtime: String?,
    modifier: Modifier = Modifier,
    fullScreenHero: Boolean = false,
    platform: StreamingPlatform? = null,
    ageRating: String? = null,
    synopsis: (@Composable (String) -> Unit)? = null,
    ratings: @Composable () -> Unit = {},
    reveal: @Composable (Int) -> Modifier = { Modifier },
    actions: @Composable () -> Unit
) {
    val layout = currentBigPictureDetailLayout()
    Column(modifier.widthIn(max = layout.dp(if (fullScreenHero) 440 else 456))) {
        DetailHeroArtworkTitle(title, logo, modifier = reveal(0), fullScreenHero = fullScreenHero)
        Spacer(Modifier.height(layout.dp(if (fullScreenHero) 9 else 17)))
        val metadata = listOf(typeLabel) + genres.take(2).map { localizedGenreLabel(it) }
        Row(reveal(0), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(layout.dp(8))) {
            if (platform != null) {
                AsyncImage(
                    model = platform.titleArt,
                    contentDescription = platform.title,
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.height(layout.dp(17)).widthIn(max = layout.dp(78)),
                    contentScale = ContentScale.Fit
                )
            }
            SoftShadowText(
                metadata.joinToString(" · "), modifier = Modifier.weight(1f, fill = false),
                color = Color.White.copy(alpha = 0.8f),
                style = if (fullScreenHero) detailTextStyle(16, 22, FontWeight.Medium)
                else detailTextStyle(15, 22, FontWeight.Medium),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (!ageRating.isNullOrBlank()) {
                val textColor = Color.White.copy(alpha = 0.84f)
                SoftShadowText(
                    ageRating,
                    color = textColor,
                    style = detailTextStyle(12, 13, FontWeight.Bold),
                    modifier = Modifier.border(layout.dp(1), textColor, RoundedCornerShape(layout.dp(2)))
                        .padding(horizontal = layout.dp(4), vertical = layout.dp(1))
                )
            }
        }
        if (!description.isNullOrBlank()) {
            Spacer(Modifier.height(layout.dp(19)))
            Box(reveal(DETAIL_COPY_REVEAL_DELAY_MS)) {
                if (synopsis == null) DetailHeroSynopsis(description) else synopsis(description)
            }
            Spacer(Modifier.height(layout.dp(12)))
        }
        Box(reveal(DETAIL_COPY_REVEAL_DELAY_MS)) { ratings() }
        val timing = listOfNotNull(year?.takeIf(String::isNotBlank), runtime).joinToString(" · ")
        Spacer(Modifier.height(layout.dp(8)))
        if (timing.isNotEmpty()) {
            SoftShadowText(
                timing, modifier = reveal(DETAIL_COPY_REVEAL_DELAY_MS), color = Color.White.copy(alpha = 0.7f),
                style = if (fullScreenHero) detailTextStyle(16, 21) else detailTextStyle(13, 19)
            )
        }
        Spacer(Modifier.height(layout.dp(18)))
        Box(reveal(DETAIL_ACTION_REVEAL_DELAY_MS)) { actions() }
    }
}

@Composable
internal fun DetailHeroSynopsis(
    description: String,
    modifier: Modifier = Modifier,
    moreLabel: String? = null,
    focused: Boolean = false
) {
    if (moreLabel == null) {
        SoftShadowText(
            description, modifier = modifier,
            color = if (focused) Color(0xFF202023) else Color.White.copy(alpha = 0.75f),
            drawShadow = !focused,
            style = detailTextStyle(15, 20), maxLines = 4, overflow = TextOverflow.Ellipsis
        )
        return
    }
    val shortened = description.length > 180
    val synopsis = if (shortened) "${description.take(180)}..." else description
    val moreStyle = detailTextStyle(11, 24, FontWeight.Bold).toSpanStyle()
    val text = if (shortened && moreLabel != null) {
        androidx.compose.ui.text.buildAnnotatedString {
            append(synopsis)
            append("  ")
            pushStyle(moreStyle)
            append(moreLabel)
            pop()
        }
    } else androidx.compose.ui.text.AnnotatedString(synopsis)
    Text(
        text, modifier = modifier, color = Color.White.copy(alpha = 0.8f),
        style = detailTextStyle(15, 24), maxLines = 4, overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun DetailHeroCredits(
    cast: List<String>,
    directors: List<String>,
    awards: String?,
    modifier: Modifier = Modifier,
    featuredAward: FeaturedDetailAward? = null
) {
    val layout = currentBigPictureDetailLayout()
    Column(modifier.widthIn(max = layout.dp(236)), horizontalAlignment = Alignment.End) {
        if (featuredAward != null) {
            DetailAwardBadge(featuredAward)
        } else if (!awards.isNullOrBlank()) {
            Text(
                awards, modifier = Modifier.padding(bottom = layout.dp(9)),
                color = Color.White, style = detailTextStyle(15, 17, FontWeight.Bold),
                textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        if (cast.isNotEmpty()) {
            DetailCreditText(stringResource(R.string.big_picture_detail_cast), cast.take(3).joinToString(", "))
        }
        if (directors.isNotEmpty()) {
            Spacer(Modifier.height(layout.dp(5)))
            DetailCreditText(stringResource(R.string.big_picture_detail_director), directors.joinToString(", "))
        }
    }
}

@Composable
private fun DetailAwardBadge(award: FeaturedDetailAward) {
    val layout = currentBigPictureDetailLayout()
    val (ceremony, icon) = when (award.ceremony) {
        "oscar" -> R.string.big_picture_detail_oscar to R.drawable.bp_award_oscar
        "golden_globes" -> R.string.big_picture_detail_golden_globes to R.drawable.bp_award_golden_globes
        "bafta" -> R.string.big_picture_detail_bafta to R.drawable.bp_award_bafta
        "emmy" -> R.string.big_picture_detail_emmy to R.drawable.bp_award_emmy
        "cannes" -> R.string.big_picture_detail_cannes to R.drawable.bp_award_cannes
        "venice" -> R.string.big_picture_detail_venice to R.drawable.bp_award_venice
        "japan_academy" -> R.string.big_picture_detail_japan_academy to R.drawable.bp_award_japan_academy
        "mar_del_plata" -> R.string.big_picture_detail_mar_del_plata to R.drawable.bp_award_mar_del_plata
        "goya" -> R.string.big_picture_detail_goya to R.drawable.bp_award_goya
        "crunchyroll" -> R.string.big_picture_detail_crunchyroll to R.drawable.bp_award_crunchyroll
        else -> return
    }
    val label = stringResource(
        when (award.status) {
            "winner" -> R.string.big_picture_detail_award_winner
            "nominee" -> R.string.big_picture_detail_award_nominee
            else -> R.string.big_picture_detail_award_selection
        },
        listOfNotNull(stringResource(ceremony), award.awardYear).joinToString(" ")
    )
    Row(
        Modifier.padding(bottom = layout.dp(9)),
        horizontalArrangement = Arrangement.spacedBy(layout.dp(10)),
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(label, color = Color.White, style = detailTextStyle(15, 17, FontWeight.Bold), textAlign = TextAlign.End)
            val category = detailAwardCategoryLabel(award.categoryEs, award.categoryOriginal)
            if (!category.isNullOrBlank()) {
                Text(
                    category, style = detailTextStyle(12, 16, FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.End,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Image(
            painterResource(icon), contentDescription = null,
            modifier = Modifier.height(layout.dp(50)).widthIn(max = layout.dp(75)),
            contentScale = ContentScale.Fit, colorFilter = ColorFilter.tint(Color.White)
        )
    }
}

@Composable
private fun DetailCreditText(label: String, value: String) {
    val credit = androidx.compose.ui.text.buildAnnotatedString {
        pushStyle(androidx.compose.ui.text.SpanStyle(color = Color.White.copy(alpha = 0.42f)))
        append(label)
        append(" ")
        pop()
        append(value)
    }
    Text(
        credit, color = Color.White.copy(alpha = 0.8f), style = detailTextStyle(13, 19),
        textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun DetailRowTitle(title: String, modifier: Modifier = Modifier, focused: Boolean = false) {
    val layout = currentBigPictureDetailLayout()
    Text(
        title, modifier = modifier.fillMaxWidth().padding(horizontal = layout.shelfGutter),
        style = detailTextStyle(20, 22, FontWeight.Bold),
        color = contentRowTitleColor(focused)
    )
}

internal fun detailVignetteBrush(size: Size): Brush = Brush.radialGradient(
    0.44f to Color.Transparent,
    0.68f to Color.Black.copy(alpha = 0.28f),
    1f to Color.Black.copy(alpha = 0.9f),
    center = Offset(size.width / 2f, size.height / 2f),
    radius = (size.width * 0.55f).coerceAtLeast(1f)
)

internal fun DrawScope.drawDetailVignette(alpha: Float = 1f, brush: Brush = detailVignetteBrush(size)) {
    if (alpha <= 0f) return
    val radius = size.width * 0.55f
    val scaleY = size.height * 0.85f / radius
    val center = this.center
    withTransform({
        scale(scaleX = 1f, scaleY = scaleY, pivot = center)
    }) {
        drawRect(
            brush = brush,
            topLeft = Offset(0f, center.y - center.y / scaleY),
            size = androidx.compose.ui.geometry.Size(size.width, size.height / scaleY),
            alpha = alpha
        )
    }
}

private val detailYearPattern = Regex("\\b[12]\\d{3}\\b")

internal fun detailReleaseYear(release: String?): String? =
    detailYearPattern.find(release.orEmpty())?.value
