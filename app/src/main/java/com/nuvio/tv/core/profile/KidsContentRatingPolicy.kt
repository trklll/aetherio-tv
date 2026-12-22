package com.nuvio.tv.core.profile

import java.util.Locale

/** Country-specific TMDB certifications permitted for profiles limited to viewers under 16. */
object KidsContentRatingPolicy {
    private val permittedCertificationsByRegion = mapOf(
        "AR" to setOf("ATP", "13"),
        "AU" to setOf("G", "PG", "M", "MA15+"),
        "BR" to setOf("L", "10", "12", "14"),
        "CA" to setOf("G", "PG", "14A"),
        "DE" to setOf("0", "6", "12"),
        "DK" to setOf("A", "7", "11", "15"),
        "ES" to setOf("0", "APTA", "7", "12"),
        "FR" to setOf("U", "10", "12"),
        "GB" to setOf("U", "PG", "12", "12A", "15"),
        "IN" to setOf("U", "UA", "U/A", "UA 7+", "U/A 7+", "UA 13+", "U/A 13+"),
        "IT" to setOf("T", "6+", "10+", "14"),
        "JP" to setOf("G", "PG12", "R15+"),
        "KR" to setOf("ALL", "12", "15", "15+"),
        "MX" to setOf("A", "B", "B15", "B-15"),
        "NL" to setOf("AL", "6", "9", "12"),
        "NO" to setOf("6", "9", "12", "15"),
        "NZ" to setOf("G", "PG", "R13", "R15"),
        "PT" to setOf("M/6", "M/12", "M/14"),
        "RU" to setOf("0+", "6+", "12+"),
        "SE" to setOf("BARN", "7", "11", "15"),
        "SG" to setOf("G", "PG", "PG13"),
        "US" to setOf("G", "PG", "PG-13", "TV-Y", "TV-Y7", "TV-Y7-FV", "TV-G", "TV-PG", "TV-14"),
        "ZA" to setOf("PG", "7-9PG", "10-12PG", "13")
    ).mapValues { (_, ratings) -> ratings.mapTo(mutableSetOf(), ::normalizeCertification) }

    private val highestPermittedCertificationByRegion = mapOf(
        "AR" to "13", "AU" to "MA15+", "BR" to "14", "CA" to "14A", "DE" to "12",
        "DK" to "15", "ES" to "12", "FR" to "12", "GB" to "15", "IN" to "UA 13+",
        "IT" to "14", "JP" to "R15+", "KR" to "15", "MX" to "B-15", "NL" to "12",
        "NO" to "15", "NZ" to "R15", "PT" to "M/14", "RU" to "12+", "SE" to "15",
        "SG" to "PG13", "US" to "PG-13", "ZA" to "13"
    )

    fun regionForLanguage(language: String): String? {
        val normalized = language.trim().replace('_', '-')
        if (normalized.isBlank()) return null
        val locale = Locale.forLanguageTag(normalized)
        return locale.country.uppercase(Locale.ROOT).takeIf { it.length == 2 }
    }

    fun highestPermittedCertification(region: String): String? =
        highestPermittedCertificationByRegion[region.trim().uppercase(Locale.ROOT)]

    fun allows(region: String, certification: String?): Boolean {
        if (certification.isNullOrBlank()) return false
        val permitted = permittedCertificationsByRegion[region.trim().uppercase(Locale.ROOT)] ?: return false
        return normalizeCertification(certification) in permitted
    }

    private fun normalizeCertification(value: String): String =
        value.trim().uppercase(Locale.ROOT).replace(Regex("\\s+"), " ")
}
