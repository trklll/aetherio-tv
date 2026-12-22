package com.nuvio.tv.core.profile

import com.nuvio.tv.core.tmdb.TmdbMetadataService
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import com.nuvio.tv.domain.model.MetaPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.ConcurrentHashMap

@Singleton
class KidsContentGate @Inject constructor(
    private val tmdbService: TmdbService,
    private val tmdbMetadataService: TmdbMetadataService,
    private val tmdbSettingsDataStore: TmdbSettingsDataStore
) {
    private data class CacheEntry(val allowed: Boolean, val expiresAtMs: Long)

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    suspend fun isAllowed(
        contentId: String,
        contentType: String,
        imdbId: String? = null,
        language: String? = null
    ): Boolean {
        if (contentId.isBlank()) return false
        val ratingLanguage = language ?: tmdbSettingsDataStore.settings.first().language
        val region = KidsContentRatingPolicy.regionForLanguage(ratingLanguage) ?: return false
        val tmdbType = tmdbType(contentType) ?: return false
        if (KidsContentRatingPolicy.highestPermittedCertification(region, movie = tmdbType == "movie") == null) return false
        val tmdbId = tmdbIdFrom(contentId) ?: try {
            tmdbService.ensureTmdbId(contentId, tmdbType, fallbackImdbId = imdbId)?.toIntOrNull()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: return false
        if (tmdbId <= 0) return false

        val key = "$region:$tmdbType:$tmdbId"
        val now = System.currentTimeMillis()
        cache[key]?.takeIf { it.expiresAtMs > now }?.let { return it.allowed }

        val allowed = try {
            val ratings = tmdbMetadataService.fetchLocalAgeRatings(tmdbId, tmdbType, region)
            ratings.isNotEmpty() && ratings.all { KidsContentRatingPolicy.allows(region, it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        cache[key] = CacheEntry(allowed, now + if (allowed) ALLOWED_CACHE_TTL_MS else UNKNOWN_CACHE_TTL_MS)
        return allowed
    }

    suspend fun filterPreviews(
        items: List<MetaPreview>,
        language: String? = null,
        concurrency: Int = DEFAULT_FILTER_CONCURRENCY
    ): List<MetaPreview> = coroutineScope {
        val semaphore = Semaphore(concurrency.coerceAtLeast(1))
        items.map { item ->
            async {
                semaphore.withPermit {
                    item.takeIf { isAllowed(it.id, it.apiType, it.imdbId, language) }
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun tmdbIdFrom(id: String): Int? {
        val normalized = id.trim()
        if (!normalized.startsWith("tmdb:", ignoreCase = true)) return null
        return normalized.substringAfter(':').substringBefore(':').toIntOrNull()
    }

    private fun tmdbType(type: String): String? = when (type.trim().lowercase()) {
        "movie", "film" -> "movie"
        "series", "tv", "show", "anime" -> "tv"
        else -> null
    }

    private companion object {
        const val DEFAULT_FILTER_CONCURRENCY = 4
        const val ALLOWED_CACHE_TTL_MS = 24L * 60 * 60 * 1000
        const val UNKNOWN_CACHE_TTL_MS = 30L * 60 * 1000
    }
}
