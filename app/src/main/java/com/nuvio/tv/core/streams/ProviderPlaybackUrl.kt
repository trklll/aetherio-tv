package com.nuvio.tv.core.streams

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val mediaExtension = Regex(
    "\\.(m3u8|mpd|mp4|m4v|mkv|webm|avi|mov|wmv|flv|ogv|ogg|mpg|mpeg|m2ts|mts|ts|vob)$",
    RegexOption.IGNORE_CASE
)
private val opaqueWorkerFile = Regex("/d/[a-f0-9]{32}", RegexOption.IGNORE_CASE)
private val pixeldrainFile = Regex("/api/file/[a-z0-9_-]{8}", RegexOption.IGNORE_CASE)
private val searchKeys = setOf("search", "query")
private val searchPaths = searchKeys + setOf("buscar", "busqueda")

/** Match PC's declared media URL and source fallbacks; an embed is not a stream. */
internal fun providerPlaybackUrl(url: String?, sources: List<String>?, isIframe: Boolean): String? {
    val declared = url?.trim()
    if (!isIframe && declared?.validProviderHttpUrl() != null) return declared

    return sources.orEmpty().firstNotNullOfOrNull { source ->
        val target = source.trim()
        val parsed = target.validProviderHttpUrl() ?: return@firstNotNullOfOrNull null
        val path = parsed.encodedPath
        target.takeIf {
            mediaExtension.containsMatchIn(path) ||
                parsed.isHttps && (
                    parsed.host.endsWith(".workers.dev") && opaqueWorkerFile.matches(path) ||
                        parsed.host in setOf("pixeldrain.dev", "pixeldrain.com") &&
                        pixeldrainFile.matches(path) && "download" in parsed.queryParameterNames
                    )
        }
    }
}

private fun String.validProviderHttpUrl(): HttpUrl? = toHttpUrlOrNull()?.takeIf { url ->
    url.pathSegments.none { it.lowercase() in searchPaths } &&
        url.queryParameterNames.none { it.lowercase() in searchKeys } &&
        listOf("1fichier.com", "mega.nz", "mega.io", "mega.co.nz").none { host ->
            url.host == host || url.host.endsWith(".$host")
        }
}
