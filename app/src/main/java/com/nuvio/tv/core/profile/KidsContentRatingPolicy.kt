package com.nuvio.tv.core.profile

import java.util.Locale

/** Country-specific TMDB certifications suitable for viewers aged 12 and younger. */
object KidsContentRatingPolicy {
    private val permittedCertificationsByRegion = mapOf(
        "AR" to setOf("ATP"),
        "AU" to setOf("G", "PG"),
        "BR" to setOf("L", "10", "12"),
        "CA" to setOf("G", "PG"),
        "DE" to setOf("0", "6", "12"),
        "DK" to setOf("A", "7", "11"),
        "ES" to setOf("0", "APTA", "7", "12"),
        "FR" to setOf("U", "10", "12"),
        "GB" to setOf("U", "PG", "12", "12A"),
        "IN" to setOf("U", "UA", "U/A", "UA 7+", "U/A 7+"),
        "IT" to setOf("T", "6+", "10+"),
        "JP" to setOf("G", "PG12"),
        "KR" to setOf("ALL", "12"),
        "MX" to setOf("A", "B"),
        "NL" to setOf("AL", "6", "9", "12"),
        "NO" to setOf("6", "9", "12"),
        "NZ" to setOf("G", "PG"),
        "PT" to setOf("M/6", "M/12"),
        "RU" to setOf("0+", "6+", "12+"),
        "SE" to setOf("BARN", "7", "11"),
        "SG" to setOf("G", "PG"),
        "US" to setOf("G", "PG", "TV-Y", "TV-Y7", "TV-Y7-FV", "TV-G", "TV-PG"),
        "ZA" to setOf("PG", "7-9PG", "10-12PG")
    ).mapValues { (_, ratings) -> ratings.mapTo(mutableSetOf(), ::normalizeCertification) }

    private val highestPermittedCertificationByRegion = mapOf(
        "AR" to "ATP", "AU" to "PG", "BR" to "12", "CA" to "PG", "DE" to "12",
        "DK" to "11", "ES" to "12", "FR" to "12", "GB" to "12", "IN" to "UA",
        "IT" to "10+", "JP" to "PG12", "KR" to "12", "MX" to "B", "NL" to "12",
        "NO" to "12", "NZ" to "PG", "PT" to "M/12", "RU" to "12+", "SE" to "11",
        "SG" to "PG", "US" to "PG", "ZA" to "10-12PG"
    )

    fun regionForLanguage(language: String): String? {
        val normalized = language.trim().replace('_', '-')
        if (normalized.isBlank()) return null
        val locale = Locale.forLanguageTag(normalized)
        return locale.country.uppercase(Locale.ROOT).takeIf { it.length == 2 }
    }

    fun highestPermittedCertification(region: String, movie: Boolean = true): String? {
        val country = region.trim().uppercase(Locale.ROOT)
        return if (country == "US" && !movie) "TV-PG" else highestPermittedCertificationByRegion[country]
    }

    fun allows(region: String, certification: String?): Boolean {
        if (certification.isNullOrBlank()) return false
        val permitted = permittedCertificationsByRegion[region.trim().uppercase(Locale.ROOT)] ?: return false
        return normalizeCertification(certification) in permitted
    }

    private fun normalizeCertification(value: String): String =
        value.trim().uppercase(Locale.ROOT).replace(Regex("\\s+"), " ")
}
