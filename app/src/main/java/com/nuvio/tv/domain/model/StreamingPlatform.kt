package com.nuvio.tv.domain.model

enum class StreamingPlatform(
    val id: String,
    val title: String,
    val providerIds: String,
    val accent: Long
) {
    NETFLIX("netflix", "Netflix", "8", 0xFFE50914),
    HBO_MAX("hbo-max", "HBO Max", "1899|384", 0xFF7138FF),
    CRUNCHYROLL("crunchyroll", "Crunchyroll", "283", 0xFFF47521),
    PRIME_VIDEO("prime-video", "Prime Video", "9", 0xFF00A8E0),
    APPLE_TV_PLUS("apple-tv-plus", "Apple TV+", "350", 0xFFD0D1D4),
    MUBI("mubi", "MUBI", "11", 0xFF1024A0),
    DISNEY_PLUS("disney-plus", "Disney+", "337", 0xFF1176CE)
}
