package com.nuvio.tv.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.drawscope.rotate
import com.nuvio.tv.ui.theme.NuvioTheme

private val AppleSpinnerPetalOpacities = floatArrayOf(1f, 0.88f, 0.76f, 0.63f, 0.5f, 0.4f, 0.31f, 0.22f)

@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    indicatorSize: Dp = NuvioTheme.spacing.xxxl
) {
    val phase = rememberInfiniteTransition(label = "apple_spinner").animateFloat(
        initialValue = 0f,
        targetValue = AppleSpinnerPetalOpacities.size.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing)
        ),
        label = "apple_spinner_phase"
    )
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Spacer(
            modifier = Modifier
                .size(indicatorSize)
                .drawWithCache {
                    val spinnerSize = size.minDimension
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val petalWidth = spinnerSize * 0.10345f
                    val petalHeight = spinnerSize * 0.3f
                    val petalRadius = spinnerSize * 0.30862f
                    val petalTopLeft = Offset(
                        center.x - petalWidth / 2f,
                        center.y - petalRadius - petalHeight / 2f
                    )
                    val petalSize = Size(petalWidth, petalHeight)
                    val petalCornerRadius = CornerRadius(petalWidth / 2f, petalWidth / 2f)

                    onDrawBehind {
                        val spinnerColor = color.takeUnless { it == Color.Unspecified } ?: Color.White
                        val petals = AppleSpinnerPetalOpacities.size
                        val head = phase.value.toInt() % petals
                        repeat(petals) { index ->
                            val opacity = AppleSpinnerPetalOpacities[(head - index + petals) % petals]
                            rotate(degrees = index * 360f / petals, pivot = center) {
                                drawRoundRect(
                                    color = spinnerColor.copy(alpha = opacity),
                                    topLeft = petalTopLeft,
                                    size = petalSize,
                                    cornerRadius = petalCornerRadius
                                )
                            }
                        }
                    }
                }
        )
    }
}
