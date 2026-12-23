package com.nuvio.tv.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import coil3.BitmapImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.isPlaceholder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val DetailArtworkPlaceholder = Color(0xFF292C2D)

internal object DetailEntryArtwork {
    private val colors = LruCache<String, Color>(192)
    private val destinations = LruCache<Pair<String, String>, String>(192)

    fun remember(item: MetaPreview) {
        remember(item.id, item.apiType, item.backdropUrl.detailArtworkUrl() ?: item.poster)
    }

    fun remember(id: String, type: String, artwork: String?) {
        artwork.detailArtworkUrl()?.let { destinations.put(id to type, it) }
    }

    fun forTitle(id: String?, type: String?): String? {
        if (id == null || type == null) return null
        return destinations.get(id to type)
    }

    fun color(url: String?): Color? = url.detailArtworkUrl()?.let(colors::get)

    suspend fun prepare(context: Context, url: String?): Color? {
        val artwork = url.detailArtworkUrl() ?: return null
        color(artwork)?.let { return it }
        return withContext(Dispatchers.IO) {
            val result = context.imageLoader.execute(
                ImageRequest.Builder(context).data(artwork).size(64, 64).allowHardware(false).build()
            ) as? SuccessResult
            val bitmap = (result?.image as? BitmapImage)?.bitmap ?: return@withContext null
            dominantTint(bitmap)?.also { colors.put(artwork, it) }
        }
    }
}

internal fun String?.detailArtworkUrl(): String? = this?.takeUnless { it.isBlank() || it.isPlaceholder() }

@Composable
internal fun PrefetchDetailArtwork(artwork: String?, focused: Boolean) {
    val context = LocalContext.current
    LaunchedEffect(artwork, focused) {
        if (focused && artwork.detailArtworkUrl() != null) {
            delay(120)
            DetailEntryArtwork.prepare(context, artwork)
        }
    }
}

@Composable
internal fun rememberDetailArtworkTint(
    backdrop: String?,
    poster: String? = null
): State<Color> {
    val context = LocalContext.current
    var color by remember(backdrop, poster) {
        mutableStateOf(DetailEntryArtwork.color(backdrop) ?: DetailEntryArtwork.color(poster) ?: DetailArtworkPlaceholder)
    }
    LaunchedEffect(backdrop, poster) {
        color = DetailEntryArtwork.prepare(context, backdrop)
            ?: DetailEntryArtwork.prepare(context, poster)
            ?: color
    }
    return animateColorAsState(color, tween(180), label = "Detail artwork tint")
}

private fun dominantTint(bitmap: Bitmap): Color? {
    // Quantize a small sample; group similar colors and discount bright text and black bars.
    val weights = FloatArray(512)
    val reds = FloatArray(512)
    val greens = FloatArray(512)
    val blues = FloatArray(512)
    for (y in 0 until bitmap.height step maxOf(1, bitmap.height / 24)) {
        for (x in 0 until bitmap.width step maxOf(1, bitmap.width / 24)) {
            val pixel = bitmap.getPixel(x, y)
            if (android.graphics.Color.alpha(pixel) < 192) continue
            val red = pixel shr 16 and 255
            val green = pixel shr 8 and 255
            val blue = pixel and 255
            val high = maxOf(red, green, blue)
            val low = minOf(red, green, blue)
            if (high < 18) continue
            val weight = (0.45f + (high - low) / 255f) * if (low > 190) 0.35f else 1f
            val bucket = (red shr 5) * 64 + (green shr 5) * 8 + (blue shr 5)
            weights[bucket] += weight
            reds[bucket] += red * weight
            greens[bucket] += green * weight
            blues[bucket] += blue * weight
        }
    }
    val bucket = weights.indices.maxByOrNull { weights[it] } ?: return null
    val weight = weights[bucket]
    if (weight == 0f) return null
    val sampled = Color(reds[bucket] / weight / 255f, greens[bucket] / weight / 255f, blues[bucket] / weight / 255f)
    return lerp(sampled, DetailArtworkPlaceholder, 0.34f)
}
