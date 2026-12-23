package com.nuvio.tv.core.profile

import java.util.Locale

/** Country-specific TMDB certifications suitable for viewers aged 10 and younger. */
object KidsContentRatingPolicy {
    const val DEFAULT_REGION = "MX"

    private val permittedCertificationsByRegion = mapOf(
        "AR" to setOf("ATP"),
        "AU" to setOf("G", "PG"),
        "BR" to setOf("L", "10"),
        "CA" to setOf("G", "PG"),
        "DE" to setOf("0", "6"),
        "DK" to setOf("A", "7"),
        "ES" to setOf("0", "APTA", "7"),
        "FR" to setOf("U", "10"),
        "GB" to setOf("U", "PG"),
        "IN" to setOf("U", "UA", "U/A", "UA 7+", "U/A 7+"),
        "IT" to setOf("T", "6+", "10+"),
        "JP" to setOf("G"),
        "KR" to setOf("ALL"),
        "MX" to setOf("AA", "A"),
        "NL" to setOf("AL", "6", "9"),
        "NO" to setOf("6", "9"),
        "NZ" to setOf("G", "PG"),
        "PT" to setOf("M/6"),
        "RU" to setOf("0+", "6+"),
        "SE" to setOf("BARN", "7"),
        "SG" to setOf("G", "PG"),
        "US" to setOf("G", "TV-Y", "TV-Y7", "TV-Y7-FV", "TV-G"),
        "ZA" to setOf("PG", "7-9PG")
    ).mapValues { (_, ratings) -> ratings.mapTo(mutableSetOf(), ::normalizeCertification) }

    private val highestPermittedCertificationByRegion = mapOf(
        "AR" to "ATP", "AU" to "PG", "BR" to "10", "CA" to "PG", "DE" to "6",
        "DK" to "7", "ES" to "7", "FR" to "10", "GB" to "PG", "IN" to "UA 7+",
        "IT" to "10+", "JP" to "G", "KR" to "ALL", "MX" to "A", "NL" to "9",
        "NO" to "9", "NZ" to "PG", "PT" to "M/6", "RU" to "6+", "SE" to "7",
        "SG" to "PG", "US" to "G", "ZA" to "7-9PG"
    )

    fun regionForLanguage(language: String): String? {
        val normalized = language.trim().replace('_', '-')
        if (normalized.isBlank()) return null
        val locale = Locale.forLanguageTag(normalized)
        return locale.country.uppercase(Locale.ROOT).takeIf { it.length == 2 }
    }

    fun highestPermittedCertification(region: String, movie: Boolean = true): String? {
        val country = region.trim().uppercase(Locale.ROOT)
        return if (country == "US" && !movie) "TV-G" else highestPermittedCertificationByRegion[country]
    }

    fun allows(region: String, certification: String?): Boolean {
        if (certification.isNullOrBlank()) return false
        val permitted = permittedCertificationsByRegion[region.trim().uppercase(Locale.ROOT)] ?: return false
        return normalizeCertification(certification) in permitted
    }

    private fun normalizeCertification(value: String): String =
        value.trim().uppercase(Locale.ROOT).replace(Regex("\\s+"), " ")
}
