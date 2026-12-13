package com.nuvio.tv.data.local

/** The only addon manifests supported by the Aetherio TV build. */
internal object AetherioAddonPolicy {
    const val PROVIDER_HUB_URL = "https://aetherio-provider-hub.xoolinnbeats.workers.dev"
    const val PROVIDER_HUB_ID = "com.aetherio.hub"

    val defaultUrls: List<String> = listOf(
        PROVIDER_HUB_URL,
        "https://opensubtitles.stremio.homes/ea%7Ces%7Csp/ai-translated=true%7Cfrom=all%7Cauto-adjustment=true"
    )

    private const val MANIFEST_SUFFIX = "/manifest.json"

    private val allowedUrls = defaultUrls
        .map(::canonicalizeUrl)
        .map { it.lowercase() }
        .toSet()

    fun isAllowedAddonUrl(url: String): Boolean =
        canonicalizeUrl(url).lowercase() in allowedUrls

    /**
     * Drops unsupported sources while retaining the user's order. An explicitly empty list stays
     * empty; a non-empty list containing no supported source migrates to the Aetherio defaults.
     */
    fun normalizeConfiguredUrls(urls: List<String>): List<String> {
        if (urls.isEmpty()) return emptyList()

        val supported = urls
            .map(::canonicalizeUrl)
            .filter(::isAllowedAddonUrl)
            .distinctBy { it.lowercase() }

        return supported.ifEmpty { defaultUrls }
    }

    private fun canonicalizeUrl(url: String): String {
        val trimmed = url.trim().trimEnd('/')
        val queryStart = trimmed.indexOf('?')
        val path = if (queryStart >= 0) trimmed.substring(0, queryStart) else trimmed
        val query = if (queryStart >= 0) trimmed.substring(queryStart) else ""
        val cleanPath = if (path.endsWith(MANIFEST_SUFFIX, ignoreCase = true)) {
            path.dropLast(MANIFEST_SUFFIX.length).trimEnd('/')
        } else {
            path.trimEnd('/')
        }
        return cleanPath + query
    }
}
