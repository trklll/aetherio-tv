package com.nuvio.tv.core.tmdb

import android.content.Context
import com.nuvio.tv.R
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.poster.CustomPosterScreen
import com.nuvio.tv.core.poster.SharedSpatialPosters
import com.nuvio.tv.core.poster.patternForScreen
import com.nuvio.tv.core.poster.withCustomPosterUrl
import com.nuvio.tv.core.profile.KidsContentRatingPolicy
import com.nuvio.tv.data.local.LayoutPreferenceDataStore
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.data.remote.api.TmdbDiscoverResponse
import com.nuvio.tv.data.remote.api.TmdbDiscoverResult
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import retrofit2.Response

private const val HOME_LANGUAGE = com.nuvio.tv.domain.model.AETHERIO_TMDB_LANGUAGE
private const val HOME_ROW_LIMIT = 20
private const val TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p"
private const val STARTER_ADDON_ID = "aetherio-starter"
private const val STARTER_ADDON_NAME = "Aetherio"
private const val STARTER_ADDON_BASE_URL = "https://trkll.aetherio.workers.dev/"

// TMDB genres: Animation, Family, Kids. Exclude Crime, Documentary, Drama, News, Reality, and Talk.
private val kidsHomeGenres = setOf(16, 10751, 10762)
private val excludedKidsHomeGenres = setOf(80, 99, 18, 10763, 10764, 10767)

internal fun isKidsHomeTitle(genreIds: List<Int>?): Boolean =
    genreIds != null && genreIds.any { it in kidsHomeGenres } &&
        genreIds.none { it in excludedKidsHomeGenres }

internal enum class HomeTmdbEndpoint {
    POPULAR,
    TRENDING,
    DISCOVER
}

internal data class HomeTmdbDiscoverParams(
    val sortBy: String = "popularity.desc",
    val voteCountGte: Int? = null,
    val withGenres: String? = null,
    val withoutGenres: String? = null,
    val withOriginalLanguage: String? = null,
    val releaseDateGte: String? = null,
    val releaseDateLte: String? = null,
    val firstAirDateGte: String? = null,
    val firstAirDateLte: String? = null,
    val withWatchProviders: String? = null,
    val withWatchMonetizationTypes: String? = null,
    val watchRegion: String? = null,
    val region: String? = null,
    val withCompanies: String? = null,
    val withNetworks: String? = null,
    val certificationCountry: String? = null,
    val certificationLte: String? = null,
    val runtimeLte: Int? = null,
    val includeAdult: Boolean? = false
)

internal data class HomeTmdbRailDefinition(
    val id: String,
    val title: String,
    val type: String,
    val endpoint: HomeTmdbEndpoint = HomeTmdbEndpoint.DISCOVER,
    val params: HomeTmdbDiscoverParams = HomeTmdbDiscoverParams(),
    val fallbacks: List<HomeTmdbDiscoverParams> = emptyList(),
    val excludeChinese: Boolean = false,
    val excludeJapaneseAnime: Boolean = false,
    val itemType: String = type
) {
    // TMDB's movie and TV IDs live in separate namespaces; "anime" is a UI category.
    val tmdbPosterType: String get() = if (itemType == "movie") "movie" else "series"
}

