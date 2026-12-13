package com.nuvio.tv.data.repository

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.network.safeApiCall
import com.nuvio.tv.core.plugin.PluginManager
import com.nuvio.tv.core.streams.isAnimeProviderId
import com.nuvio.tv.core.tmdb.ProviderMedia
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.data.local.AetherioAddonPolicy
import com.nuvio.tv.data.remote.api.ProviderHubApi
import com.nuvio.tv.domain.model.LocalScraperResult
import com.nuvio.tv.domain.model.ScraperManifestInfo
import com.nuvio.tv.domain.model.ScraperInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl

private const val HUB_URL = AetherioAddonPolicy.PROVIDER_HUB_URL
private const val MAX_SCRIPT_BYTES = 5 * 1024 * 1024L
private val SCRIPT_PATH = Regex("/scripts/[a-zA-Z0-9._-]+\\.js")
private val ANIME_FIRST = listOf("animeav1", "jkanime", "latanime-online-provider", "animeya", "anipm",
    "aq-anizone", "aq-kickassanime", "reanime", "xanime", "subsplease-provider", "basic-nyaa-seanime")

internal class ProviderHubScripts(
    private val api: ProviderHubApi,
    private val context: Context,
    private val tmdbService: TmdbService,
    private val pluginManager: PluginManager
) {
    private val lock = Mutex()
    private val permits = Semaphore(8)
    private var refreshAfter = Long.MIN_VALUE
    private var cachedScripts = emptyList<ScraperManifestInfo>()

    suspend fun search(
        type: String,
        videoId: String,
        season: Int?,
        episode: Int?,
        lookupTitle: suspend () -> String?,
        onResults: suspend (ScraperManifestInfo, List<LocalScraperResult>) -> Unit
    ) = coroutineScope {
        val mediaType = when (type.lowercase()) {
            "movie" -> "movie"
            "series", "tv", "anime" -> "tv"
            else -> return@coroutineScope
        }
        val scripts = scripts().filter { mediaType in it.supportedTypes }
        if (scripts.isEmpty()) return@coroutineScope
        val media = withTimeoutOrNull(8_000L) {
            tmdbService.resolveProviderMedia(videoId, mediaType) ?: if (videoId.isAnimeProviderId()) {
                lookupTitle()?.takeIf { it.isNotBlank() }?.let { ProviderMedia(null, it, isAnime = true) }
            } else {
                null
            }
        } ?: return@coroutineScope

        val isAnime = media.isAnime || videoId.isAnimeProviderId() || type.equals("anime", ignoreCase = true)
        val orderedScripts = if (isAnime) scripts.sortedBy { script ->
            ANIME_FIRST.indexOf(script.id).takeIf { it >= 0 } ?: ANIME_FIRST.size
        } else scripts

        withTimeoutOrNull(65_000L) {
            for (script in orderedScripts) {
                launch {
                    permits.withPermit {
                        try {
                            val results = withTimeoutOrNull(25_000L) {
                                val code = downloadCode(script.filename) ?: return@withTimeoutOrNull emptyList()
                                // Seanime adapters can use a title without TMDB. The other
                                // providers use the numeric ID and must not receive a fake one.
                                if (media.id == null && !code.lineSequence().first().contains("Seanime adaptation")) {
                                    return@withTimeoutOrNull emptyList()
                                }
                                pluginManager.executeProviderHubScript(
                                    code, media.id, media.title, mediaType, season, episode, script.id
                                )
                            }.orEmpty()
                            if (results.isNotEmpty()) onResults(script, results)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            Log.w("ProviderHubScripts", "Provider ${script.id} failed: ${error.javaClass.simpleName}")
                        }
                    }
                }
            }
        }
        Unit
    }

    private suspend fun scripts(): List<ScraperManifestInfo> = lock.withLock {
        if (SystemClock.elapsedRealtime() < refreshAfter) return@withLock cachedScripts
        val result = withTimeoutOrNull(12_000L) {
            safeApiCall(context) { api.getScriptManifest() }
        }
        if (result is NetworkResult.Success) {
            cachedScripts = result.data.scrapers.filter {
                it.enabled && it.domain != "sports" && SCRIPT_PATH.matches(it.filename)
            }.distinctBy { it.id }
        }
        refreshAfter = SystemClock.elapsedRealtime() + 60_000L
        cachedScripts
    }

    private suspend fun downloadCode(path: String): String? {
        val url = "$HUB_URL$path".toHttpUrl()
        val response = api.getScriptCode(url.toString())
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            return null
        }
        return withContext(Dispatchers.IO) {
            response.body()?.use { body ->
                if (response.raw().request.url != url) return@use null
                if (body.contentLength() > MAX_SCRIPT_BYTES) return@use null
                val source = body.source()
                if (source.request(MAX_SCRIPT_BYTES + 1)) null else source.readUtf8()
            }
        }
    }
}

internal fun ScraperManifestInfo.toHubScraper(): ScraperInfo = ScraperInfo(
    id = "${AetherioAddonPolicy.PROVIDER_HUB_ID}:$id",
    name = name,
    description = description.orEmpty(),
    version = version,
    filename = filename,
    supportedTypes = supportedTypes,
    enabled = enabled,
    manifestEnabled = enabled,
    logo = logo,
    contentLanguage = contentLanguage.orEmpty(),
    repositoryId = AetherioAddonPolicy.PROVIDER_HUB_ID,
    formats = formats
)
