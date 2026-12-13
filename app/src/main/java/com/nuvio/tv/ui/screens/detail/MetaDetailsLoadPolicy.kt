package com.nuvio.tv.ui.screens.detail

/** Synthetic TMDB catalog entries carry a proxy URL, not the base URL of a Stremio addon. */
internal fun preferredAddonBaseUrlForDetail(itemId: String, addonBaseUrl: String?): String? {
    if (itemId.trim().startsWith("tmdb:", ignoreCase = true)) return null
    return addonBaseUrl?.trim()?.takeIf(String::isNotEmpty)
}
