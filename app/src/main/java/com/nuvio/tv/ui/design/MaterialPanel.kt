package com.nuvio.tv.ui.design

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.theme.NuvioMaterialLevel
import com.nuvio.tv.ui.theme.NuvioMaterialTone
import com.nuvio.tv.ui.theme.NuvioMaterials
import com.nuvio.tv.ui.theme.NuvioQualityPolicy
import com.nuvio.tv.ui.theme.NuvioRadii

/**
 * Material surface: blurred backdrop, tint wash and optional dither.
 *
 * The backdrop is supplied by the caller because Compose cannot sample the framebuffer
 * behind a composable. Pass the artwork that sits under the panel as [backdrop].
 *
 * Degradation is resolved up front: on the Low tier, below the blur API level, or with
 * reduced transparency enabled the panel renders as an opaque surface with no blur and
 * no dither, so the layout never depends on an effect being available.
 */
@Composable
fun NuvioMaterialPanel(
    level: NuvioMaterialLevel,
    modifier: Modifier = Modifier,
    tone: NuvioMaterialTone = NuvioMaterialTone.Dark,
    shape: Shape = RoundedCornerShape(NuvioRadii.tokens.panel),
    backdrop: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val quality = LocalNuvioQuality.current
    val reducedTransparency = LocalNuvioReducedTransparency.current
    val blurSupported = NuvioQualityPolicy.supportsBlur(Build.VERSION.SDK_INT)
    val resolved = remember(level, tone, quality, blurSupported, reducedTransparency) {
        NuvioMaterials.resolve(
            level = level,
            tone = tone,
            quality = quality,
            blurSupported = blurSupported,
            reducedTransparency = reducedTransparency,
        )
    }

    Box(modifier = modifier.clip(shape)) {
        if (backdrop != null) {
            val backdropModifier = if (resolved.hasBlur) {
                Modifier
                    .matchParentSize()
                    .blur(resolved.blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
            } else {
                Modifier.matchParentSize()
            }
            Box(modifier = backdropModifier) { backdrop() }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(resolved.tint, shape),
        )
        if (resolved.dithers) {
            Box(modifier = Modifier.matchParentSize().nuvioDither())
        }
        content()
    }
}

/** 2/255 ordered noise that removes banding on large translucent surfaces. */
private object NuvioDitherNoise {
    private const val SIZE = 64

    val bitmap: ImageBitmap by lazy {
        val pixels = IntArray(SIZE * SIZE)
        var seed = 0x9E3779B9.toInt()
        for (index in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val alpha = (seed ushr 24) and 0x03
            pixels[index] = (alpha shl 24) or 0x00FFFFFF
        }
        val source = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        source.setPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        source.asImageBitmap()
    }
}

fun Modifier.nuvioDither(): Modifier = drawWithCache {
    val shader = ImageShader(
        image = NuvioDitherNoise.bitmap,
        tileModeX = TileMode.Repeated,
        tileModeY = TileMode.Repeated,
    )
    val brush = ShaderBrush(shader)
    onDrawBehind {
        drawRect(brush = brush)
    }
}