package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.isPlaceholder

internal fun resolveBigPictureCardArtwork(
    episodeThumbnail: String?,
    backdrop: String?,
    poster: String?,
    preferBackdrop: Boolean
): String? {
    episodeThumbnail?.takeUnless { it.isBlank() || it.isPlaceholder() }?.let { return it }
    if (preferBackdrop) {
        backdrop?.takeUnless { it.isBlank() || it.isPlaceholder() }?.let { return it }
    }
    return poster?.takeUnless { it.isBlank() || it.isPlaceholder() }
}
