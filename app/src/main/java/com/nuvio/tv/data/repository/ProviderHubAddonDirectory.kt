package com.nuvio.tv.data.repository

import android.content.Context
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.network.safeApiCall
import com.nuvio.tv.data.local.AetherioAddonPolicy
import com.nuvio.tv.data.mapper.toDomain
import com.nuvio.tv.data.remote.api.ProviderHubApi
import com.nuvio.tv.data.remote.dto.ProviderHubAddonEntryDto
import com.nuvio.tv.domain.model.Addon
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import javax.inject.Inject
import javax.inject.Singleton

private const val REFRESH_INTERVAL_MS = 60_000L
private const val DIRECTORY_TIMEOUT_MS = 12_000L
private const val AETHERIO_API_BASE_URL = "https://trkll.aetherio.workers.dev"
private const val MANIFEST_SUFFIX = "/manifest.json"
private const val CNCVERSE_VOD_PREFIX = "com.cncverse.stremiobridge."
private const val CNCVERSE_TV_ID = "com.cncverse.stremiobridge.p1hym8x62am7m"

internal fun isCncVerseVod(id: String): Boolean =
    id.startsWith(CNCVERSE_VOD_PREFIX) && id != CNCVERSE_TV_ID

/** The Hub's managed children participate in playback without becoming user-installed addons. */
@Singleton
class ProviderHubAddonDirectory @Inject constructor(
    private val api: ProviderHubApi,
    @ApplicationContext private val context: Context
) {
    private val lock = Mutex()
    private var refreshAfter = Long.MIN_VALUE
    private var cachedAddons = emptyList<Addon>()

    suspend fun addons(): List<Addon> = lock.withLock {
        if (SystemClock.elapsedRealtime() < refreshAfter) return@withLock cachedAddons

        val result = withTimeoutOrNull(DIRECTORY_TIMEOUT_MS) {
            safeApiCall(context) { api.getAddonDirectory() }
        }
        if (result is NetworkResult.Success) {
            val entries = result.data.addons
            val resolved = entries.map { it.toManagedAddon() }
            if (resolved.none { it == null } && entries.distinctBy { it.id }.size == entries.size) {
                cachedAddons = entries.zip(resolved.filterNotNull())
                    .filter { (entry, _) ->
                        entry.enabledByDefault && entry.domain != "sports" && entry.id != CNCVERSE_TV_ID
                    }
                    .map { (_, addon) -> addon }
            }
        }
        refreshAfter = SystemClock.elapsedRealtime() + REFRESH_INTERVAL_MS
        cachedAddons
    }
}

private fun ProviderHubAddonEntryDto.toManagedAddon(): Addon? {
    if (id.isBlank() || id == AetherioAddonPolicy.PROVIDER_HUB_ID || name.isBlank()) return null
    val absolute = if (manifestUrl.startsWith("/") && !manifestUrl.startsWith("//")) {
        AETHERIO_API_BASE_URL + manifestUrl
    } else {
        manifestUrl
    }
    val manifest = absolute.toHttpUrlOrNull()?.takeIf {
        it.isHttps && it.username.isEmpty() && it.password.isEmpty() &&
            it.encodedPath.endsWith(MANIFEST_SUFFIX)
    } ?: return null
    val baseUrl = manifest.newBuilder()
        .encodedPath(manifest.encodedPath.removeSuffix(MANIFEST_SUFFIX).ifEmpty { "/" })
        .fragment(null)
        .build()
    val resolvedLogo = logo?.let { AetherioAddonPolicy.PROVIDER_HUB_URL.toHttpUrlOrNull()?.resolve(it) }
        ?.takeIf { it.isHttps }
        ?.toString()
    return manifestFallback.toDomain(baseUrl.toString()).copy(
        id = id,
        name = name,
        displayName = name,
        logo = resolvedLogo ?: manifestFallback.logo,
        catalogs = emptyList(),
        managedByProviderHub = true
    )
}
