package com.nuvio.tv.ui.screens.detail

import android.content.Context
import com.nuvio.tv.R
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.streams.isAnimeProviderId
import com.nuvio.tv.core.tmdb.TmdbMetadataService
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.core.tmdb.normalizeSearchTitle
import com.nuvio.tv.core.tmdb.tmdbContentTypeFromApiType
import com.nuvio.tv.core.util.withAppLocale
import com.nuvio.tv.data.local.LayoutPreferenceDataStore
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.repository.MetaRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal data class LoadedDetailMeta(val meta: Meta, val isTmdbAnime: Boolean = false)
internal data class DetailEnrichmentTarget(val id: String, val type: ContentType)

/** Shared title and artwork lookup for the focused detail and carousel prefetch. */
class DetailMetadataLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metaRepository: MetaRepository,
    private val tmdbService: TmdbService,
    private val tmdbMetadataService: TmdbMetadataService,
    private val tmdbSettingsDataStore: TmdbSettingsDataStore,
    private val layoutPreferenceDataStore: LayoutPreferenceDataStore
) {
    internal suspend fun load(
        itemId: String,
        itemType: String,
        addonBaseUrl: String?,
        lookupId: String
    ): NetworkResult<LoadedDetailMeta> {
        if (itemId.startsWith("tmdb:", ignoreCase = true)) {
            loadTmdbMeta(itemId, itemType, lookupId)?.let { return NetworkResult.Success(it) }
        }
        val preferred = preferredAddonBaseUrlForDetail(itemId, addonBaseUrl)
        suspend fun fromSource(): Meta? = preferred?.let { baseUrl ->
            val result = metaRepository.getMeta(baseUrl, itemType, lookupId).first { it !is NetworkResult.Loading }
            (result as? NetworkResult.Success)?.data
        }
        val preferExternal = layoutPreferenceDataStore.preferExternalMetaAddonDetail.first()
        if (!preferExternal) fromSource()?.let { return NetworkResult.Success(LoadedDetailMeta(it)) }

        val external = metaRepository.getMetaFromAllAddons(type = itemType, id = lookupId)
            .first { it !is NetworkResult.Loading }
        if (external is NetworkResult.Success) return NetworkResult.Success(LoadedDetailMeta(external.data))
        if (preferExternal) fromSource()?.let { return NetworkResult.Success(LoadedDetailMeta(it)) }

        val fallback = loadTmdbMeta(itemId, itemType, lookupId)
        return if (fallback != null) NetworkResult.Success(fallback)
        else NetworkResult.Error((external as? NetworkResult.Error)?.message ?: "Failed to load metadata")
    }

    internal suspend fun enrichmentTarget(
        itemId: String,
        itemType: String,
        meta: Meta,
        isAnime: Boolean
    ): DetailEnrichmentTarget? {
        val type = resolveTmdbContentType(itemType, meta) ?: return null
        val apiType = type.toApiString()
        val id = tmdbService.ensureTmdbId(meta.id, apiType, fallbackImdbId = meta.imdbId)
            ?: tmdbService.ensureTmdbId(itemId, itemType, fallbackImdbId = meta.imdbId)
            ?: if (isAnime) {
                withTimeoutOrNull(4_000L) { tmdbService.matchAnimeTitle(meta.name, apiType, meta.releaseInfo) }
            } else null
        return id?.let { DetailEnrichmentTarget(it, type) }
    }

    private suspend fun loadTmdbMeta(itemId: String, itemType: String, metaLookupId: String): LoadedDetailMeta? {
        val metaType = tmdbContentTypeFromApiType(itemType) ?: return null
        val tmdbId = tmdbService.ensureTmdbId(itemId, metaType.toApiString()) ?: return null
        val isSeries = metaType == ContentType.SERIES
        val settings = tmdbSettingsDataStore.settings.first()
        val enrichment = tmdbMetadataService.fetchEnrichment(
            tmdbId = tmdbId,
            contentType = metaType,
            language = settings.language
        ) ?: return null
        val title = enrichment.localizedTitle ?: enrichment.originalTitle ?: return null
        val fallbackMetaId = metaLookupId.trim().ifBlank { itemId }
        val videos = if (isSeries) {
            buildTmdbFallbackVideos(
                contentId = fallbackMetaId,
                seasonEpisodeCounts = enrichment.seasonEpisodeCounts,
                episodeEnrichment = emptyMap(),
                episodeLabel = context.withAppLocale().getString(R.string.episodes_episode)
            )
        } else {
            emptyList()
        }
        val meta = Meta(
            id = fallbackMetaId,
            type = metaType,
            rawType = if (isSeries) "series" else itemType,
            name = title,
            poster = enrichment.poster,
            posterShape = PosterShape.POSTER,
            background = enrichment.detailBackdrop,
            logo = enrichment.logo,
            description = enrichment.description,
            releaseInfo = enrichment.releaseInfo,
            status = enrichment.status,
            imdbRating = enrichment.rating?.toFloat(),
            genres = enrichment.genres,
            runtime = enrichment.runtimeMinutes?.toString(),
            director = enrichment.director,
            writer = enrichment.writer,
            cast = enrichment.castMembers.map { it.name },
            castMembers = enrichment.castMembers,
            videos = videos,
            productionCompanies = enrichment.productionCompanies,
            networks = enrichment.networks,
            ageRating = enrichment.ageRating,
            country = enrichment.countries?.joinToString(", "),
            awards = null,
            language = enrichment.language,
            links = emptyList(),
            imdbId = fallbackMetaId.takeIf { it.startsWith("tt", ignoreCase = true) },
            // Honor the "Disable Trailers in TMDB Enrichment" toggle even on
            // this synthetic fallback meta (issue #1647). The main enrichment
            // merge at the bottom of applyMetaWithEnrichment already gates on
            // settings.useTrailers; without the same gate here, the fallback
            // path would smuggle TMDB trailers in unconditionally.
            trailers = if (settings.useTrailers) enrichment.trailers else emptyList()
        )
        return LoadedDetailMeta(meta, enrichment.isAnime)
    }

    internal suspend fun resolveMetaLookupId(itemId: String, itemType: String): String {
        val raw = itemId.trim()
        if (!raw.startsWith("tmdb:", ignoreCase = true)) return raw

        val tmdbNumericId = raw
            .substringAfter(':', missingDelimiterValue = "")
            .substringBefore(':')
            .toIntOrNull()
            ?: return raw

        // Use a short timeout so a blocked TMDB API doesn't stall the detail screen.
        return withTimeoutOrNull(5_000L) {
            tmdbService.tmdbToImdb(tmdbNumericId, itemType)
        }
            ?.takeIf { it.isNotBlank() }
            ?: raw
    }

    internal fun isAnime(itemId: String, itemType: String, meta: Meta): Boolean =
        itemId.isAnimeProviderId() || meta.id.isAnimeProviderId() ||
            itemType.equals("anime", ignoreCase = true) || meta.apiType.equals("anime", ignoreCase = true) ||
            meta.genres.any { it.equals("anime", ignoreCase = true) } ||
            (meta.language.equals("ja", ignoreCase = true) &&
                meta.genres.any { normalizeSearchTitle(it) in setOf("animation", "animacion") })

    internal fun resolveTmdbContentType(itemType: String, meta: Meta): ContentType? {
        val fromRoute = tmdbContentTypeFromApiType(itemType)
        if (fromRoute != null) return fromRoute

        val fromMetaApi = tmdbContentTypeFromApiType(meta.apiType)
        if (fromMetaApi != null) return fromMetaApi
        if (itemType.equals("anime", ignoreCase = true) || meta.apiType.equals("anime", ignoreCase = true)) {
            return ContentType.SERIES
        }

        return when (meta.type) {
            ContentType.SERIES, ContentType.TV -> ContentType.SERIES
            ContentType.MOVIE -> ContentType.MOVIE
            else -> null
        }
    }

}
