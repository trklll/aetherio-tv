package com.nuvio.tv.core.streams

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.util.isEpisodeStreamSelectionLocked
import com.nuvio.tv.data.local.AetherioAddonPolicy
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.AddonResource
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.ScraperInfo
import com.nuvio.tv.domain.model.Video

internal fun Addon.supportsStreamResource(type: String, videoId: String): Boolean =
    resolveStreamResourceType(type, videoId) != null

/** Resolves the stream type this addon advertises, including Nuvio's tv/series alias. */
internal fun Addon.resolveStreamResourceType(type: String, videoId: String): String? =
    resources.firstNotNullOfOrNull { resource ->
        if (resource.name != "stream" || !resource.supportsId(this, videoId)) {
            return@firstNotNullOfOrNull null
        }
        if (resource.types.isEmpty()) {
            type
        } else {
            resource.types.firstOrNull { it.matchesResourceType(type) }
                ?: resource.types.firstOrNull {
                    videoId.isAnimeProviderId() &&
                        setOf(it.canonicalResourceType(), type.canonicalResourceType()) == setOf("series", "anime")
                }
        }
    }

internal fun Addon.supportsResource(name: String, type: String, id: String): Boolean =
    resources.any { resource ->
        resource.name == name &&
            resource.supportsType(type) &&
            resource.supportsId(this, id)
    }

private fun AddonResource.supportsType(type: String): Boolean =
    types.isEmpty() || types.any { it.matchesResourceType(type) }

private fun AddonResource.supportsId(addon: Addon, id: String): Boolean {
    val prefixes = idPrefixes?.takeIf { it.isNotEmpty() }
        ?: addon.idPrefixes.takeIf { it.isNotEmpty() }
    return prefixes == null || prefixes.any { id.startsWith(it) }
}

private fun String.matchesResourceType(type: String): Boolean =
    canonicalResourceType() == type.canonicalResourceType()

private fun String.canonicalResourceType(): String = when (trim().lowercase()) {
    // "tv" is Nuvio's episodic-content alias; live TV uses the distinct "channel" type.
    "tv" -> "series"
    else -> trim().lowercase()
}

private val ANIME_PROVIDER_PREFIXES =
    setOf("animeav1", "henaojara", "tioanime", "latanime", "anilist", "mal", "kitsu", "anidb")

internal fun String.isAnimeProviderId(): Boolean =
    substringBefore(':').lowercase() in ANIME_PROVIDER_PREFIXES && ':' in this

internal fun String.supportsProviderHubScripts(): Boolean =
    canonicalResourceType() in setOf("movie", "series", "anime")

internal fun List<Addon>.hasEnabledProviderHub(): Boolean =
    any { it.enabled && it.id == AetherioAddonPolicy.PROVIDER_HUB_ID }

internal data class PlaybackAvailability(
    val addons: List<Addon> = emptyList(),
    val scrapers: List<ScraperInfo> = emptyList(),
    val isLoaded: Boolean = false,
    private val cachedMeta: (String, String) -> Meta? = { _, _ -> null },
    private val serverStreams: (String, String) -> Boolean = { _, _ -> false }
) {
    fun canStream(
        type: String,
        videoId: String,
        contentId: String = videoId,
        video: Video? = null
    ): Boolean {
        val selectedVideo = video?.takeIf { it.id == videoId }
        val cachedVideo = cachedMeta(type, contentId)?.videos?.firstOrNull { it.id == videoId }
        val episode = selectedVideo ?: cachedVideo
        if (episode?.episode != null) {
            val addonRelease = episode.released ?: cachedVideo?.released
            val tmdbRelease = episode.tmdbAirDate ?: cachedVideo?.tmdbAirDate
            if (isEpisodeStreamSelectionLocked(addonRelease) || isEpisodeStreamSelectionLocked(tmdbRelease)) return false
        }
        return selectedVideo?.streams?.isNotEmpty() == true ||
            cachedVideo?.streams?.isNotEmpty() == true ||
            addons.any { it.enabled && it.supportsStreamResource(type, videoId) } ||
            (addons.hasEnabledProviderHub() && type.supportsProviderHubScripts() &&
                (videoId.startsWith("tmdb:") || (BuildConfig.FEATURE_PLUGINS_ENABLED && videoId.isAnimeProviderId()))) ||
            scrapers.any { it.enabled && it.supportsType(type) } ||
            serverStreams(type, videoId)
    }
}
