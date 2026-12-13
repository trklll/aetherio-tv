package com.nuvio.tv.ui.screens.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.core.tmdb.normalizeSearchTitle
import com.nuvio.tv.domain.model.MetaPreview

internal fun MetaPreview.isSearchSeries(): Boolean = apiType == "series" || apiType == "tv"

internal fun bigPictureMatch(name: String, query: String): Int {
    if (query.isBlank()) return 0
    val title = normalizeSearchTitle(name)
    return when {
        title == query -> 4
        title.startsWith("$query ") -> 3
        title.startsWith(query) || title.contains(" $query") -> 2
        else -> 0
    }
}

internal fun bigPictureTitles(state: SearchUiState, query: String): List<MetaPreview> {
    val normalized = normalizeSearchTitle(query)
    return state.catalogRows.flatMap { row ->
        row.items.filterNot { it.id.startsWith("__placeholder_") }.map { item ->
            if (item.sourceAddonBaseUrl != null) item else item.copy(sourceAddonBaseUrl = row.addonBaseUrl)
        }
    }.sortedByDescending { bigPictureMatch(it.name, normalized) }
        .distinctBy { item -> (if (item.isSearchSeries()) "series" else item.apiType) to (item.imdbId ?: item.id) }
        .take(30)
}

internal fun bigPictureSuggestions(query: String, titles: List<MetaPreview>): List<String> {
    val normalized = normalizeSearchTitle(query)
    if (normalized.isBlank()) return emptyList()
    return titles.asSequence().mapNotNull {
        val name = it.name.substringBefore(" (").trim()
        val normalizedName = normalizeSearchTitle(name)
        when {
            normalizedName == normalized -> null
            normalizedName.startsWith(normalized) -> name
            else -> name.split(' ').firstOrNull { word -> normalizeSearchTitle(word).startsWith(normalized) }
        }
    }.distinctBy(::normalizeSearchTitle).take(8).toList()
}

@Composable
internal fun personLabel(person: SearchPerson): String {
    val department = when (person.department) {
        "Acting" -> stringResource(R.string.bp_search_acting)
        "Directing" -> stringResource(R.string.bp_search_directing)
        "Writing" -> stringResource(R.string.bp_search_writing)
        "Production" -> stringResource(R.string.bp_search_production)
        "Crew" -> stringResource(R.string.bp_search_crew)
        "Sound" -> stringResource(R.string.bp_search_sound)
        "Camera" -> stringResource(R.string.bp_search_camera)
        "Editing" -> stringResource(R.string.bp_search_editing)
        "Art" -> stringResource(R.string.bp_search_art)
        "Costume & Make-Up" -> stringResource(R.string.bp_search_costume)
        "Visual Effects" -> stringResource(R.string.bp_search_effects)
        "Lighting" -> stringResource(R.string.bp_search_lighting)
        else -> person.department
    }
    val label = stringResource(R.string.bp_search_person)
    return if (department.isBlank()) label else "$label · $department"
}
