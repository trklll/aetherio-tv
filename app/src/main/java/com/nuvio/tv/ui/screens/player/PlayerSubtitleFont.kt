package com.nuvio.tv.ui.screens.player

import android.content.Context
import android.graphics.Typeface
import android.util.AtomicFile
import androidx.core.content.res.ResourcesCompat
import com.nuvio.tv.R
import java.io.File

internal const val PLAYER_SUBTITLE_FONT_FAMILY = "Inter"

internal fun playerSubtitleTypeface(context: Context, bold: Boolean): Typeface {
    val family = ResourcesCompat.getFont(context, R.font.inter_variable) ?: Typeface.DEFAULT
    return Typeface.create(family, if (bold) Typeface.BOLD else Typeface.NORMAL)
}

/** libass takes a directory of font files instead of Android font resources. */
@Synchronized
internal fun playerSubtitleFontDirectory(context: Context): File? = runCatching {
    val directory = File(context.cacheDir, "player-subtitle-fonts")
    val font = AtomicFile(File(directory, "Inter.ttf"))
    if (!font.baseFile.isFile) {
        val output = font.startWrite()
        try {
            context.resources.openRawResource(R.font.inter_variable).use { input -> input.copyTo(output) }
            font.finishWrite(output)
        } catch (failure: Exception) {
            font.failWrite(output)
            throw failure
        }
    }
    directory
}.getOrNull()
