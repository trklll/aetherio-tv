package com.nuvio.tv.data.local

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal object AetherioAddonPolicy {
    const val PROVIDER_HUB_URL = "https://aetherio-provider-hub.xoolinnbeats.workers.dev"
    const val PROVIDER_HUB_ID = "com.aetherio.hub"

    val defaultUrls: List<String> = listOf(
        PROVIDER_HUB_URL,
        "https://opensubtitles.stremio.homes/ea%7Ces%7Csp/ai-translated=true%7Cfrom=all%7Cauto-adjustment=true"
    )

    private const val MANIFEST_SUFFIX = "/manifest.json"

    private val cloudAddonUrls = defaultUrls
        .map(::canonicalizeUrl)
        .map { it.lowercase() }
        .toSet()

    // Custom URLs may contain addon configuration credentials.
    fun isCloudAddonUrl(url: String): Boolean =
        canonicalizeUrl(url).lowercase() in cloudAddonUrls

    fun isAllowedAddonUrl(url: String): Boolean {
        val value = url.trim()
        if (!value.startsWith("https://", ignoreCase = true) &&
            !value.startsWith("http://", ignoreCase = true)
        ) return false
        val parsed = value.toHttpUrlOrNull() ?: return false
        return parsed.username.isEmpty() && parsed.password.isEmpty() && parsed.fragment == null
    }

    /**
     * Drops unsupported sources while retaining the user's order. An explicitly empty list stays
     * empty; a non-empty list containing no supported source migrates to the Aetherio defaults.
     */
    fun normalizeConfiguredUrls(urls: List<String>): List<String> {
        if (urls.isEmpty()) return emptyList()

        val supported = urls
            .filter(::isAllowedAddonUrl)
            .map(::canonicalizeUrl)
            .distinct()

        return supported.ifEmpty { defaultUrls }
    }

    fun canonicalizeUrl(url: String): String {
        val trimmed = url.trim()
        val queryStart = trimmed.indexOf('?')
        val path = trimmed.substringBefore('?').trimEnd('/')
        val query = if (queryStart >= 0) trimmed.substring(queryStart) else ""
        val cleanPath = if (path.endsWith(MANIFEST_SUFFIX, ignoreCase = true)) {
            path.dropLast(MANIFEST_SUFFIX.length).trimEnd('/')
        } else {
            path
        }
        return cleanPath + query
    }
}
