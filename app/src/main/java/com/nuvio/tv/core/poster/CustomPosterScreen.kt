package com.nuvio.tv.core.poster

enum class CustomPosterScreen(val key: String) {
    /** Home catalog rows */
    HOME("home"),
    /** Continue Watching and Upcoming sections */
    CONTINUE_WATCHING("continue_watching"),
    /** Collection / folder detail screens */
    COLLECTIONS("collections"),
    /** Library screen */
    LIBRARY("library"),
    /** Search results */
    SEARCH("search"),
    /** Other detail content such as collections and person/cast credits */
    DETAILS("details"),
    /** More Like This row on a title detail page */
    MORE_LIKE_THIS("more_like_this"),
    /** Actor/person credit rows */
    ACTORS("actors"),
    /** Production-company and network pages */
    PRODUCTIONS("productions"),
    /** Streaming-platform catalog pages */
    PLATFORMS("platforms"),
    /** Android TV Watch Next / launcher recommendations */
    TV_RECOMMENDATIONS("tv_recommendations"),
    /** Ambient-mode catalog slides */
    AMBIENT("ambient");

    companion object {
        val ALL: Set<CustomPosterScreen> = entries.toSet()

        /** Surfaces where shared/custom poster URLs are allowed. */
        val SPATIAL_POSTER_SCREENS: Set<CustomPosterScreen> = setOf(
            HOME,
            CONTINUE_WATCHING,
            MORE_LIKE_THIS,
            ACTORS,
            PRODUCTIONS,
            PLATFORMS,
            LIBRARY
        )

        /** Default per-profile selection; Continue Watching is part of the Home experience. */
        val DEFAULT: Set<CustomPosterScreen> = SPATIAL_POSTER_SCREENS

        /** Persisted value meaning explicitly no eligible screens are enabled (distinct from unset → DEFAULT). */
        const val NONE_KEY = "none"

        fun fromKeys(keys: Set<String>?): Set<CustomPosterScreen> {
            if (keys == null) return DEFAULT
            if (keys.isEmpty() || keys == setOf(NONE_KEY)) return emptySet()
            return keys.mapNotNull { key -> entries.find { it.key == key } }
                .toSet()
                .intersect(SPATIAL_POSTER_SCREENS)
        }

        fun toKeys(screens: Set<CustomPosterScreen>): Set<String> =
            screens.map { it.key }.toSet()

        fun toStorageValue(screens: Set<CustomPosterScreen>): String? {
            val eligible = screens.intersect(SPATIAL_POSTER_SCREENS)
            return when {
                eligible == DEFAULT -> null
                eligible.isEmpty() -> NONE_KEY
                else -> toKeys(eligible).joinToString(",")
            }
        }

        fun fromStorageValue(raw: String?): Set<CustomPosterScreen> = when {
            raw == null -> DEFAULT
            raw.isBlank() || raw == NONE_KEY -> emptySet()
            else -> fromKeys(raw.split(",").toSet())
        }
    }
}
