package com.nuvio.tv.ui.components

import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.util.requireFreshSelectPress

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.ui.screens.ambient.AmbientDialogEffect
import com.nuvio.tv.ui.theme.InterFamily
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

internal val LocalSettingsDetailDialogs = staticCompositionLocalOf { false }

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun NuvioDialog(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    width: Dp = 520.dp,
    titleTextAlign: TextAlign = TextAlign.Start,
    suppressFirstKeyUp: Boolean = true,
    usePlatformDefaultWidth: Boolean = true,
    glassSurface: Boolean = false,
    glassHazeState: HazeState? = null,
    glassScale: Float = 1f,
    containerBrush: Brush? = null,
    containerBorderColor: Color? = null,
    containerBorderWidth: Dp = NuvioTheme.spacing.hairline,
    containerCornerRadius: Dp = NuvioTheme.radii.xl,
    contentPadding: Dp = NuvioTheme.spacing.xl,
    contentSpacing: Dp = NuvioTheme.spacing.lg,
    backgroundContent: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp.dp - NuvioTheme.spacing.xxxl).coerceAtLeast(320.dp)
    val detailSurface = LocalSettingsDetailDialogs.current
    val containerShape = RoundedCornerShape(if (detailSurface) 22.dp else containerCornerRadius)
    val backgroundModifier = when {
        glassSurface -> {
            val blur = glassHazeState?.let { state ->
                Modifier.hazeEffect(state) {
                    blurRadius = 60.dp * glassScale
                    noiseFactor = 0f
                    inputScale = HazeInputScale.Fixed(0.5f)
                }
            } ?: Modifier.background(Color(0xE6232325), containerShape)
            blur
                .background(Color.White.copy(alpha = 0.12f), containerShape)
                .background(Color.Black.copy(alpha = 0.36f), containerShape)
        }
        detailSurface && containerBrush == null -> Modifier.background(Color(0xF2191919), containerShape)
        containerBrush == null -> Modifier.background(NuvioTheme.colors.BackgroundElevated, containerShape)
        else -> Modifier.background(containerBrush, containerShape)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = usePlatformDefaultWidth)
    ) {
        AmbientDialogEffect(onDismiss)
        Box(
            modifier = Modifier
                .then(if (glassSurface) Modifier.shadow(14.dp * glassScale, containerShape) else Modifier)
                .width(width)
                .heightIn(max = maxDialogHeight)
                .clip(containerShape)
                .then(backgroundModifier)
                .border(
                    containerBorderWidth,
                    containerBorderColor ?: if (glassSurface || detailSurface) Color.White.copy(alpha = 0.16f) else NuvioTheme.colors.Border,
                    containerShape
                )
                .then(if (suppressFirstKeyUp) Modifier.requireFreshSelectPress() else Modifier)
        ) {
            backgroundContent()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(contentSpacing)
            ) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            textDirection = title.contentTextDirection(),
                            fontFamily = if (detailSurface) InterFamily else MaterialTheme.typography.titleLarge.fontFamily
                        ),
                        color = if (detailSurface) Color.White else NuvioTheme.colors.TextPrimary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = titleTextAlign,
                        maxLines = if (detailSurface) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NuvioTheme.colors.TextSecondary
                    )
                }

                content()
            }
        }
    }
}
