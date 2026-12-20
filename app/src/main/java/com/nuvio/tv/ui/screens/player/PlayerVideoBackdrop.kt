package com.nuvio.tv.ui.screens.player

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.size.Size
import com.nuvio.tv.data.local.InternalPlayerEngine
import com.nuvio.tv.ui.util.BlurTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.roundToInt

internal val LocalPlayerVideoBackdrop = compositionLocalOf<State<PlayerVideoBackdrop?>?> { null }
internal val PlayerContextGlassBlurRadius = 52.dp
private val contextGlassBase = Color(0xFF17191D)
private val contextGlassTint = contextGlassBase.copy(alpha = 0.58f)
private val contextGlassFallback = Color(0xF21C1E22)

internal data class PlayerVideoBackdrop(
    val image: ImageBitmap,
    val origin: IntOffset,
    val size: IntSize
)

/** One small blurred video frame shared by the bar and its popups, even across windows. */
@Composable
internal fun rememberPlayerVideoBackdrop(
    viewModel: PlayerViewModel,
    uiState: PlayerUiState,
    visible: Boolean
): State<PlayerVideoBackdrop?> {
    val controller = viewModel.controller
    val engine = uiState.internalPlayerEngine
    val playing = rememberUpdatedState(uiState.isPlaying)
    val frame = remember(engine, uiState.currentStreamUrl, visible) { mutableStateOf<PlayerVideoBackdrop?>(null) }
    val blurRadiusPx = with(LocalDensity.current) { PlayerContextGlassBlurRadius.toPx() }

    LaunchedEffect(frame, blurRadiusPx) {
        if (!visible || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return@LaunchedEffect

        val handler = Handler(Looper.getMainLooper())
        val location = IntArray(2)
        var lastSurface: SurfaceView? = null
        var lastPosition = -1L

        while (isActive) {
            val surface = if (engine == InternalPlayerEngine.MVP_PLAYER) {
                controller.mpvView as? SurfaceView
            } else {
                controller.exoPlayerView?.videoSurfaceView as? SurfaceView
            }

            val sourceSize = surface?.let {
                IntSize((it.width * it.scaleX).roundToInt(), (it.height * it.scaleY).roundToInt())
            }
            if (surface != null && surface.holder.surface.isValid &&
                sourceSize != null && sourceSize.width > 0 && sourceSize.height > 0
            ) {
                surface.getLocationOnScreen(location)
                val origin = IntOffset(location[0], location[1])
                val position = viewModel.playbackTimeline.value.currentPosition
                if (playing.value || surface !== lastSurface || position != lastPosition ||
                    frame.value?.size != sourceSize || frame.value?.origin != origin
                ) {
                    val sampleWidth = 240
                    val sampleHeight = (sampleWidth.toFloat() * sourceSize.height / sourceSize.width)
                        .roundToInt().coerceIn(1, 240)
                    val bitmap = Bitmap.createBitmap(sampleWidth, sampleHeight, Bitmap.Config.ARGB_8888)
                    if (copyPlayerFrame(surface, bitmap, handler)) {
                        val radius = (blurRadiusPx * sampleWidth / sourceSize.width).roundToInt()
                        val blurred = withContext(Dispatchers.Default) {
                            BlurTransformation(radius.coerceIn(1, 32)).transform(bitmap, Size.ORIGINAL)
                        }
                        frame.value = PlayerVideoBackdrop(blurred.asImageBitmap(), origin, sourceSize)
                        lastSurface = surface
                        lastPosition = position
                    } else {
                        frame.value = null
                    }
                }
            } else {
                frame.value = null
            }
            delay(250)
        }
    }
    return frame
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.N)
internal suspend fun copyPlayerFrame(surface: SurfaceView, bitmap: Bitmap, handler: Handler): Boolean =
    suspendCancellableCoroutine { continuation ->
        try {
            PixelCopy.request(surface, bitmap, { result ->
                continuation.resume(result == PixelCopy.SUCCESS)
            }, handler)
        } catch (_: IllegalArgumentException) {
            // The player can replace or detach its surface between frames.
            continuation.resume(false)
        }
    }

@Composable
internal fun Modifier.playerVideoGlassSurface(
    shape: Shape,
    scale: Float,
    shadowElevation: Dp,
    borderWidth: Dp,
    borderColor: Color,
    imageBackdrop: HazeState? = null,
    imageBlurRadius: Dp = PlayerContextGlassBlurRadius
): Modifier {
    val surface = this.shadow(shadowElevation * scale, shape).clip(shape)
    if (imageBackdrop != null) {
        return surface
            .hazeEffect(imageBackdrop) {
                blurRadius = imageBlurRadius
                backgroundColor = contextGlassBase
                noiseFactor = 0f
                inputScale = HazeInputScale.Fixed(0.5f)
            }
            .background(contextGlassTint)
            .border(borderWidth * scale, borderColor, shape)
    }

    val backdrop = LocalPlayerVideoBackdrop.current
    val coordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    return surface
        .onGloballyPositioned { coordinates.value = it }
        .drawWithContent {
            val frame = backdrop?.value
            val layout = coordinates.value
            val origin = layout?.takeIf { it.isAttached }?.localToScreen(Offset.Zero)
            if (frame != null && origin != null && origin.isSpecified) {
                // SurfaceView can stop short of the full overlay bounds; use the glass surface
                // color as the base instead of exposing a hard black strip outside the frame.
                drawRect(contextGlassBase)
                val frameOffset = IntOffset(
                    (frame.origin.x - origin.x).roundToInt(),
                    (frame.origin.y - origin.y).roundToInt()
                )
                drawImage(
                    image = frame.image,
                    dstOffset = frameOffset,
                    dstSize = frame.size
                )
                val uncoveredBottom = (
                    size.height.roundToInt() - (frameOffset.y + frame.size.height)
                ).coerceAtLeast(0)
                if (uncoveredBottom > 0 && frame.image.width > 0 && frame.image.height > 0) {
                    // Extend the blurred frame's last row through the uncovered letterbox area.
                    drawImage(
                        image = frame.image,
                        srcOffset = IntOffset(0, frame.image.height - 1),
                        srcSize = IntSize(frame.image.width, 1),
                        dstOffset = IntOffset(frameOffset.x, frameOffset.y + frame.size.height),
                        dstSize = IntSize(frame.size.width, uncoveredBottom)
                    )
                }
                drawRect(contextGlassTint)
            } else {
                drawRect(contextGlassFallback)
            }
            drawContent()
        }
        .border(borderWidth * scale, borderColor, shape)
}
