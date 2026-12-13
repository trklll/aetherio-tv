package com.nuvio.tv.data.repository

private val providerName = Regex("[A-Za-z][A-Za-z0-9 .+'&()-]{1,28}")
private val qualityOrSize = Regex("\\d{3,4}\\s*p\\b|\\d+\\s*(?:gb|mb|tb)\\b", RegexOption.IGNORE_CASE)
private val providerAliases = mapOf(
    "hdhub4u" to "HdHub", "hdhub" to "HdHub", "fourkhdhub" to "4KHDHub", "4khdhub" to "4KHDHub",
    "moviesdrive" to "MoviesDrive", "moviesmod" to "MoviesMod", "streamflix" to "StreamFlix",
    "streamflix20" to "StreamFlix", "allmovieland" to "AllMovieLand", "moviebox" to "MovieBox",
    "movieboxin" to "MovieBox", "castle" to "Castle", "castletv" to "Castle",
    "animeav1" to "AnimeAV1", "yts" to "YTS", "ytsmx" to "YTS", "cuevana" to "Cuevana UBD",
    "cinefreak" to "Cinefreak", "movies4u" to "Movies4u", "multimovies" to "MultiMovies",
    "movielinkbd" to "MovieLinkBD", "pelispedia" to "Pelispedia", "pikashow" to "Pikashow",
    "vegamovies" to "VegaMovies", "hindmoviez" to "Hindmoviez", "hdmovie2" to "Hdmovie2",
    "moviezwap" to "Moviezwap", "fibwatch" to "FibWatch", "kisskh" to "Kisskh", "goojara" to "Goojara",
    "banglaplex" to "Banglaplex", "pencurimovie" to "Pencurimovie", "pelisplus4k" to "Pelisplus4K",
    "cncverse" to "CNC Verse", "cncversemobile" to "CNC Verse", "cncversecloudstream" to "CNC Verse"
)

internal fun cncVerseStreamProvider(streamName: String?): String {
    val label = streamName?.lineSequence()?.drop(1)?.firstOrNull()
        ?.substringBeforeLast('-')?.replace("provider", "", ignoreCase = true)?.trim()
        ?.takeIf { providerName.matches(it) && !qualityOrSize.containsMatchIn(it) }
        ?: return "CNC Verse"
    val key = label.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
    return providerAliases[key] ?: label
}
