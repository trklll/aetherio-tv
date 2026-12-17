@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.ui.components.SoftShadowText
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.InterFamily
import kotlinx.coroutines.delay

@Composable
internal fun ParentalGuideOverlay(
    ageRating: String?,
    warnings: List<ParentalWarning>,
    isVisible: Boolean,
    onAnimationComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isVisible || (ageRating == null && warnings.isEmpty())) return

    val alpha = remember { Animatable(0f) }
    val onComplete by rememberUpdatedState(onAnimationComplete)
    val fade = tween<Float>(durationMillis = 1_600, easing = EaseInOutSine)

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, fade)
        delay(6_000)
        alpha.animateTo(0f, fade)
        onComplete()
    }

    val textStyle = TextStyle(fontFamily = InterFamily)
    Column(
        modifier = modifier
            .padding(start = 30.dp, top = 27.dp)
            .widthIn(max = 315.dp)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                this.alpha = alpha.value
            }
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.5.dp)
    ) {
        if (ageRating != null) {
            SoftShadowText(
                text = ageRating,
                color = Color.White,
                style = textStyle.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.5.sp,
                    lineHeight = 22.5.sp,
                    letterSpacing = (-0.45).sp
                )
            )
        }
        val warningStyle = textStyle.copy(fontSize = 9.75.sp, lineHeight = 14.14.sp)
        warnings.forEach { warning ->
            SoftShadowText(
                text = stringResource(R.string.player_content_warning_with_severity, warning.label, warning.severity),
                color = Color.White.copy(alpha = 0.78f),
                style = warningStyle
            )
        }
    }
}
