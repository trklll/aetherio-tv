package com.nuvio.tv.ui.theme

/** Effect budget tier. Controls whether blur and dithering are emitted at all. */
enum class NuvioQuality { Low, Medium, High }

object NuvioQualityPolicy {
    /** API level where RenderEffect-backed blur becomes available. */
    const val BLUR_MIN_SDK = 31

    fun supportsBlur(sdkInt: Int): Boolean = sdkInt >= BLUR_MIN_SDK

    /**
     * Default tier for a device.
     *
     * Low is chosen for low-RAM devices and for anything below the blur API level, so
     * materials degrade to tinted surfaces instead of silently doing nothing.
     */
    fun resolveDefault(isLowRamDevice: Boolean, sdkInt: Int): NuvioQuality = when {
        isLowRamDevice -> NuvioQuality.Low
        !supportsBlur(sdkInt) -> NuvioQuality.Low
        sdkInt >= 33 -> NuvioQuality.High
        else -> NuvioQuality.Medium
    }
}