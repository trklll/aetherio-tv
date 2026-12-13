package com.nuvio.tv.core.tmdb

import com.nuvio.tv.data.remote.api.TmdbImage

private val preferredDetailBackdropSizes = listOf(3840 to 2160, 1920 to 1080, 1280 to 720)

internal fun preferredDetailBackdropPath(images: List<TmdbImage>, fallback: String?): String? {
    val available = images.filter { !it.filePath.isNullOrBlank() }
    val candidates = available.filter { it.iso6391.isNullOrBlank() }.ifEmpty { available }
    val quality = compareBy<TmdbImage> { it.voteAverage ?: 0.0 }.thenBy { it.voteCount ?: 0 }

    for ((width, height) in preferredDetailBackdropSizes) {
        val exact = candidates.filter { it.width == width && it.height == height }.maxWithOrNull(quality)
        if (exact != null) return exact.filePath
    }

    return candidates.asSequence().filter { image ->
        val width = image.width ?: 0
        val height = image.height ?: 0
        val ratio = image.aspectRatio?.takeIf { it > 0 }
            ?: if (width > 0 && height > 0) width.toDouble() / height else null
        ratio == null || !ratio.isFinite() || ratio in 1.7..1.85
    }.maxByOrNull { image ->
        val pixels = (image.width ?: 0).toLong() * (image.height ?: 0)
        pixels.coerceAtMost(3840L * 2160) / 100.0 +
            (image.voteAverage ?: 0.0) * 100 + (image.voteCount ?: 0).coerceAtMost(100)
    }?.filePath ?: fallback
}
