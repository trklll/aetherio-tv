package com.nuvio.tv.ui.screens.home

internal fun resolveHomeFocusKeyAfterSidebarTransition(
    sidebarWasExpanded: Boolean,
    sidebarExpanded: Boolean,
    focusedKey: String?,
    currentRestoreKey: String?
): String? = if (sidebarWasExpanded && !sidebarExpanded) {
    focusedKey ?: currentRestoreKey
} else {
    currentRestoreKey
}
