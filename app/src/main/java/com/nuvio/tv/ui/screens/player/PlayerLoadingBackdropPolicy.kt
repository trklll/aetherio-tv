package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.isPlaceholder

internal fun resolvePlayerLoadingBackdropUrl(
    episodeThumbnailUrl: String?,
    backdropUrl: String?
): String? = episodeThumbnailUrl?.takeUnless { it.isBlank() || it.isPlaceholder() }
    ?: backdropUrl?.takeUnless { it.isBlank() || it.isPlaceholder() }
