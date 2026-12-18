package com.nuvio.tv.core.tmdb

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.poster.CustomPosterScreen
import com.nuvio.tv.core.poster.patternForScreen
import com.nuvio.tv.core.poster.withCustomPosterUrls
import com.nuvio.tv.data.local.LayoutPreferenceDataStore
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.data.remote.api.TmdbCollectionResponse
import com.nuvio.tv.data.remote.api.TmdbDetailsResponse
import com.nuvio.tv.data.remote.api.TmdbDiscoverResult
import com.nuvio.tv.domain.model.AETHERIO_TMDB_LANGUAGE
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.StreamingPlatform
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal enum class PlatformShelf(
    val mediaType: String,
    val minimumVotes: Int? = null,
    val limit: Int = 20
) {
    ANIME_TOP("series", minimumVotes = 100, limit = 10),
    POPULAR_MOVIES("movie"),
    POPULAR_SERIES("series"),
    TOP_MOVIES("movie", minimumVotes = 100, limit = 10),
    TOP_SERIES("series", minimumVotes = 50),
    TRENDING_MOVIES("movie"),
    TRENDING_SERIES("series")
}

internal data class PlatformCatalogPage(
    val items: List<MetaPreview>,
    val number: Int,
    val hasMore: Boolean,
    val region: String?
)

internal data class PlatformSaga(
    val id: Int,
    val name: String,
    val backdrop: String?,
    val movieCount: Int,
    val movies: List<MetaPreview>
)

