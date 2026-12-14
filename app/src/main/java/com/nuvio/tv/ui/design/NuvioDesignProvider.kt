package com.nuvio.tv.ui.design

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.nuvio.tv.ui.theme.NuvioDesignGrid
import com.nuvio.tv.ui.theme.NuvioQuality
import com.nuvio.tv.ui.theme.NuvioQualityPolicy
import com.nuvio.tv.ui.theme.rememberNuvioDesignGrid

/**
 * Design-system environment.
 *
 * These locals are additive: existing screens keep working without them and only
 * components that opt in read the new values.
 */
val LocalNuvioGrid = staticCompositionLocalOf { NuvioDesignGrid.Default }

val LocalNuvioQuality = staticCompositionLocalOf { NuvioQuality.Medium }

val LocalNuvioMotionEnabled = staticCompositionLocalOf { true }

val LocalNuvioReducedTransparency = staticCompositionLocalOf { false }

@Composable
fun rememberNuvioQuality(): NuvioQuality {
    val context = LocalContext.current
    return remember(context) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        NuvioQualityPolicy.resolveDefault(
            isLowRamDevice = activityManager?.isLowRamDevice == true,
            sdkInt = Build.VERSION.SDK_INT,
        )
    }
}

@Composable
fun NuvioDesignProvider(
    grid: NuvioDesignGrid = rememberNuvioDesignGrid(),
    quality: NuvioQuality = rememberNuvioQuality(),
    motionEnabled: Boolean = true,
    reducedTransparency: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalNuvioGrid provides grid,
        LocalNuvioQuality provides quality,
        LocalNuvioMotionEnabled provides motionEnabled,
        LocalNuvioReducedTransparency provides reducedTransparency,
        content = content,
    )
}