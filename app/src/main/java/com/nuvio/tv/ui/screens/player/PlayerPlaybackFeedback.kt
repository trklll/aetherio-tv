package com.nuvio.tv.ui.screens.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import com.nuvio.tv.data.local.InternalPlayerEngine
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun PlayerPlaybackSpinner(size: Dp, modifier: Modifier = Modifier) {
    val rotation by rememberInfiniteTransition(label = "playback-buffering").animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(tween(960, easing = LinearEasing)),
        label = "playback-buffering-strokes"
    )
    Canvas(modifier.size(size)) {
        val phase = rotation.toInt() % 12
        repeat(12) { stroke ->
            val distanceFromHead = (phase - stroke + 12) % 12
            rotate(stroke * 30f) {
                drawLine(
                    color = Color.White.copy(alpha = 1f - distanceFromHead * 0.075f),
                    start = Offset(center.x, center.y - this.size.minDimension * 0.26f),
                    end = Offset(center.x, center.y - this.size.minDimension * 0.44f),
                    strokeWidth = this.size.minDimension * 0.075f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
internal fun PlayerSeekPreview(
    feedback: PlayerSeekFeedback,
    visible: Boolean,
    progress: Float,
    chromeScale: Float,
    seeking: Boolean,
    buffering: Boolean,
    engine: InternalPlayerEngine,
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    var frame by remember(feedback) { mutableStateOf<ImageBitmap?>(null) }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        reveal.animateTo(if (visible) 1f else 0f, tween(175, easing = LinearOutSlowInEasing))
    }
    LaunchedEffect(feedback, engine, visible, seeking, buffering) {
        if (!visible || seeking || buffering) return@LaunchedEffect
        // A surface only contains the frame actually decoded by the player. Show
        // the direction until the seek has landed rather than using a stale frame.
        delay(175)
        val controller = viewModel.controller
        val position = controller.currentPlaybackPositionMs() ?: return@LaunchedEffect
        if (abs(position - feedback.targetMs) > 2_500L) return@LaunchedEffect
        val surface = if (engine == InternalPlayerEngine.MVP_PLAYER) {
            controller.mpvView as? SurfaceView
        } else {
            controller.exoPlayerView?.videoSurfaceView as? SurfaceView
        }
        if (surface == null || !surface.holder.surface.isValid || surface.width == 0 || surface.height == 0) {
            return@LaunchedEffect
        }
        val height = (400f * surface.height / surface.width).roundToInt().coerceIn(1, 300)
        val bitmap = Bitmap.createBitmap(400, height, Bitmap.Config.ARGB_8888)
        if (copyPlayerFrame(surface, bitmap, Handler(Looper.getMainLooper()))) {
            frame = bitmap.asImageBitmap()
        } else {
            bitmap.recycle()
        }
    }
    if (!visible && reveal.value == 0f) return
    Layout(
        modifier = modifier,
        content = {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        alpha = reveal.value
                        translationY = (10.dp * chromeScale).toPx() * (1f - reveal.value)
                    }
                    .clip(RoundedCornerShape(12.dp * chromeScale))
                    .background(Color.Black.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center
            ) {
                val image = frame
                when {
                    buffering -> PlayerPlaybackSpinner(50.dp * chromeScale)
                    image != null -> Image(
                        bitmap = image,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    else -> Icon(
                        if (feedback.forward) Icons.Default.FastForward else Icons.Default.FastRewind,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(64.dp * chromeScale)
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val thumbnailWidth = (400.dp * chromeScale).roundToPx().coerceAtMost(width)
        val thumbnailHeight = (186.dp * chromeScale).roundToPx()
        val gap = (12.dp * chromeScale).roundToPx()
        val preview = measurables.single().measure(Constraints.fixed(thumbnailWidth, thumbnailHeight))
        val x = (width * progress.coerceIn(0f, 1f) - thumbnailWidth / 2f).roundToInt()
            .coerceIn(0, width - thumbnailWidth)
        layout(width, 0) { preview.place(x, -thumbnailHeight - gap) }
    }
}
