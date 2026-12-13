package com.nuvio.tv.ui.screens.stream

import com.nuvio.tv.core.player.AnimeSourceOrder
import com.nuvio.tv.domain.model.Stream

internal fun groupStreamsByProvider(
    streams: List<Stream>,
    prioritizeAnimeSources: Boolean = false
): List<Stream> =
    streams.groupBy { it.addonName }.values.flatMap { addonStreams ->
        val addonSourceName = addonStreams.firstOrNull()?.addonName.orEmpty()
        val groupedSources = addonStreams.groupBy { it.pluginSourceName?.takeIf(String::isNotBlank) ?: it.addonName }
        val orderedSources = if (prioritizeAnimeSources) {
            groupedSources.entries.sortedWith(
                compareBy<Map.Entry<String, List<Stream>>> {
                    minOf(AnimeSourceOrder.sourcePriority(it.key), AnimeSourceOrder.sourcePriority(addonSourceName))
                }
                    .thenBy { it.key.lowercase() }
            )
        } else {
            groupedSources.entries.sortedBy { it.key.lowercase() }
        }
        orderedSources.flatMap { it.value }
    }

internal fun streamProviderHeader(stream: Stream, previous: Stream? = null): String? =
    stream.pluginSourceName?.takeIf {
        it.isNotBlank() && it != stream.addonName &&
            (previous?.addonName != stream.addonName || previous.pluginSourceName != it)
    }
