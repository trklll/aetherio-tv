package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.isPlaceholder

private const val BIG_PICTURE_HERO_LIMIT = 7

/** Big Picture always has a Hero when there's artwork in the active profile's catalogs. */
internal fun HomeUiState.bigPictureHeroItems(): List<MetaPreview> {
    val featured = heroItems.filter { it.hasBigPictureHeroArt() }
    if (featured.isNotEmpty()) return featured

    return catalogRows.asSequence()
        .flatMap { it.items.asSequence() }
        .filter { it.hasBigPictureHeroArt() }
        .distinctBy { it.apiType to it.id }
        .take(BIG_PICTURE_HERO_LIMIT)
        .toList()
}

private fun MetaPreview.hasBigPictureHeroArt(): Boolean =
    name.isNotBlank() && bigPictureHeroArtwork() != null

internal fun MetaPreview.bigPictureHeroArtwork(): String? =
    listOf(background, landscapePoster, poster).firstOrNull {
        !it.isNullOrBlank() && !it.isPlaceholder()
    }

internal fun bigPictureHeroIndexAfterStep(currentIndex: Int, itemCount: Int, step: Int): Int? {
    if (itemCount <= 1 || step == 0) return null

    val index = currentIndex.coerceIn(0, itemCount - 1)
    return if (step > 0) {
        (index + 1) % itemCount
    } else {
        (index - 1).takeIf { it >= 0 }
    }
}
