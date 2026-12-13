package com.nuvio.tv.ui.screens.detail

import java.util.Locale

private val detailAwardCategoryTranslations = mapOf(
    "best sound effects editing" to "Mejor Sonido Effects Montaje"
)

internal fun detailAwardCategoryLabel(categoryEs: String?, categoryOriginal: String?): String? {
    val candidates = listOfNotNull(categoryOriginal, categoryEs)
        .map(String::trim)
        .filter(String::isNotEmpty)

    candidates.firstNotNullOfOrNull { category ->
        detailAwardCategoryTranslations[category.lowercase(Locale.ROOT)]
    }?.let { return it }

    return categoryEs?.trim()?.takeIf(String::isNotEmpty)
        ?: categoryOriginal?.trim()?.takeIf(String::isNotEmpty)
}
