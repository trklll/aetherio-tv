package com.nuvio.tv.ui.navigation

import android.content.Context
import androidx.lifecycle.ViewModel
import coil3.Image
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.crossfade
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.core.tmdb.TmdbMetadataService
import com.nuvio.tv.data.local.DetailCustomizationStore
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import com.nuvio.tv.data.mediaserver.ServerItemRef
import com.nuvio.tv.ui.components.detailArtworkUrl
import com.nuvio.tv.ui.screens.detail.DetailMetadataLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

internal data class ShelfBackdrop(val url: String, val image: Image, val isPreview: Boolean = false)

internal fun shelfBackdropRequest(context: Context, url: String): ImageRequest =
    ImageRequest.Builder(context).data(url).size(1280, 720).crossfade(false).build()

internal fun nearbyShelfIndices(index: Int, count: Int, direction: Int): List<Int> {
    val forward = if (direction < 0) -1 else 1
    return listOf(forward, -forward, 2 * forward, -2 * forward)
        .mapNotNull { wrappedShelfIndex(index, it, count) }
        .distinct()
        .filterNot { it == index }
}

@HiltViewModel
internal class ShelfBackdropPrefetch @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metadata: DetailMetadataLoader,
    private val customization: DetailCustomizationStore,
    private val tmdbSettings: TmdbSettingsDataStore,
    private val tmdb: TmdbMetadataService,
    private val profiles: ProfileManager
) : ViewModel() {
    val profileId = profiles.activeProfileId

    suspend fun loadPreview(card: HomeShelfCard): ShelfBackdrop? {
        if (profiles.activeProfile?.isKids != false) return null
        val url = card.backdrop.detailArtworkUrl() ?: card.artwork.detailArtworkUrl() ?: return null
        return decode(url, isPreview = true)
    }

    suspend fun load(card: HomeShelfCard): ShelfBackdrop? {
        // Kids titles must pass the detail screen's content gate before any art is displayed.
        if (profiles.activeProfile?.isKids != false) return null
        val key = customization.mediaKey(card.itemType, card.itemId)
        val custom = customization.observe(key).first().backdrop.detailArtworkUrl()
        val url = custom ?: defaultBackdrop(card) ?: return null
        return decode(url, isPreview = false)
    }

    private suspend fun decode(url: String, isPreview: Boolean): ShelfBackdrop? {
        val result = try {
            context.imageLoader.execute(shelfBackdropRequest(context, url)) as? SuccessResult
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        return result?.let { ShelfBackdrop(url, it.image, isPreview) }
    }

    private suspend fun defaultBackdrop(card: HomeShelfCard): String? {
        val id = card.itemId
        val type = card.itemType
        val lookupId = metadata.resolveMetaLookupId(id, type)
        val loaded = (metadata.load(id, type, card.addonBaseUrl, lookupId) as? NetworkResult.Success)?.data
            ?: return null
        val meta = loaded.meta
        val settings = tmdbSettings.settings.first()
        val enrichment = if (settings.useArtwork && !ServerItemRef.isServerId(id)) {
            val isAnime = loaded.isTmdbAnime || metadata.isAnime(id, type, meta)
            metadata.enrichmentTarget(id, type, meta, isAnime)?.let { target ->
                tmdb.fetchEnrichment(target.id, target.type, settings.language)
            }
        } else null
        return (enrichment?.detailBackdrop ?: meta.backdropUrl).detailArtworkUrl()
    }
}
