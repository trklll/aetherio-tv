package com.nuvio.tv.ui.screens.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.data.local.InternalPlayerEngine
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun PlayerSeekPreview(
    feedback: PlayerSeekFeedback,
    visible: Boolean,
    progress: Float,
    chromeScale: Float,
    seeking: Boolean,
    buffering: Boolean,
    engine: InternalPlayerEngine,
    mediaKey: String?,
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    val previews = remember(engine, mediaKey) { LruCache<Long, ImageBitmap>(12) }
    var frame by remember(feedback.targetMs, previews) {
        mutableStateOf(previews.get(feedback.targetMs))
    }
    val reveal = remember { Animatable(0f) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    LaunchedEffect(visible) {
        reveal.animateTo(
            if (visible) 1f else 0f,
            tween(if (visible) 90 else 150, easing = LinearOutSlowInEasing)
        )
    }
    LaunchedEffect(feedback, engine, visible, seeking, buffering) {
        if (!visible || seeking || buffering || frame != null) return@LaunchedEffect
        val controller = viewModel.controller
        // Wait for the committed seek's surface, retrying only if the decoder has not supplied a frame.
        repeat(4) { attempt ->
            if (attempt != 0) withFrameNanos { }
            val position = controller.currentPlaybackPositionMs() ?: return@repeat
            if (abs(position - feedback.targetMs) > 2_500L) return@repeat
            val surface = if (engine == InternalPlayerEngine.MVP_PLAYER) {
                controller.mpvView as? SurfaceView
            } else {
                controller.exoPlayerView?.videoSurfaceView as? SurfaceView
            }
            if (surface == null || !surface.holder.surface.isValid ||
                surface.width <= 0 || surface.height <= 0
            ) return@repeat
            val width = minOf(240, surface.width)
            val height = (width.toFloat() * surface.height / surface.width).roundToInt().coerceIn(1, 180)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            if (copyPlayerFrame(surface, bitmap, mainHandler)) {
                val image = bitmap.asImageBitmap()
                previews.put(feedback.targetMs, image)
                frame = image
                return@LaunchedEffect
            }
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
                    image != null -> Image(
                        bitmap = image,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    buffering && !seeking -> LoadingIndicator(indicatorSize = 50.dp * chromeScale)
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
