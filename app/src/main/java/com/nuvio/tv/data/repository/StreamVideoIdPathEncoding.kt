package com.nuvio.tv.data.repository

import java.net.URLEncoder

/** Encodes an addon video ID while preserving Stremio's colon-delimited episode notation. */
internal fun encodeStremioVideoIdPathSegment(videoId: String): String =
    URLEncoder.encode(videoId, "UTF-8")
        .replace("+", "%20")
        .replace("%3A", ":")
