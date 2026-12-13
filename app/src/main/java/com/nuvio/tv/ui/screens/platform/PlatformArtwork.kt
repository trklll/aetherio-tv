package com.nuvio.tv.ui.screens.platform

import com.nuvio.tv.R
import com.nuvio.tv.domain.model.StreamingPlatform

internal val StreamingPlatform.railArt: String
    get() = "file:///android_asset/streaming-platforms/$id-rail.webp"

internal val StreamingPlatform.cardArt: String
    get() {
        val extension = when (this) {
            StreamingPlatform.APPLE_TV_PLUS, StreamingPlatform.DISNEY_PLUS -> "jpg"
            else -> "png"
        }
        return "file:///android_asset/streaming-platforms/$id-card.$extension"
    }

internal val StreamingPlatform.titleArt: String
    get() {
        val extension = when (this) {
            StreamingPlatform.HBO_MAX, StreamingPlatform.DISNEY_PLUS -> "svg"
            else -> "png"
        }
        return "file:///android_asset/streaming-platforms/$id-title.$extension"
    }

internal val StreamingPlatform.introResource: Int
    get() = when (this) {
        StreamingPlatform.NETFLIX -> R.raw.platform_netflix_intro
        StreamingPlatform.HBO_MAX -> R.raw.platform_hbo_max_intro
        StreamingPlatform.CRUNCHYROLL -> R.raw.platform_crunchyroll_intro
        StreamingPlatform.PRIME_VIDEO -> R.raw.platform_prime_video_intro
        StreamingPlatform.APPLE_TV_PLUS -> R.raw.platform_apple_tv_plus_intro
        StreamingPlatform.MUBI -> R.raw.platform_mubi_intro
        StreamingPlatform.DISNEY_PLUS -> R.raw.platform_disney_plus_intro
    }

internal val StreamingPlatform.descriptionResource: Int
    get() = when (this) {
        StreamingPlatform.NETFLIX -> R.string.platform_netflix_description
        StreamingPlatform.HBO_MAX -> R.string.platform_hbo_max_description
        StreamingPlatform.CRUNCHYROLL -> R.string.platform_crunchyroll_description
        StreamingPlatform.PRIME_VIDEO -> R.string.platform_prime_video_description
        StreamingPlatform.APPLE_TV_PLUS -> R.string.platform_apple_tv_plus_description
        StreamingPlatform.MUBI -> R.string.platform_mubi_description
        StreamingPlatform.DISNEY_PLUS -> R.string.platform_disney_plus_description
    }
