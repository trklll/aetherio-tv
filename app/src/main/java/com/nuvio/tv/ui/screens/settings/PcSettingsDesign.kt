@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Border
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import com.nuvio.tv.domain.model.UserProfile
import com.nuvio.tv.ui.components.ProfileAvatarCircle
import com.nuvio.tv.ui.theme.InterFamily
import com.nuvio.tv.ui.util.BlurTransformation

internal class PcSettingsStyle(width: Dp, val onHelp: (String?) -> Unit) {
    val artwork = width * 0.332f
    val rowHeight = (width * 0.035f).coerceIn(22.dp, 45.dp)
    val rowGap = (width * 0.0068f).coerceIn(4.dp, 9.dp)
    val inset = (width * 0.0156f).coerceIn(9.dp, 20.dp)
    val chevron = (width * 0.0146f).coerceIn(9.dp, 19.dp)
    val titleSize = (width.value * 0.0135f).coerceIn(11f, 14f).sp
    val valueSize = (width.value * 0.0105f).coerceIn(9f, 11f).sp
    val labelSize = (width.value * 0.0098f).coerceIn(9f, 10f).sp
}

internal val LocalPcSettingsStyle = staticCompositionLocalOf<PcSettingsStyle?> { null }

@Composable
internal fun PcSettingsBackdrop(avatarUrl: String?) {
    val base = Color(0xFF1A1A1A)
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().clipToBounds().background(base)) {
        if (!avatarUrl.isNullOrBlank()) {
            val request = remember(context, avatarUrl) {
                ImageRequest.Builder(context)
                    .data(avatarUrl)
                    .size(320)
                    .transformations(BlurTransformation(radius = 32))
                    .crossfade(true)
                    .build()
            }
            val saturation = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.3f) }) }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = 1.6f
                    scaleY = 1.6f
                },
                colorFilter = saturation,
                alpha = 0.85f,
                contentScale = ContentScale.Crop
            )
        }
        Box(Modifier.fillMaxSize().drawWithCache {
            val glow = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                radius = size.maxDimension.coerceAtLeast(1f) * 0.6f)
            val edges = Brush.verticalGradient(
                0f to base.copy(alpha = 0.3f),
                0.4f to Color.Transparent,
                0.6f to Color.Transparent,
                1f to base.copy(alpha = 0.4f)
            )
            val bottomShade = Brush.verticalGradient(0.55f to Color.Transparent, 1f to base.copy(alpha = 0.65f))
            onDrawBehind {
                drawRect(base.copy(alpha = 0.25f))
                drawRect(glow)
                drawRect(edges)
                drawRect(bottomShade)
            }
        })
    }
}

@Composable
internal fun PcSettingsIdentity(
    @DrawableRes icon: Int,
    description: String,
    modifier: Modifier = Modifier,
    profile: UserProfile? = null,
    avatarUrl: String? = null
) {
    val style = checkNotNull(LocalPcSettingsStyle.current)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (profile != null) {
            ProfileAvatarCircle(
                name = profile.name,
                colorHex = profile.avatarColorHex,
                size = style.artwork,
                avatarImageUrl = avatarUrl
            )
        } else {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(style.artwork),
                colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.88f))
            )
        }
        Text(
            text = description,
            modifier = Modifier.padding(top = 9.dp).widthIn(max = style.artwork * 0.92f),
            style = TextStyle(
                color = Color.White.copy(alpha = 0.82f),
                fontFamily = InterFamily,
                fontSize = style.valueSize,
                fontWeight = FontWeight.Medium,
                lineHeight = style.valueSize * 1.5f,
                textAlign = TextAlign.Center
            )
        )
    }
}

@Composable
internal fun PcSettingsBlock(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = checkNotNull(LocalPcSettingsStyle.current)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(style.rowGap)) {
        if (!title.isNullOrBlank()) PcSettingsLabel(title)
        content()
    }
}

@Composable
internal fun PcSettingsLabel(title: String, modifier: Modifier = Modifier) {
    val style = checkNotNull(LocalPcSettingsStyle.current)
    Text(
        text = title,
        modifier = modifier.padding(horizontal = style.inset),
        style = TextStyle(
            color = Color.White.copy(alpha = 0.76f),
            fontFamily = InterFamily,
            fontSize = style.labelSize,
            fontWeight = FontWeight.Bold
        )
    )
}

@Composable
internal fun PcPillRow(
    title: String,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    enabled: Boolean = true,
    checked: Boolean? = null,
    onFocused: () -> Unit = {},
    chevron: Boolean = true,
    showDescription: Boolean = false,
    semanticRole: Role = if (checked == null) Role.Button else Role.Switch,
    leading: (@Composable () -> Unit)? = null
) {
    val style = checkNotNull(LocalPcSettingsStyle.current)
    val dark = Color(0xFF1C1C1E)
    var focused by remember { mutableStateOf(false) }
    val foreground = if (focused) dark else Color.White
    val alpha = if (enabled) 1f else 0.45f
    Card(
        onClick = { if (enabled) onClick() },
        modifier = modifier
            .fillMaxWidth()
            .focusProperties { canFocus = enabled }
            .onFocusChanged {
                if (it.isFocused && !focused) onFocused()
                focused = it.isFocused
            }
            .semantics {
                if (!enabled) disabled()
                role = semanticRole
                if (checked != null) toggleableState = ToggleableState(checked)
            },
        colors = CardDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.10f),
            focusedContainerColor = Color.White,
            pressedContainerColor = Color.White
        ),
        shape = CardDefaults.shape(CircleShape),
        border = CardDefaults.border(border = Border.None, focusedBorder = Border.None),
        scale = CardDefaults.scale(focusedScale = 1.01f, pressedScale = 1f)
    ) {
        if (focused && !showDescription) {
            androidx.compose.runtime.SideEffect { style.onHelp(description) }
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = style.rowHeight)
                .padding(horizontal = style.inset, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TextStyle(
                        color = foreground.copy(alpha = alpha),
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = style.titleSize,
                        lineHeight = style.titleSize * 1.25f
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (showDescription && !description.isNullOrBlank()) {
                    Text(
                        text = description,
                        style = TextStyle(
                            color = foreground.copy(alpha = 0.78f),
                            fontFamily = InterFamily,
                            fontSize = style.valueSize,
                            lineHeight = style.valueSize * 1.3f
                        )
                    )
                }
            }
            if (!value.isNullOrBlank()) {
                Text(
                    text = value,
                    modifier = Modifier.widthIn(max = style.artwork * 0.5f),
                    style = TextStyle(
                        color = foreground.copy(alpha = alpha * if (focused) 0.70f else 0.78f),
                        fontFamily = InterFamily,
                        fontSize = style.valueSize,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (chevron) {
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                Canvas(Modifier.size(style.chevron, style.chevron * 1.7f)) {
                    val start = size.width * if (rtl) 0.72f else 0.28f
                    val end = size.width - start
                    val upper = Offset(start, size.height * 0.15f)
                    val tip = Offset(end, center.y)
                    val lower = Offset(start, size.height * 0.85f)
                    val tint = foreground.copy(alpha = alpha * 0.48f)
                    drawLine(tint, upper, tip, 1.5.dp.toPx(), StrokeCap.Round)
                    drawLine(tint, tip, lower, 1.5.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}
