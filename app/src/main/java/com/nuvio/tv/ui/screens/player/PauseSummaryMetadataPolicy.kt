package com.nuvio.tv.ui.screens.player

internal fun formatPauseDurationMinutes(minutes: Int?): String? {
    val totalMinutes = minutes?.takeIf { it > 0 } ?: return null
    val hours = totalMinutes / 60
    val remainingMinutes = totalMinutes % 60
    return if (hours > 0) {
        "$hours h $remainingMinutes m"
    } else {
        "$totalMinutes min"
    }
}
