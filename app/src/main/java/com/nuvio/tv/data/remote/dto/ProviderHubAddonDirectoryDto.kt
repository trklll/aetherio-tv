package com.nuvio.tv.data.remote.dto

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ProviderHubAddonDirectoryDto(
    val addons: List<ProviderHubAddonEntryDto>
)

@JsonClass(generateAdapter = true)
data class ProviderHubAddonEntryDto(
    val id: String,
    val name: String,
    val manifestUrl: String,
    val manifestFallback: AddonManifestDto,
    val logo: String? = null,
    val domain: String? = null,
    val enabledByDefault: Boolean = true
)
