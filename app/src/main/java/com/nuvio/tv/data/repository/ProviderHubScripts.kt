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
import com.nuvio.tv.domain.model.PluginManifest
import com.nuvio.tv.domain.model.ScraperManifestInfo
import com.nuvio.tv.domain.model.ScraperInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
private const val MANIFEST_REFRESH_INTERVAL_MS = 60_000L
private const val MANIFEST_REQUEST_TIMEOUT_MS = 12_000L
private const val MEDIA_RESOLVE_TIMEOUT_MS = 8_000L
private const val SCRIPT_EXECUTION_TIMEOUT_MS = 25_000L
private const val SCRIPT_SEARCH_TIMEOUT_MS = 65_000L
private val SCRIPT_PATH = Regex("/scripts/[a-zA-Z0-9._-]+\\.js")
private val ANIME_FIRST = listOf("animeav1", "jkanime", "latanime-online-provider", "animeya", "anipm",
    "aq-anizone", "aq-kickassanime", "reanime", "xanime", "subsplease-provider", "basic-nyaa-seanime")

private data class ProviderScriptAttempt(
    val outcome: String,
    val codeSource: String,
    val cacheReadMs: Long,
    val hubMs: Long,
    val cacheWriteMs: Long,
    val executeMs: Long,
    val results: List<LocalScraperResult> = emptyList()
)

