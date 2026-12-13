package com.nuvio.tv.ui.screens.home

internal fun bigPictureHeroIndexAfterStep(currentIndex: Int, itemCount: Int, step: Int): Int? {
    if (itemCount <= 1 || step == 0) return null

    val index = currentIndex.coerceIn(0, itemCount - 1)
    return if (step > 0) {
        (index + 1) % itemCount
    } else {
        (index - 1).takeIf { it >= 0 }
    }
}