internal class StreamingPlatformCatalog @Inject constructor(
    private val api: TmdbApi,
    private val layoutPreferenceDataStore: LayoutPreferenceDataStore
) {
    suspend fun load(
        platform: StreamingPlatform,
        shelf: PlatformShelf,
        genres: String? = null,
        page: Int = 1,
        region: String? = null
    ): PlatformCatalogPage {
        val movie = shelf.mediaType == "movie"
        val trending = shelf == PlatformShelf.TRENDING_MOVIES || shelf == PlatformShelf.TRENDING_SERIES
        val anime = shelf == PlatformShelf.ANIME_TOP || (trending && platform == StreamingPlatform.CRUNCHYROLL)
        val sort = if (shelf.minimumVotes == null) "popularity.desc" else "vote_average.desc"
        val genreIds = if (anime) listOfNotNull("16", genres).distinct().joinToString(",") else genres
        val regions = region?.let(::listOf) ?: listOf("PE", "US")
        var hadResponse = false

        for (watchRegion in regions) {
            val response = try {
                if (movie) api.discoverMovies(
                    apiKey = BuildConfig.TMDB_API_KEY,
                    language = AETHERIO_TMDB_LANGUAGE,
                    page = page,
                    sortBy = sort,
                    voteCountGte = shelf.minimumVotes,
                    withGenres = genreIds,
                    releaseDateLte = LocalDate.now().toString().takeIf { trending },
                    watchRegion = watchRegion,
                    withWatchProviders = platform.providerIds,
                    withWatchMonetizationTypes = "flatrate",
                    includeAdult = false,
                    region = watchRegion
                ) else api.discoverTv(
                    apiKey = BuildConfig.TMDB_API_KEY,
                    language = AETHERIO_TMDB_LANGUAGE,
                    page = page,
                    sortBy = sort,
                    voteCountGte = shelf.minimumVotes,
                    withGenres = genreIds,
                    withOriginalLanguage = "ja".takeIf { anime },
                    firstAirDateLte = LocalDate.now().toString().takeIf { trending },
                    watchRegion = watchRegion,
                    withWatchProviders = platform.providerIds,
                    withWatchMonetizationTypes = "flatrate",
                    region = watchRegion
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                continue
            }
            if (!response.isSuccessful) continue
            val body = response.body() ?: continue
            hadResponse = true
            val items = body.results.orEmpty()
                .mapNotNull { it.toTmdbPreview(shelf.mediaType, requireArtwork = true) }
                .distinctBy(MetaPreview::id)
                .take(shelf.limit)
            if (items.isNotEmpty() || region != null) {
                return PlatformCatalogPage(
                    items = items.withCustomPosterUrls(
                        platformPosterPattern(topRankedRow = shelf.isTopShelf())
                    ),
                    number = page,
                    hasMore = shelf.limit > 10 && page < (body.totalPages ?: 0),
                    region = watchRegion
                )
            }
        }
        check(hadResponse) { "No TMDB response for ${platform.id}/${shelf.name}" }
        return PlatformCatalogPage(emptyList(), page, false, region)
    }

    suspend fun loadSagas(movies: List<MetaPreview>): List<PlatformSaga> = coroutineScope {
        val posterPattern = platformPosterPattern()
        val movieIds = movies.mapNotNull { it.id.removePrefix("tmdb:").toIntOrNull() }.distinct().take(30)
        val requests = Semaphore(4)
        val summaries = movieIds.map { id ->
            async { requests.withPermit { optionalTmdb { movieDetails(id) }?.belongsToCollection } }
        }.awaitAll().filterNotNull().distinctBy { it.id }.take(12)
        summaries.map { summary ->
            async {
                val collection = requests.withPermit { optionalTmdb { collectionDetails(summary.id) } }
                    ?: return@async null
                val candidates = collection.parts.orEmpty()
                    .filter { it.releaseDate?.matches(ISO_RELEASE_DATE) == true && !it.title.isNullOrBlank() }
                    .take(12)
                if (candidates.size < 2 || collection.name.orEmpty().contains(SERIES_COLLECTION)) return@async null
                val count = coroutineScope {
                    candidates.map { part ->
                        async { (requests.withPermit { optionalTmdb { movieDetails(part.id) } }?.runtime ?: 0) >= 60 }
                    }.awaitAll().count { it }
                }
                collection.toSaga(count)
                    .withCustomPosterPattern(posterPattern)
                    .takeIf { count >= 2 }
            }
        }.awaitAll().filterNotNull().take(10)
    }

    suspend fun loadSaga(id: Int): PlatformSaga? {
        val collection = collectionDetails(id) ?: return null
        return collection.toSaga(collection.parts.orEmpty().size)
            .withCustomPosterPattern(platformPosterPattern())
    }

    private suspend fun platformPosterPattern(topRankedRow: Boolean = false): String {
        val pattern = layoutPreferenceDataStore.customPosterUrlPattern.first()
        val enabledScreens = layoutPreferenceDataStore.customPosterEnabledScreens.first()
        return patternForScreen(
            pattern,
            CustomPosterScreen.PLATFORMS,
            enabledScreens,
            topRankedRow = topRankedRow
        )
    }

    private suspend fun movieDetails(id: Int): TmdbDetailsResponse? =
        api.getMovieDetails(id, BuildConfig.TMDB_API_KEY, AETHERIO_TMDB_LANGUAGE).body()

    private suspend fun collectionDetails(id: Int): TmdbCollectionResponse? =
        api.getCollectionDetails(id, BuildConfig.TMDB_API_KEY, AETHERIO_TMDB_LANGUAGE).body()

    private fun TmdbCollectionResponse.toSaga(count: Int): PlatformSaga = PlatformSaga(
        id,
        name.orEmpty(),
        (backdropPath ?: posterPath)?.let { "https://image.tmdb.org/t/p/w1280$it" },
        count,
        parts.orEmpty().sortedBy { it.releaseDate }.mapNotNull { part ->
            TmdbDiscoverResult(
                id = part.id, title = part.title, originalTitle = part.originalTitle,
                posterPath = part.posterPath, backdropPath = part.backdropPath, overview = part.overview,
                releaseDate = part.releaseDate, voteAverage = part.voteAverage, voteCount = part.voteCount
            ).toTmdbPreview("movie")
        }.distinctBy(MetaPreview::id)
    )
}

private fun PlatformShelf.isTopShelf(): Boolean = when (this) {
    PlatformShelf.ANIME_TOP,
    PlatformShelf.TOP_MOVIES,
    PlatformShelf.TOP_SERIES -> true
    PlatformShelf.POPULAR_MOVIES,
    PlatformShelf.POPULAR_SERIES,
    PlatformShelf.TRENDING_MOVIES,
    PlatformShelf.TRENDING_SERIES -> false
}

private fun PlatformSaga.withCustomPosterPattern(pattern: String): PlatformSaga =
    copy(movies = movies.withCustomPosterUrls(pattern))

private val ISO_RELEASE_DATE = Regex("""\d{4}-\d{2}-\d{2}""")
private val SERIES_COLLECTION = Regex("""\bseries\b|シリーズ""", RegexOption.IGNORE_CASE)

private suspend fun <T> optionalTmdb(request: suspend () -> T?): T? = try {
    request()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}