internal class ProviderHubScripts(
    private val api: ProviderHubApi,
    private val context: Context,
    private val tmdbService: TmdbService,
    private val pluginManager: PluginManager,
    private val scriptCache: ProviderHubScriptCache
) {
    private val lock = Mutex()
    private val permits = Semaphore(8)
    private val manifestRefreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var refreshAfter = Long.MIN_VALUE
    private var diskManifestChecked = false
    private var hasManifestSnapshot = false
    private var manifestRefreshJob: Job? = null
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
        if (scripts.isEmpty()) {
            Log.i("ProviderHubScripts", "search outcome=no-scripts type=$mediaType")
            return@coroutineScope
        }

        var usedAnimeTitleFallback = false
        val mediaStartedAt = SystemClock.elapsedRealtime()
        val media = withTimeoutOrNull(MEDIA_RESOLVE_TIMEOUT_MS) {
            tmdbService.resolveProviderMedia(videoId, mediaType) ?: if (videoId.isAnimeProviderId()) {
                lookupTitle()?.takeIf { it.isNotBlank() }?.also { usedAnimeTitleFallback = true }
                    ?.let { ProviderMedia(null, it, isAnime = true) }
            } else {
                null
            }
        }
        Log.i(
            "ProviderHubScripts",
            "media_resolve type=$mediaType kind=${mediaKind(videoId)} resolved=${media != null} " +
                "hasId=${media?.id != null} hasTitle=${!media?.title.isNullOrBlank()} " +
                "titleFallback=$usedAnimeTitleFallback elapsedMs=${SystemClock.elapsedRealtime() - mediaStartedAt}"
        )
        if (media == null) return@coroutineScope

        val isAnime = media.isAnime || videoId.isAnimeProviderId() || type.equals("anime", ignoreCase = true)
        val orderedScripts = if (isAnime) scripts.sortedBy { script ->
            ANIME_FIRST.indexOf(script.id).takeIf { it >= 0 } ?: ANIME_FIRST.size
        } else scripts

        val searchStartedAt = SystemClock.elapsedRealtime()
        val completed = withTimeoutOrNull(SCRIPT_SEARCH_TIMEOUT_MS) {
            for (script in orderedScripts) {
                launch {
                    val queuedAt = SystemClock.elapsedRealtime()
                    permits.withPermit {
                        val startedAt = SystemClock.elapsedRealtime()
                        try {
                            val attempt = withTimeoutOrNull(SCRIPT_EXECUTION_TIMEOUT_MS) {
                                val cacheReadStartedAt = SystemClock.elapsedRealtime()
                                val cachedCode = withContext(Dispatchers.IO) { scriptCache.readCode(script) }
                                val cacheReadMs = SystemClock.elapsedRealtime() - cacheReadStartedAt
                                var code = cachedCode
                                val codeSource = if (cachedCode != null) "disk" else "hub"
                                var hubMs = 0L
                                var cacheWriteMs = 0L
                                if (code == null) {
                                    val downloadStartedAt = SystemClock.elapsedRealtime()
                                    val downloadedCode = downloadCode(script.filename)
                                    code = downloadedCode
                                    hubMs = SystemClock.elapsedRealtime() - downloadStartedAt
                                    if (downloadedCode != null) {
                                        val cacheWriteStartedAt = SystemClock.elapsedRealtime()
                                        withContext(Dispatchers.IO) {
                                            scriptCache.writeCode(script, downloadedCode)
                                        }
                                        cacheWriteMs = SystemClock.elapsedRealtime() - cacheWriteStartedAt
                                    }
                                }
                                val scriptCode = code
                                if (scriptCode == null) {
                                    return@withTimeoutOrNull ProviderScriptAttempt(
                                        outcome = "code-unavailable",
                                        codeSource = codeSource,
                                        cacheReadMs = cacheReadMs,
                                        hubMs = hubMs,
                                        cacheWriteMs = cacheWriteMs,
                                        executeMs = 0L
                                    )
                                }
                                // Seanime adapters can use a title without TMDB. The other
                                // providers use the numeric ID and must not receive a fake one.
                                if (media.id == null &&
                                    !scriptCode.lineSequence().first().contains("Seanime adaptation")
                                ) {
                                    return@withTimeoutOrNull ProviderScriptAttempt(
                                        outcome = "missing-tmdb-id",
                                        codeSource = codeSource,
                                        cacheReadMs = cacheReadMs,
                                        hubMs = hubMs,
                                        cacheWriteMs = cacheWriteMs,
                                        executeMs = 0L
                                    )
                                }
                                val executeStartedAt = SystemClock.elapsedRealtime()
                                val results = pluginManager.executeProviderHubScript(
                                    scriptCode, media.id, media.title, mediaType, season, episode, script.id
                                )
                                ProviderScriptAttempt(
                                    outcome = "complete",
                                    codeSource = codeSource,
                                    cacheReadMs = cacheReadMs,
                                    hubMs = hubMs,
                                    cacheWriteMs = cacheWriteMs,
                                    executeMs = SystemClock.elapsedRealtime() - executeStartedAt,
                                    results = results
                                )
                            }
                            if (attempt == null) {
                                Log.w(
                                    "ProviderHubScripts",
                                    "provider=${script.id} outcome=timeout queueMs=${startedAt - queuedAt} " +
                                        "elapsedMs=${SystemClock.elapsedRealtime() - startedAt}"
                                )
                            } else {
                                Log.i(
                                    "ProviderHubScripts",
                                    "provider=${script.id} outcome=${attempt.outcome} code=${attempt.codeSource} " +
                                        "queueMs=${startedAt - queuedAt} cacheReadMs=${attempt.cacheReadMs} " +
                                        "hubMs=${attempt.hubMs} cacheWriteMs=${attempt.cacheWriteMs} " +
                                        "executeMs=${attempt.executeMs} streams=${attempt.results.size} " +
                                        "elapsedMs=${SystemClock.elapsedRealtime() - startedAt}"
                                )
                                if (attempt.results.isNotEmpty()) onResults(script, attempt.results)
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            Log.w(
                                "ProviderHubScripts",
                                "provider=${script.id} outcome=error type=${error.javaClass.simpleName} " +
                                    "elapsedMs=${SystemClock.elapsedRealtime() - startedAt}"
                            )
                        }
                    }
                }
            }
            true
        }
        Log.i(
            "ProviderHubScripts",
            "search outcome=${if (completed == true) "complete" else "timeout"} " +
                "type=$mediaType providers=${orderedScripts.size} " +
                "elapsedMs=${SystemClock.elapsedRealtime() - searchStartedAt}"
        )
        Unit
    }

    private suspend fun scripts(): List<ScraperManifestInfo> = lock.withLock {
        if (!diskManifestChecked) {
            val persistedScripts = withContext(Dispatchers.IO) { scriptCache.readManifest() }
            diskManifestChecked = true
            if (persistedScripts != null) {
                cachedScripts = eligibleScripts(persistedScripts)
                hasManifestSnapshot = true
                refreshAfter = SystemClock.elapsedRealtime() + MANIFEST_REFRESH_INTERVAL_MS
                Log.i("ProviderHubScripts", "manifest source=disk outcome=loaded scripts=${cachedScripts.size}")
                scheduleManifestRefreshLocked()
                return@withLock cachedScripts
            }
        }

        if (SystemClock.elapsedRealtime() < refreshAfter) return@withLock cachedScripts
        if (hasManifestSnapshot) {
            refreshAfter = SystemClock.elapsedRealtime() + MANIFEST_REFRESH_INTERVAL_MS
            Log.i("ProviderHubScripts", "manifest source=memory outcome=stale scripts=${cachedScripts.size}")
            scheduleManifestRefreshLocked()
            return@withLock cachedScripts
        }

        val startedAt = SystemClock.elapsedRealtime()
        val result = fetchManifest()
        val updatedScripts = (result as? NetworkResult.Success)?.data?.scrapers?.let(::eligibleScripts)
        if (updatedScripts != null) {
            cachedScripts = updatedScripts
            hasManifestSnapshot = true
            withContext(Dispatchers.IO) { scriptCache.writeManifest(updatedScripts) }
        }
        refreshAfter = SystemClock.elapsedRealtime() + MANIFEST_REFRESH_INTERVAL_MS
        Log.i(
            "ProviderHubScripts",
            "manifest source=hub outcome=${manifestOutcome(result)} scripts=${updatedScripts?.size ?: cachedScripts.size} " +
                "elapsedMs=${SystemClock.elapsedRealtime() - startedAt}"
        )
        cachedScripts
    }

    private fun scheduleManifestRefreshLocked() {
        if (manifestRefreshJob?.isActive == true) return
        manifestRefreshJob = manifestRefreshScope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            val result = fetchManifest()
            val updatedScripts = (result as? NetworkResult.Success)?.data?.scrapers?.let(::eligibleScripts)
            if (updatedScripts != null) {
                withContext(Dispatchers.IO) { scriptCache.writeManifest(updatedScripts) }
            }

            val scriptCount = lock.withLock {
                if (updatedScripts != null) {
                    cachedScripts = updatedScripts
                    hasManifestSnapshot = true
                }
                refreshAfter = SystemClock.elapsedRealtime() + MANIFEST_REFRESH_INTERVAL_MS
                cachedScripts.size
            }
            Log.i(
                "ProviderHubScripts",
                "manifest source=hub-refresh outcome=${manifestOutcome(result)} scripts=$scriptCount " +
                    "elapsedMs=${SystemClock.elapsedRealtime() - startedAt}"
            )
        }
    }

    private suspend fun fetchManifest() = withTimeoutOrNull(MANIFEST_REQUEST_TIMEOUT_MS) {
        safeApiCall(context) { api.getScriptManifest() }
    }

    private fun eligibleScripts(scripts: List<ScraperManifestInfo>): List<ScraperManifestInfo> =
        scripts.filter {
            it.id.isNotBlank() && it.enabled && it.domain != "sports" && SCRIPT_PATH.matches(it.filename)
        }.distinctBy { it.id }

    private fun manifestOutcome(result: NetworkResult<PluginManifest>?): String = when {
        result == null -> "timeout"
        result is NetworkResult.Success -> "success"
        else -> "error"
    }

    private fun mediaKind(videoId: String): String = when {
        videoId.isAnimeProviderId() -> "anime-id"
        videoId.startsWith("tmdb:") -> "tmdb"
        else -> "other"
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
                if (body.contentLength() > MAX_PROVIDER_HUB_SCRIPT_BYTES) return@use null
                val source = body.source()
                if (source.request(MAX_PROVIDER_HUB_SCRIPT_BYTES + 1L)) null else source.readUtf8()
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
