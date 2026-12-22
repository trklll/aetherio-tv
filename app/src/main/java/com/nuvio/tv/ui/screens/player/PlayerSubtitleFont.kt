package com.nuvio.tv.ui.screens.player

import android.graphics.Typeface

internal fun playerSubtitleTypeface(bold: Boolean): Typeface =
    Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