@Singleton
class HomeTmdbCatalogRepository @Inject constructor(
    private val tmdbApi: TmdbApi,
    private val layoutPreferenceDataStore: LayoutPreferenceDataStore,
    private val kidsContentGate: com.nuvio.tv.core.profile.KidsContentGate,
    @ApplicationContext private val context: Context
) {
    suspend fun loadCuratedRows(): List<CatalogRow> = fetchRows(CURATED_RAILS + ANIME_RAILS)

    suspend fun loadStarterRows(): List<CatalogRow> = fetchRows(STARTER_RAILS)

    /** TMDB's trending endpoint mixes anime and other titles in each media type. */
    internal suspend fun loadFeaturedTrending(): List<MetaPreview> = coroutineScope {
        val movies = async { featuredTrendingByType("movie") }
        val series = async { featuredTrendingByType("series") }
        val (regularMovies, animeMovies) = movies.await()
        val (regularSeries, animeSeries) = series.await()
        regularMovies + regularSeries + animeSeries + animeMovies
    }

    private suspend fun featuredTrendingByType(type: String): Pair<List<MetaPreview>, List<MetaPreview>> {
        val regular = mutableListOf<MetaPreview>()
        val anime = mutableListOf<MetaPreview>()
        val seen = mutableSetOf<Int>()

        fun add(results: List<TmdbDiscoverResult>) {
            for (result in results) {
                val isAnime = result.originalLanguage.equals("ja", ignoreCase = true) &&
                    result.genreIds.orEmpty().contains(16)
                val group = if (isAnime) anime else regular
                if (group.size >= FEATURED_PER_CATEGORY || result.id in seen) continue
                val preview = result.toTmdbPreview(type, requireArtwork = true) ?: continue
                seen.add(result.id)
                group.add(preview)
            }
        }

        for (page in 1..3) {
            val results = featuredResults {
                tmdbApi.getTrendingDay(
                    mediaType = if (type == "movie") "movie" else "tv",
                    apiKey = BuildConfig.TMDB_API_KEY,
                    language = HOME_LANGUAGE,
                    page = page
                )
            }
            if (results.isEmpty()) break
            add(results)
            if (regular.size == FEATURED_PER_CATEGORY && anime.size == FEATURED_PER_CATEGORY) break
        }

        // Sparse anime categories are filled with TMDB's current popularity ranking for anime.
        if (anime.size < FEATURED_PER_CATEGORY) {
            val definition = ANIME_RAILS.first {
                it.id == if (type == "movie") "jikan.top_movies" else "mal.trending_anime"
            }
            add(featuredResults { request(definition, definition.params, HOME_LANGUAGE) })
        }
        return regular to anime
    }

    private suspend fun featuredResults(
        fetch: suspend () -> Response<TmdbDiscoverResponse>
    ): List<TmdbDiscoverResult> = try {
        fetch().body()?.results.orEmpty()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun loadKidsRows(language: String): List<CatalogRow> {
        return fetchRows(
            buildKidsRails { context.getString(it) },
            language,
            kidsOnly = true
        )
    }

    private suspend fun fetchRows(
        definitions: List<HomeTmdbRailDefinition>,
        language: String = HOME_LANGUAGE,
        kidsOnly: Boolean = false
    ): List<CatalogRow> {
        val pattern = layoutPreferenceDataStore.customPosterUrlPattern.first()
        val enabledScreens = layoutPreferenceDataStore.customPosterEnabledScreens.first()
        val homePosterPattern = patternForScreen(pattern, CustomPosterScreen.HOME, enabledScreens)

        return coroutineScope {
            val semaphore = Semaphore(4)
            definitions.map { definition ->
                async {
                    semaphore.withPermit { fetchRow(definition, homePosterPattern, language, kidsOnly) }
                }
            }.awaitAll().filterNotNull()
        }
    }

    private suspend fun fetchRow(
        definition: HomeTmdbRailDefinition,
        posterPattern: String,
        language: String,
        kidsOnly: Boolean
    ): CatalogRow? {
        val variants = listOf(definition.params) + definition.fallbacks
        for (params in variants) {
            val response = try {
                request(definition, params, language)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            } ?: continue
            if (!response.isSuccessful) continue

            val seen = mutableSetOf<String>()
            val candidates = response.body()?.results.orEmpty()
                .asSequence()
                .filter { !kidsOnly || isKidsHomeTitle(it.genreIds) }
                .filterNot { definition.excludeChinese && it.originalLanguage.orEmpty().lowercase().startsWith("zh") }
                .filterNot {
                    definition.excludeJapaneseAnime &&
                        it.genreIds.orEmpty().contains(16) &&
                        it.originalLanguage.equals("ja", ignoreCase = true)
                }
                .mapNotNull { it.toTmdbPreview(definition.itemType, requireArtwork = true) }
                .filter { seen.add("${it.apiType}:${it.id}") }
                .toList()
            val safeCandidates = if (!kidsOnly) candidates else {
                kidsContentGate.filterPreviews(candidates)
            }
            val sharedPosters = SharedSpatialPosters.ownsPattern(posterPattern)
            val items = safeCandidates.take(HOME_ROW_LIMIT).map { item ->
                val posterType = if (sharedPosters) definition.tmdbPosterType else item.apiType
                item.withCustomPosterUrl(posterPattern, posterType)
            }
            if (items.isNotEmpty() || kidsOnly) {
                return CatalogRow(
                    addonId = STARTER_ADDON_ID,
                    addonName = STARTER_ADDON_NAME,
                    addonBaseUrl = STARTER_ADDON_BASE_URL,
                    catalogId = definition.id,
                    catalogName = definition.title,
                    type = ContentType.fromString(definition.type),
                    rawType = definition.type,
                    items = items,
                    hasMore = false,
                    currentPage = 1,
                    supportsSkip = false
                )
            }
        }
        if (!kidsOnly) return null
        return CatalogRow(
            addonId = STARTER_ADDON_ID,
            addonName = STARTER_ADDON_NAME,
            addonBaseUrl = STARTER_ADDON_BASE_URL,
            catalogId = definition.id,
            catalogName = definition.title,
            type = ContentType.fromString(definition.type),
            rawType = definition.type,
            items = emptyList(),
            hasMore = false,
            currentPage = 1,
            supportsSkip = false
        )
    }

    private suspend fun request(
        definition: HomeTmdbRailDefinition,
        params: HomeTmdbDiscoverParams,
        language: String
    ): Response<TmdbDiscoverResponse> {
        val apiKey = BuildConfig.TMDB_API_KEY
        val page = 1
        return when (definition.endpoint) {
            HomeTmdbEndpoint.POPULAR -> if (definition.tmdbPosterType == "movie") {
                tmdbApi.getPopularMovies(apiKey, language, page)
            } else {
                tmdbApi.getPopularTv(apiKey, language, page)
            }
            HomeTmdbEndpoint.TRENDING -> tmdbApi.getTrendingDay(
                mediaType = if (definition.tmdbPosterType == "movie") "movie" else "tv",
                apiKey = apiKey,
                language = language,
                page = page
            )
            HomeTmdbEndpoint.DISCOVER -> if (definition.tmdbPosterType == "movie") {
                tmdbApi.discoverMovies(
                    apiKey = apiKey,
                    language = language,
                    page = page,
                    sortBy = params.sortBy,
                    withCompanies = params.withCompanies,
                    releaseDateLte = params.releaseDateLte,
                    voteCountGte = params.voteCountGte,
                    withGenres = params.withGenres,
                    withoutGenres = params.withoutGenres,
                    releaseDateGte = params.releaseDateGte,
                    withOriginalLanguage = params.withOriginalLanguage,
                    watchRegion = params.watchRegion,
                    withWatchProviders = params.withWatchProviders,
                    withWatchMonetizationTypes = params.withWatchMonetizationTypes,
                    includeAdult = params.includeAdult,
                    region = params.region,
                    certificationCountry = params.certificationCountry,
                    certificationLte = params.certificationLte,
                    runtimeLte = params.runtimeLte
                )
            } else {
                tmdbApi.discoverTv(
                    apiKey = apiKey,
                    language = language,
                    page = page,
                    sortBy = params.sortBy,
                    withCompanies = params.withCompanies,
                    withNetworks = params.withNetworks,
                    firstAirDateLte = params.firstAirDateLte,
                    voteCountGte = params.voteCountGte,
                    withGenres = params.withGenres,
                    withoutGenres = params.withoutGenres,
                    firstAirDateGte = params.firstAirDateGte,
                    withOriginalLanguage = params.withOriginalLanguage,
                    watchRegion = params.watchRegion,
                    withWatchProviders = params.withWatchProviders,
                    withWatchMonetizationTypes = params.withWatchMonetizationTypes,
                    region = params.region,
                    certificationCountry = params.certificationCountry,
                    certificationLte = params.certificationLte,
                    runtimeLte = params.runtimeLte
                )
            }
        }
    }

    companion object {
        private const val FEATURED_PER_CATEGORY = 3
        internal val STARTER_RAILS = buildStarterRails()
        internal val CURATED_RAILS = buildCuratedRails()
        internal val ANIME_RAILS = buildAnimeRails()

        internal fun buildKidsRails(title: (Int) -> String): List<HomeTmdbRailDefinition> {
            val region = KidsContentRatingPolicy.DEFAULT_REGION
            val today = LocalDate.now()
            fun params(
                genreIds: String? = null,
                type: String,
                sortBy: String = "popularity.desc",
                originalLanguage: String? = null,
                releaseDateGte: String? = null,
                releaseDateLte: String? = null,
                firstAirDateGte: String? = null,
                runtimeLte: Int? = null
            ) = HomeTmdbDiscoverParams(
                sortBy = sortBy,
                withGenres = genreIds ?: kidsHomeGenres
                    .filterNot { it == 10762 && type == "movie" }.joinToString("|"),
                withoutGenres = excludedKidsHomeGenres.joinToString(","),
                withOriginalLanguage = originalLanguage,
                releaseDateGte = releaseDateGte,
                releaseDateLte = releaseDateLte,
                firstAirDateGte = firstAirDateGte,
                region = region,
                certificationCountry = region,
                certificationLte = KidsContentRatingPolicy.highestPermittedCertification(region, movie = type == "movie"),
                runtimeLte = runtimeLte,
                includeAdult = if (type == "movie") false else null
            )

            fun rail(id: String, title: String, type: String, genreIds: String? = null, sortBy: String = "popularity.desc",
                     originalLanguage: String? = null, releaseDateGte: String? = null,
                     releaseDateLte: String? = null, firstAirDateGte: String? = null,
                     runtimeLte: Int? = null) = HomeTmdbRailDefinition(
                id = "kids.$id",
                title = title,
                type = type,
                params = params(
                    genreIds = genreIds,
                    type = type,
                    sortBy = sortBy,
                    originalLanguage = originalLanguage,
                    releaseDateGte = releaseDateGte,
                    releaseDateLte = releaseDateLte,
                    firstAirDateGte = firstAirDateGte,
                    runtimeLte = runtimeLte
                ),
                excludeJapaneseAnime = originalLanguage != "ja"
            )

            val recentlyReleased = today.minusDays(365).toString()
            return listOf(
                rail("popular", title(R.string.kids_home_popular), "series"),
                rail("new_movies", title(R.string.kids_home_new_movies), "movie", releaseDateGte = recentlyReleased, sortBy = "primary_release_date.desc"),
                rail("new_series", title(R.string.kids_home_new_series), "series", firstAirDateGte = recentlyReleased, sortBy = "first_air_date.desc"),
                rail("family_movies", title(R.string.kids_home_family_movies), "movie", genreIds = "10751"),
                rail("animated_series", title(R.string.kids_home_animated_series), "series", genreIds = "16"),
                rail("animated_movies", title(R.string.kids_home_animated_movies), "movie", genreIds = "16"),
                rail("anime", title(R.string.kids_home_anime), "anime", genreIds = "16", originalLanguage = "ja"),
                rail("comedy", title(R.string.kids_home_comedy), "series", genreIds = "35,10751"),
                rail("adventure", title(R.string.kids_home_adventure), "movie", genreIds = "12,10751"),
                rail("fantasy", title(R.string.kids_home_fantasy), "series", genreIds = "10765,10751"),
                rail("mystery", title(R.string.kids_home_mystery), "series", genreIds = "9648,10751"),
                rail("science", title(R.string.kids_home_science), "movie", genreIds = "878,10751"),
                rail("short", title(R.string.kids_home_short), "movie", runtimeLte = 100),
                rail("family_series", title(R.string.kids_home_family_series), "series", genreIds = "10751"),
                rail("classics", title(R.string.kids_home_classics), "movie", sortBy = "vote_average.desc", releaseDateLte = today.minusYears(5).toString())
            )
        }

        private fun buildStarterRails(): List<HomeTmdbRailDefinition> {
            val requests = mutableListOf(
                HomeTmdbRailDefinition("tmdb.top_series", "Popular - Series", "series", HomeTmdbEndpoint.POPULAR, excludeChinese = true),
                HomeTmdbRailDefinition("tmdb.trending_movie", "Tendencias - Películas", "movie", HomeTmdbEndpoint.TRENDING, excludeChinese = true),
                HomeTmdbRailDefinition("tmdb.top_movie", "Popular - Películas", "movie", HomeTmdbEndpoint.POPULAR, excludeChinese = true),
                HomeTmdbRailDefinition("tmdb.trending_series", "Tendencias - Series", "series", HomeTmdbEndpoint.TRENDING, excludeChinese = true)
            )
            val providers = listOf(
                Provider("netflix", "Netflix", listOf("8"), listOf("213"), listOf("213")),
                Provider("hbo_max", "HBO Max", listOf("1899", "384"), listOf("49", "3186"), listOf("174", "3268")),
                Provider("disney", "Disney+", listOf("337"), listOf("2739"), listOf("2", "6125")),
                Provider("prime_video", "Prime Video", listOf("9"), listOf("1024"), listOf("1024")),
                Provider("apple_tv", "Apple TV+", listOf("350"), listOf("2552"), listOf("2552"))
            )
            providers.forEach { provider ->
                requests += HomeTmdbRailDefinition(
                    id = "tmdb.discover.movie.streaming_${provider.id}",
                    title = "${provider.name} - Películas",
                    type = "movie",
                    params = providerParams(provider.providerIds, "PE"),
                    fallbacks = listOf(
                        providerParams(provider.providerIds, "US"),
                        HomeTmdbDiscoverParams(withCompanies = provider.companyIds.joinToString("|"))
                    ),
                    excludeChinese = true
                )
                requests += HomeTmdbRailDefinition(
                    id = "tmdb.discover.series.streaming_${provider.id}",
                    title = "${provider.name} - Series",
                    type = "series",
                    params = providerParams(provider.providerIds, "PE"),
                    fallbacks = listOf(
                        providerParams(provider.providerIds, "US"),
                        HomeTmdbDiscoverParams(withNetworks = provider.networkIds.joinToString("|"))
                    ),
                    excludeChinese = true
                )
            }
            return requests
        }

        private fun providerParams(providerIds: List<String>, region: String) = HomeTmdbDiscoverParams(
            sortBy = "popularity.desc",
            withWatchProviders = providerIds.joinToString("|"),
            withWatchMonetizationTypes = "flatrate",
            watchRegion = region,
            region = region
        )

        private fun buildCuratedRails(): List<HomeTmdbRailDefinition> {
            val rows = mutableMapOf<String, HomeTmdbRailDefinition>()
            val decades = listOf(
                Decade(1990, 1999, "90s", "los 90"),
                Decade(2000, 2009, "2000s", "los 2000"),
                Decade(2010, 2019, "2010s", "los 2010"),
                Decade(2020, 2029, "2020s", "los 2020")
            )
            decades.forEach { decade ->
                val dateRange = decadeRange(decade)
                val suffix = decade.suffix
                rows["movie:tmdb.best_movie_$suffix"] = HomeTmdbRailDefinition(
                    id = "tmdb.best_movie_$suffix",
                    title = "Las mejores películas de ${decade.label}",
                    type = "movie",
                    params = HomeTmdbDiscoverParams(
                        sortBy = "vote_average.desc",
                        voteCountGte = 100,
                        releaseDateGte = dateRange.first,
                        releaseDateLte = dateRange.second
                    ),
                    excludeJapaneseAnime = true
                )
                rows["series:tmdb.best_series_$suffix"] = HomeTmdbRailDefinition(
                    id = "tmdb.best_series_$suffix",
                    title = "Las mejores series de ${decade.label}",
                    type = "series",
                    params = HomeTmdbDiscoverParams(
                        sortBy = "vote_average.desc",
                        voteCountGte = 100,
                        firstAirDateGte = dateRange.first,
                        firstAirDateLte = dateRange.second
                    ),
                    excludeJapaneseAnime = true
                )
            }

            fun add(id: String, title: String, type: String, params: HomeTmdbDiscoverParams) {
                rows["$type:$id"] = HomeTmdbRailDefinition(
                    id = id,
                    title = title,
                    type = type,
                    params = params,
                    excludeJapaneseAnime = true
                )
            }

            add("tmdb.home.movie.horror", "Películas de terror", "movie", HomeTmdbDiscoverParams(withGenres = "27", voteCountGte = 50))
            add("tmdb.home.movie.family", "Películas familiares", "movie", HomeTmdbDiscoverParams(withGenres = "10751", voteCountGte = 50))
            add("tmdb.home.series.comedy", "Series de comedia", "series", HomeTmdbDiscoverParams(withGenres = "35", voteCountGte = 100))
            add("tmdb.home.series.drama", "Series de drama", "series", HomeTmdbDiscoverParams(withGenres = "18", voteCountGte = 100))
            add("tmdb.home.movie.science_fiction_fantasy", "Películas de ciencia ficción y fantasía", "movie", HomeTmdbDiscoverParams(withGenres = "878|14", voteCountGte = 100))
            add("tmdb.home.movie.romance", "Películas románticas", "movie", HomeTmdbDiscoverParams(withGenres = "10749", voteCountGte = 50))
            add("tmdb.home.series.documentary", "Series documentales", "series", HomeTmdbDiscoverParams(withGenres = "99", voteCountGte = 20))
            add("tmdb.home.series.action_adventure", "Series de acción y aventura", "series", HomeTmdbDiscoverParams(withGenres = "10759", voteCountGte = 50))
            add("tmdb.home.movie.classics_pre_1990", "Clásicos del cine anteriores a 1990", "movie", HomeTmdbDiscoverParams(
                sortBy = "vote_average.desc", voteCountGte = 100, releaseDateLte = "1989-12-31"
            ))
            add("tmdb.home.series.classics_pre_1990", "Series clásicas anteriores a 1990", "series", HomeTmdbDiscoverParams(
                sortBy = "vote_average.desc", voteCountGte = 50, firstAirDateLte = "1989-12-31"
            ))

            val orderedKeys = listOf(
                "movie:tmdb.best_movie_90s",
                "series:tmdb.best_series_90s",
                "movie:tmdb.best_movie_2000s",
                "movie:tmdb.home.movie.horror",
                "movie:tmdb.home.movie.family",
                "series:tmdb.best_series_2000s",
                "series:tmdb.home.series.comedy",
                "series:tmdb.home.series.drama",
                "movie:tmdb.best_movie_2010s",
                "movie:tmdb.home.movie.science_fiction_fantasy",
                "movie:tmdb.home.movie.romance",
                "series:tmdb.best_series_2010s",
                "series:tmdb.home.series.documentary",
                "series:tmdb.home.series.action_adventure",
                "movie:tmdb.best_movie_2020s",
                "movie:tmdb.home.movie.classics_pre_1990",
                "series:tmdb.home.series.classics_pre_1990",
                "series:tmdb.best_series_2020s"
            )
            return orderedKeys.mapNotNull(rows::get)
        }

        private fun buildAnimeRails(): List<HomeTmdbRailDefinition> {
            val now = LocalDate.now()
            val anime = HomeTmdbDiscoverParams(withGenres = "16", withOriginalLanguage = "ja")
            fun discover(
                id: String,
                title: String,
                params: HomeTmdbDiscoverParams,
                itemType: String = "anime"
            ) = HomeTmdbRailDefinition(id, title, "anime", params = params.copy(
                withGenres = anime.withGenres,
                withOriginalLanguage = anime.withOriginalLanguage
            ), itemType = itemType)

            return listOf(
                discover("mal.airing_anime", "Animes en emisión", anime.copy(
                    sortBy = "popularity.desc",
                    firstAirDateGte = now.minusDays(90).toString(),
                    firstAirDateLte = now.plusDays(90).toString()
                )),
                discover("jikan.recommendations", "La comunidad del anime lo recomienda", anime.copy(
                    sortBy = "vote_average.desc", voteCountGte = 200
                )),
                discover("jikan.top_favorites", "Los animes más queridos del momento", anime.copy(
                    sortBy = "vote_count.desc"
                )),
                discover("jikan.upcoming", "Próximos animes a estrenar", anime.copy(
                    sortBy = "popularity.desc",
                    firstAirDateGte = now.plusDays(1).toString(),
                    firstAirDateLte = now.plusDays(180).toString()
                )),
                discover("mal.top_anime", "Los reyes del anime", anime.copy(
                    sortBy = "vote_average.desc", voteCountGte = 200
                )),
                discover("jikan.most_popular", "Fenómenos populares del anime", anime.copy(
                    sortBy = "vote_count.desc", voteCountGte = 100
                )),
                discover("mal.trending_anime", "Animes en tendencia", anime.copy(sortBy = "popularity.desc")),
                discover("mal.top_rated_anime", "Los animes mejor valorados", anime.copy(
                    sortBy = "vote_average.desc", voteCountGte = 200
                )),
                discover("jikan.top_movies", "Películas anime más populares", anime, itemType = "movie"),
                animeDecade("jikan.best_anime_90s", "Los mejores animes de los 90's", 1990, 1999),
                animeDecade("jikan.best_anime_2000s", "Los mejores animes de los 2000", 2000, 2009),
                animeDecade("jikan.best_anime_2010s", "Los mejores animes de los 2010", 2010, 2019)
            )
        }

        private fun animeDecade(id: String, title: String, startYear: Int, endYear: Int) = HomeTmdbRailDefinition(
            id = id,
            title = title,
            type = "anime",
            params = HomeTmdbDiscoverParams(
                sortBy = "vote_average.desc",
                voteCountGte = 50,
                withGenres = "16",
                withOriginalLanguage = "ja",
                firstAirDateGte = "$startYear-01-01",
                firstAirDateLte = "$endYear-12-31"
            )
        )

        private fun decadeRange(decade: Decade): Pair<String, String> =
            Pair("${decade.startYear}-01-01", "${decade.endYear}-12-31")

        private data class Provider(
            val id: String,
            val name: String,
            val providerIds: List<String>,
            val networkIds: List<String>,
            val companyIds: List<String>
        )

        private data class Decade(
            val startYear: Int,
            val endYear: Int,
            val suffix: String,
            val label: String
        )
    }
}

internal fun TmdbDiscoverResult.toTmdbPreview(rawType: String, requireArtwork: Boolean = false): MetaPreview? {
    if (id <= 0) return null
    val title = title?.takeIf { it.isNotBlank() }
        ?: name?.takeIf { it.isNotBlank() }
        ?: originalTitle?.takeIf { it.isNotBlank() }
        ?: originalName?.takeIf { it.isNotBlank() }
        ?: return null
    val posterUrl = tmdbImage(posterPath, "w500") ?: tmdbImage(backdropPath, "w780")
    val backgroundUrl = tmdbImage(backdropPath, "w1280") ?: posterUrl
    if (requireArtwork && posterUrl == null && backgroundUrl == null) return null
    val releaseDate = if (rawType == "movie") releaseDate else firstAirDate
    return MetaPreview(
        id = "tmdb:$id",
        type = ContentType.fromString(rawType),
        rawType = rawType,
        name = title,
        poster = posterUrl,
        posterShape = PosterShape.POSTER,
        background = backgroundUrl,
        logo = null,
        description = overview?.takeIf { it.isNotBlank() },
        releaseInfo = releaseDate?.take(4),
        imdbRating = voteAverage?.takeIf { it > 0 }?.toFloat(),
        genres = emptyList(),
        released = releaseDate?.takeIf { it.isNotBlank() },
        voteCount = voteCount
    )
}

private fun tmdbImage(path: String?, size: String): String? =
    path?.takeIf { it.isNotBlank() }?.let { "$TMDB_IMAGE_BASE/$size$it" }
