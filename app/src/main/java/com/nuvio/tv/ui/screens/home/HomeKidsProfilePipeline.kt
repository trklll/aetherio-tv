package com.nuvio.tv.ui.screens.home

import androidx.lifecycle.viewModelScope
import com.nuvio.tv.R
import com.nuvio.tv.core.profile.KidsContentRatingPolicy
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.HomeLayout
import com.nuvio.tv.core.util.filterReleasedItems
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class KidsHomeProfileConfig(
    val profileId: Int,
    val resolved: Boolean,
    val enabled: Boolean,
    val language: String
)

internal fun HomeViewModel.observeKidsHomeProfilePipeline() {
    viewModelScope.launch {
        combine(
            profileManager.activeProfileId,
            profileManager.profiles,
            tmdbSettingsDataStore.settings
        ) { profileId, profiles, settings ->
            val profile = profiles.firstOrNull { it.id == profileId }
            KidsHomeProfileConfig(
                profileId = profileId,
                resolved = profile != null,
                enabled = profile?.isKids != false,
                language = settings.language
            )
        }
            .distinctUntilChanged()
            .collectLatest { config ->
                if (!config.resolved) {
                    _kidsHomeCatalogRows.value = emptyList()
                    kidsHomeCatalogLanguage = null
                    _fullCatalogRows.value = emptyList()
                    _modernHomePresentation.value = ModernHomePresentationState()
                    _uiState.update {
                        it.copy(
                            kidsProfileEnabled = true,
                            isLoading = true,
                            catalogRows = emptyList(),
                            homeRows = emptyList(),
                            heroItems = emptyList(),
                            gridItems = emptyList()
                        )
                    }
                    return@collectLatest
                }
                if (!config.enabled) {
                    _kidsHomeCatalogRows.value = emptyList()
                    kidsHomeCatalogLanguage = null
                    _fullCatalogRows.value = emptyList()
                    _modernHomePresentation.value = ModernHomePresentationState()
                    _uiState.update { it.copy(kidsProfileEnabled = false) }
                    scheduleUpdateCatalogRows()
                    return@collectLatest
                }

                _kidsHomeCatalogRows.value = emptyList()
                kidsHomeCatalogLanguage = null
                _fullCatalogRows.value = emptyList()
                _modernHomePresentation.value = ModernHomePresentationState()
                _uiState.update {
                    it.copy(
                        kidsProfileEnabled = true,
                        isLoading = true,
                        error = null,
                        catalogRows = emptyList(),
                        homeRows = emptyList(),
                        heroItems = emptyList(),
                        gridItems = emptyList()
                    )
                }

                val region = KidsContentRatingPolicy.regionForLanguage(config.language)
                val hasLocalRatingPolicy = region != null &&
                    KidsContentRatingPolicy.highestPermittedCertification(region) != null
                val rows = if (hasLocalRatingPolicy) {
                    homeTmdbCatalogRepository.loadKidsRows(config.language)
                } else {
                    emptyList()
                }

                if (profileManager.activeProfileId.value != config.profileId ||
                    profileManager.activeProfile?.isKids != true ||
                    tmdbSettingsDataStore.settings.value.language != config.language
                ) {
                    return@collectLatest
                }

                _kidsHomeCatalogRows.value = rows
                kidsHomeCatalogLanguage = config.language
                applyKidsHomeCatalogRowsPipeline(
                    rows = rows,
                    error = when {
                        !hasLocalRatingPolicy -> appContext.getString(R.string.kids_profile_local_rating_unavailable)
                        rows.none { it.items.isNotEmpty() } -> appContext.getString(R.string.kids_profile_no_content)
                        else -> null
                    }
                )
            }
    }
}

internal fun HomeViewModel.applyKidsHomeCatalogRowsPipeline(
    rows: List<CatalogRow> = _kidsHomeCatalogRows.value,
    error: String? = null
) {
    _uiState.update { state ->
        if (!state.kidsProfileEnabled) return@update state
        val displayedState = state.withKidsHomeCatalogRows(rows)
        displayedState.copy(
            isLoading = kidsHomeCatalogLanguage == null,
            error = error
        )
    }
    _fullCatalogRows.value = _uiState.value.catalogRows
}

internal fun HomeUiState.withKidsHomeCatalogRows(rows: List<CatalogRow>): HomeUiState {
    val visibleRows = if (hideUnreleasedContent) {
        val today = LocalDate.now()
        rows.map { it.filterReleasedItems(today) }
    } else rows
    val nonEmptyRows = visibleRows.filter { it.items.isNotEmpty() }
    val heroItems = nonEmptyRows.asSequence()
        .flatMap { it.items.asSequence() }
        .distinctBy { "${it.apiType}:${it.id}" }
        .take(7)
        .toList()
    val gridItems = buildList {
        if (heroSectionEnabled && heroItems.isNotEmpty()) add(GridItem.Hero(heroItems))
        nonEmptyRows.forEach { row ->
            add(GridItem.SectionDivider(row.catalogName, row.catalogId, row.addonBaseUrl, row.addonId, row.apiType))
            row.items.forEach { item ->
                add(GridItem.Content(item, row.addonBaseUrl, row.catalogId, row.catalogName, row.addonId))
            }
        }
    }
    val homeRows = nonEmptyRows.map { HomeRow.Catalog(it) }
    return copy(
        kidsProfileEnabled = true,
        catalogRows = visibleRows,
        homeRows = homeRows,
        heroItems = if (heroSectionEnabled) heroItems else emptyList(),
        gridItems = if (homeLayout == HomeLayout.GRID) gridItems else emptyList()
    )
}
