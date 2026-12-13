package com.nuvio.tv.data.repository

import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.CatalogExtra
import com.nuvio.tv.domain.model.ContentType

internal const val TMDB_SEARCH_ADDON_ID = "aetherio.search.tmdb"
internal const val CINEMETA_SEARCH_ADDON_ID = "aetherio.search.cinemeta"
internal const val CINEMETA_BASE_URL = "https://v3-cinemeta.strem.io"

internal fun aetherioSearchCatalogs(discoverName: String): List<Addon> = listOf(
    searchAddon(
        TMDB_SEARCH_ADDON_ID, "TMDB", "https://trkll.aetherio.workers.dev/",
        listOf(
            searchCatalog("multi", "TMDB", ContentType.UNKNOWN).copy(rawType = "other"),
            searchCatalog("discover", discoverName, ContentType.UNKNOWN).copy(rawType = "other")
        )
    ),
    searchAddon(
        CINEMETA_SEARCH_ADDON_ID, "Cinemeta", CINEMETA_BASE_URL,
        listOf(
            searchCatalog("top", "Cinemeta", ContentType.SERIES),
            searchCatalog("top", "Cinemeta", ContentType.MOVIE)
        )
    )
)

private fun searchAddon(id: String, name: String, url: String, catalogs: List<CatalogDescriptor>) = Addon(
    id = id,
    name = name,
    version = "1",
    description = null,
    logo = null,
    baseUrl = url,
    catalogs = catalogs,
    types = catalogs.map { it.type },
    resources = emptyList()
)

private fun searchCatalog(id: String, name: String, type: ContentType) = CatalogDescriptor(
    type = type,
    id = id,
    name = name,
    extra = listOf(CatalogExtra("search", isRequired = true))
)
