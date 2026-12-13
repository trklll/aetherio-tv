package com.nuvio.tv.core.tmdb

import com.nuvio.tv.domain.model.AETHERIO_TMDB_LANGUAGE

private data class SearchGenre(val movie: String?, val tv: String?, val aliases: List<String>)

private val searchGenres = listOf(
    SearchGenre("28", "10759", listOf("accion", "action", "artes marciales")),
    SearchGenre("12", "10759", listOf("aventura", "aventuras", "adventure")),
    SearchGenre("16", "16", listOf("animacion", "animation")),
    SearchGenre("35", "35", listOf("comedia", "comedias", "comedy", "sitcom")),
    SearchGenre("80", "80", listOf("crimen", "crime", "policial")),
    SearchGenre("99", "99", listOf("documental", "documentales", "documentary")),
    SearchGenre("18", "18", listOf("drama")),
    SearchGenre("10751", "10751", listOf("familiar", "familia")),
    SearchGenre("14", "10765", listOf("fantasia", "fantasy", "isekai")),
    SearchGenre("27", "9648", listOf("terror", "horror")),
    SearchGenre("9648", "9648", listOf("misterio", "mystery")),
    SearchGenre("10749", "18", listOf("romance", "romantica", "romanticas")),
    SearchGenre("878", "10765", listOf("ciencia ficcion", "sci fi", "science fiction", "cyberpunk")),
    SearchGenre("53", "9648", listOf("suspenso", "thriller")),
    SearchGenre("10752", "10768", listOf("guerra", "war")),
    SearchGenre("37", "37", listOf("western", "oeste"))
)

internal fun tmdbDiscoverSearchFilters(query: String): Map<String, Map<String, String>> {
    val normalized = " ${normalizeSearchTitle(query)} "
    fun matches(vararg phrases: String) = phrases.any { " $it " in normalized }
    val anime = matches("anime", "animacion japonesa", "isekai")
    val movies = matches("pelicula", "peliculas", "film", "films")
    val shows = matches("serie", "series", "programas de tv", "tv shows")
    val genres = searchGenres.filter { genre -> genre.aliases.any { " $it " in normalized } }
    val year = Regex("\\b(?:19|20)\\d{2}\\b").find(normalized)?.value
    val top = matches("mejores", "mejor valoradas", "mejor valorados") ||
        (matches("top") && (anime || movies || shows || genres.isNotEmpty() || year != null))
    val recent = matches("recientes", "nuevas", "nuevos", "estrenos")
    val popularity = matches("popular", "populares", "tendencia", "trending")
    if (!anime && !movies && !shows && genres.isEmpty() && year == null && !top && !recent && !popularity) {
        return emptyMap()
    }
    val mediaTypes = when {
        movies && !shows -> listOf("movie")
        shows && !movies -> listOf("tv")
        else -> listOf("movie", "tv")
    }
    return mediaTypes.associateWith { type ->
        val genreIds = (genres.mapNotNull { if (type == "movie") it.movie else it.tv } +
            listOfNotNull("16".takeIf { anime })).distinct()
        buildMap {
            put("language", AETHERIO_TMDB_LANGUAGE)
            put("include_adult", "false")
            put("sort_by", when {
                top -> "vote_average.desc"
                recent && type == "movie" -> "primary_release_date.desc"
                recent -> "first_air_date.desc"
                else -> "popularity.desc"
            })
            if (anime) put("with_original_language", "ja")
            if (genreIds.isNotEmpty()) put("with_genres", genreIds.joinToString(","))
            if (top) put("vote_count.gte", "250")
            if (year != null) put(if (type == "movie") "year" else "first_air_date_year", year)
        }
    }
}
