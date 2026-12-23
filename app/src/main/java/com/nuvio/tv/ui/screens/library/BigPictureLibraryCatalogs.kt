package com.nuvio.tv.ui.screens.library

import com.nuvio.tv.core.poster.SharedSpatialPosters

import android.util.LruCache
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.R
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.tmdb.toTmdbPreview
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.skipStep
import com.nuvio.tv.domain.model.supportsExtra
import com.nuvio.tv.domain.repository.CatalogRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Locale
import java.util.concurrent.TimeUnit

internal data class LibraryDiscoverCatalog(
    val key: String,
    val type: String,
    val name: String,
    val provider: String,
    val genres: Map<String, String>,
    val titleResId: Int? = null,
    val addon: Addon? = null,
    val descriptor: CatalogDescriptor? = null,
    val minVotes: Int? = null,
    val animeSort: String? = null
)

internal data class LibraryDiscoverPage(
    val items: List<BigPictureLibraryItem>,
    val nextPage: Int?
)

internal class BigPictureLibraryCatalogs @Inject constructor(
    private val tmdb: TmdbApi,
    private val catalogs: CatalogRepository,
    private val client: OkHttpClient
) {
    private val animeMappings = LruCache<Int, Int>(400)
    private val animeMappingRequests = Semaphore(6)

    fun available(addons: List<Addon>): List<LibraryDiscoverCatalog> {
        val installed = addons.filter { it.enabled && !it.id.equals("com.cncverse.stremiobridge.p1hym8x62am7m", true) }
            .flatMap { addon ->
                addon.catalogs.filterNot { catalog ->
                    catalog.extraRequired.any(::isSearchArgument) ||
                        catalog.extra.any { it.isRequired && isSearchArgument(it.name) }
                }.map { catalog ->
                    val genres = catalog.extra.firstOrNull { it.name.equals("genre", true) }
                        ?.options.orEmpty().filter(String::isNotBlank).associateWith { it }
                    LibraryDiscoverCatalog(
                        key = "${addon.baseUrl}:${catalog.apiType}:${catalog.id}",
                        type = libraryType(catalog.apiType),
                        name = catalog.name,
                        provider = addon.displayName,
                        genres = genres,
                        addon = addon,
                        descriptor = catalog
                    )
                }
            }
        return (builtInCatalogs + installed).distinctBy(LibraryDiscoverCatalog::key)
    }

    suspend fun load(catalog: LibraryDiscoverCatalog, genre: String?, page: Int): LibraryDiscoverPage =
        when {
            catalog.addon != null && catalog.descriptor != null -> loadAddon(catalog, genre, page)
            catalog.animeSort != null -> loadAnime(catalog.animeSort, genre, page)
            else -> loadTmdb(catalog, genre, page)
        }

    private suspend fun loadAddon(
        catalog: LibraryDiscoverCatalog,
        genre: String?,
        skip: Int
    ): LibraryDiscoverPage {
        val addon = checkNotNull(catalog.addon)
        val descriptor = checkNotNull(catalog.descriptor)
        val result = catalogs.getCatalog(
            addon.baseUrl, addon.id, addon.displayName, descriptor.id, descriptor.name, descriptor.apiType,
            skip = skip,
            skipStep = descriptor.skipStep(),
            extraArgs = genre?.let { mapOf("genre" to it) }.orEmpty(),
            supportsSkip = descriptor.supportsExtra("skip"),
            posterScreen = com.nuvio.tv.core.poster.CustomPosterScreen.LIBRARY
        ).first { it !is NetworkResult.Loading }
        val row = (result as? NetworkResult.Success)?.data
            ?: error((result as? NetworkResult.Error)?.message.orEmpty())
        val next = row.nextSkip.takeIf { row.hasMore && it > skip }
        val usesOriginalAnimeArtwork = SharedSpatialPosters.isAnimeSource(descriptor.apiType) ||
            SharedSpatialPosters.isAnimeSource("${addon.id} ${addon.displayName} ${descriptor.id} ${descriptor.name}")
        return LibraryDiscoverPage(
            row.items.filter { it.poster != null || it.background != null }.map { item ->
                BigPictureLibraryItem(item.id, item.apiType, item.name, item.poster ?: item.background, 0, false,
                    item.genres, item.sourceAddonBaseUrl ?: addon.baseUrl,
                    fallbackPoster = item.rawPosterUrl ?: item.poster ?: item.background,
                    usesOriginalAnimeArtwork = usesOriginalAnimeArtwork)
            },
            next
        )
    }

    private suspend fun loadTmdb(
        catalog: LibraryDiscoverCatalog,
        genre: String?,
        page: Int
    ): LibraryDiscoverPage {
        val sort = if (catalog.minVotes == null) "popularity.desc" else "vote_average.desc"
        val result = if (catalog.type == "movie") {
            tmdb.discoverMovies(
                apiKey = BuildConfig.TMDB_API_KEY, language = "es-ES", page = page, sortBy = sort,
                voteCountGte = catalog.minVotes, withGenres = genre, includeAdult = false
            )
        } else {
            tmdb.discoverTv(
                apiKey = BuildConfig.TMDB_API_KEY, language = "es-ES", page = page, sortBy = sort,
                voteCountGte = catalog.minVotes, withGenres = genre
            )
        }
        val body = result.body() ?: error("TMDB: ${result.code()}")
        return LibraryDiscoverPage(
            body.results.orEmpty().mapNotNull { it.toTmdbPreview(catalog.type) }.map {
                BigPictureLibraryItem(it.id, it.apiType, it.name, it.poster, 0, false)
            },
            (page + 1).takeIf { page < (body.totalPages ?: page) }
        )
    }

    private suspend fun loadAnime(sort: String, genre: String?, page: Int): LibraryDiscoverPage =
        withContext(Dispatchers.IO) {
            val variables = JsonObject().apply {
                addProperty("page", page)
                addProperty("genre", genre)
                addProperty("sort", sort)
            }
            val body = JsonObject().apply {
                addProperty("query", animeQuery)
                add("variables", variables)
            }
            val request = Request.Builder().url("https://graphql.anilist.co")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            val responsePage = client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "AniList: ${response.code}" }
                JsonParser.parseString(checkNotNull(response.body).string()).asJsonObject
                    .getAsJsonObject("data")?.getAsJsonObject("Page") ?: error("AniList: no data")
            }
            val items = (responsePage.getAsJsonArray("media") ?: emptyList()).mapNotNull { raw ->
                if (!raw.isJsonObject) return@mapNotNull null
                val media = raw.asJsonObject
                val id = media.get("id")?.asInt ?: return@mapNotNull null
                val title = media.getAsJsonObject("title")
                val name = title?.text("userPreferred") ?: title?.text("english") ?: title?.text("romaji")
                    ?: return@mapNotNull null
                val cover = media.getAsJsonObject("coverImage")
                val titles = listOfNotNull(name, title?.text("english"), title?.text("romaji"), title?.text("native")).distinct()
                val movie = media.text("format") == "MOVIE"
                val year = media.getAsJsonObject("startDate")?.text("year")?.toIntOrNull()
                async {
                    val tmdbId = animeMappingRequests.withPermit { resolveAnimeTmdbId(id, titles, movie, year) }
                    BigPictureLibraryItem(
                        id = tmdbId?.let { "tmdb:$it" } ?: "anilist:$id",
                        type = if (movie) "movie" else if (tmdbId != null) "series" else "anime",
                        title = name,
                        poster = cover?.text("extraLarge") ?: cover?.text("large"),
                        addedAt = 0,
                        watched = false,
                        usesOriginalAnimeArtwork = true
                    )
                }
            }.awaitAll().distinctBy(BigPictureLibraryItem::key)
            val more = responsePage.getAsJsonObject("pageInfo")?.get("hasNextPage")?.asBoolean == true
            LibraryDiscoverPage(items, (page + 1).takeIf { more })
        }

    private suspend fun resolveAnimeTmdbId(id: Int, titles: List<String>, movie: Boolean, year: Int?): Int? {
        animeMappings.get(id)?.let { return it }
        val request = Request.Builder().url("https://api.ani.zip/mappings?anilist_id=$id").build()
        val mappedId = mappingOrNull {
            val call = client.newCall(request)
            call.timeout().timeout(3, TimeUnit.SECONDS)
            call.execute().use { response ->
                if (!response.isSuccessful) return@use null
                val mapping = response.body?.string()?.let(JsonParser::parseString)?.asJsonObject
                    ?.getAsJsonObject("mappings")
                mapping?.text("themoviedb_id")?.toIntOrNull()?.takeIf { it > 0 }
            }
        }
        val tmdbId = mappedId ?: searchAnimeTmdbId(titles, movie, year)
        if (tmdbId != null) animeMappings.put(id, tmdbId)
        return tmdbId
    }

    private suspend fun searchAnimeTmdbId(titles: List<String>, movie: Boolean, year: Int?): Int? {
        fun key(title: String) = title.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
        val names = titles.mapTo(mutableSetOf(), ::key)
        for (title in titles.take(2)) {
            val matches = mappingOrNull {
                tmdb.searchMedia(BuildConfig.TMDB_API_KEY, title, "en-US").body()?.results
            }.orEmpty().filter { result ->
                val date = if (movie) result.releaseDate else result.firstAirDate
                result.id > 0 && result.mediaType == (if (movie) "movie" else "tv") &&
                    result.genreIds?.contains(16) == true &&
                    (year == null || date?.take(4)?.toIntOrNull() == year) &&
                    listOfNotNull(result.title, result.name, result.originalTitle, result.originalName)
                        .any { key(it) in names }
            }
            if (matches.size == 1) return matches.single().id
        }
        return null
    }

    private inline fun <T> mappingOrNull(block: () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private fun JsonObject.text(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf(String::isNotBlank)
}

private fun isSearchArgument(name: String): Boolean =
    name.equals("search", true) || name.equals("query", true)

private val animeQuery = """
    query (${'$'}page: Int, ${'$'}genre: String, ${'$'}sort: [MediaSort]) {
      Page(page: ${'$'}page, perPage: 25) {
        pageInfo { hasNextPage }
        media(type: ANIME, genre: ${'$'}genre, sort: ${'$'}sort, isAdult: false) {
          id format startDate { year }
          title { userPreferred english romaji native } coverImage { extraLarge large }
        }
      }
    }
""".trimIndent()

private val movieGenres = linkedMapOf(
    "28" to "Acción", "12" to "Aventura", "16" to "Animación", "35" to "Comedia", "80" to "Crimen",
    "99" to "Documental", "18" to "Drama", "10751" to "Familia", "14" to "Fantasía", "36" to "Historia",
    "27" to "Terror", "10402" to "Música", "9648" to "Misterio", "10749" to "Romance",
    "878" to "Ciencia ficción", "10770" to "Película de TV", "53" to "Suspenso", "10752" to "Guerra",
    "37" to "Western"
)
private val seriesGenres = linkedMapOf(
    "10759" to "Acción y aventura", "16" to "Animación", "35" to "Comedia", "80" to "Crimen",
    "99" to "Documental", "18" to "Drama", "10751" to "Familia", "10762" to "Infantil",
    "9648" to "Misterio", "10763" to "Noticias", "10764" to "Reality", "10765" to "Ciencia ficción y fantasía",
    "10766" to "Telenovela", "10767" to "Talk show", "10768" to "Guerra y política", "37" to "Western"
)
private val animeGenres = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror", "Mystery", "Romance",
    "Sci-Fi", "Slice of Life", "Sports", "Supernatural"
).associateWith { it }

private val builtInCatalogs = listOf(
    LibraryDiscoverCatalog("tmdb:movie:popular", "movie", "", "TMDB", movieGenres, R.string.bp_library_popular_movies),
    LibraryDiscoverCatalog("tmdb:movie:top", "movie", "", "TMDB", movieGenres, R.string.bp_library_top_movies, minVotes = 300),
    LibraryDiscoverCatalog("tmdb:series:popular", "series", "", "TMDB", seriesGenres, R.string.bp_library_popular_series),
    LibraryDiscoverCatalog("tmdb:series:top", "series", "", "TMDB", seriesGenres, R.string.bp_library_top_series, minVotes = 150),
    LibraryDiscoverCatalog("anime:popular", "anime", "", "AniList", animeGenres, R.string.bp_library_popular_anime, animeSort = "POPULARITY_DESC"),
    LibraryDiscoverCatalog("anime:trending", "anime", "", "AniList", animeGenres, R.string.bp_library_trending_anime, animeSort = "TRENDING_DESC"),
    LibraryDiscoverCatalog("anime:top", "anime", "", "AniList", animeGenres, R.string.bp_library_top_anime, animeSort = "SCORE_DESC"),
    LibraryDiscoverCatalog("anime:favorites", "anime", "", "AniList", animeGenres, R.string.bp_library_favorite_anime, animeSort = "FAVOURITES_DESC")
)
