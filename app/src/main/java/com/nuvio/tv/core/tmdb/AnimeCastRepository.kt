package com.nuvio.tv.core.tmdb

import com.nuvio.tv.domain.model.MetaCastMember
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class AnimeRolePhoto(val name: String, val imageUrl: String)

@Singleton
class AnimeCastRepository @Inject constructor(client: OkHttpClient) {
    private val http = client.newBuilder().callTimeout(4, TimeUnit.SECONDS).build()

    internal suspend fun loadVoiceRolePhotos(personName: String): List<AnimeRolePhoto> = withContext(Dispatchers.IO) {
        val name = personName.trim().takeIf { it.isNotEmpty() } ?: return@withContext emptyList()
        fun nameKey(value: String) = normalizeSearchTitle(value).split(' ').filter(String::isNotBlank).sorted()
        val target = nameKey(name)
        val staff = aniList(STAFF_QUERY, JSONObject().put("name", name))
            ?.optJSONObject("Page")?.optJSONArray("staff").objects()
            .filter { entry ->
                val names = entry.optJSONObject("name")
                listOfNotNull(names?.text("full"), names?.text("native")).any { nameKey(it) == target }
            }.toList().singleOrNull() ?: return@withContext emptyList()
        staff.optJSONObject("characters")?.optJSONArray("nodes").objects().mapNotNull { character ->
            val title = character.optJSONObject("name")?.text("full") ?: return@mapNotNull null
            val image = character.optJSONObject("image")?.text("large") ?: return@mapNotNull null
            AnimeRolePhoto(title, image)
        }.distinctBy { it.name }.take(3).toList()
    }

    suspend fun load(
        contentIds: List<String>,
        tmdbId: String?,
        imdbId: String?,
        titles: List<String>,
        year: Int?
    ): List<MetaCastMember> = withContext(Dispatchers.IO) {
        val aniListId = contentIds.firstNotNullOfOrNull { animeId(it, "anilist") }
        if (aniListId != null) {
            val directCast = fetchAniListCast(JSONObject().put("id", aniListId))
            if (directCast.isNotEmpty()) return@withContext directCast
        }

        val malId = contentIds.firstNotNullOfOrNull { animeId(it, "mal") }
            ?: tmdbId?.let { fetchMalId("themoviedb", it) }
            ?: imdbId?.let { fetchMalId("imdb", it) }
        if (malId != null) {
            val characters = fetchAniListCast(JSONObject().put("mal", malId))
            return@withContext characters.ifEmpty { fetchJikanCast(malId) }
        }

        val matchedId = titles.asSequence().filter(String::isNotBlank).distinct().take(2)
            .firstNotNullOfOrNull { findAniListId(it, titles, year) }
            ?: return@withContext emptyList()
        fetchAniListCast(JSONObject().put("id", matchedId))
    }

    private fun fetchMalId(source: String, id: String): Int? {
        val url = "https://arm.haglund.dev/api/v2/$source".toHttpUrl().newBuilder()
            .addQueryParameter("id", id)
            .addQueryParameter("include", "myanimelist")
            .build()
        val body = fetchBody(Request.Builder().url(url).build()) ?: return null
        val result = try {
            if (body.trimStart().startsWith("[")) JSONArray(body).optJSONObject(0) else JSONObject(body)
        } catch (_: JSONException) {
            null
        }
        return result?.optInt("myanimelist")?.takeIf { it > 0 }
    }

    private fun fetchJikanCast(malId: Int): List<MetaCastMember> {
        val request = Request.Builder().url("https://api.jikan.moe/v4/anime/$malId/characters").build()
        val entries = fetchBody(request)?.let(::jsonObject)?.optJSONArray("data")
        return entries.objects().sortedBy { it.text("role") != "Main" }.mapNotNull { entry ->
            val character = entry.optJSONObject("character") ?: return@mapNotNull null
            val name = character.text("name") ?: return@mapNotNull null
            val image = character.optJSONObject("images")?.optJSONObject("jpg")
            val actor = entry.optJSONArray("voice_actors").objects().firstOrNull { it.text("language") == "Japanese" }
                ?.optJSONObject("person")?.text("name")
            MetaCastMember(name, character = actor, photo = image?.text("image_url"))
        }.distinctBy { it.name }.take(CAST_LIMIT).toList()
    }

    private fun fetchAniListCast(variables: JSONObject): List<MetaCastMember> =
        aniList(CAST_QUERY, variables)?.optJSONObject("Media")?.optJSONObject("characters")?.optJSONArray("edges")
            .objects().mapNotNull { edge ->
                val node = edge.optJSONObject("node") ?: return@mapNotNull null
                val name = node.optJSONObject("name")?.text("full") ?: return@mapNotNull null
                val image = node.optJSONObject("image")
                val actor = edge.optJSONArray("voiceActors")?.optJSONObject(0)?.optJSONObject("name")?.text("full")
                MetaCastMember(name, character = actor, photo = image?.text("large") ?: image?.text("medium"))
            }.distinctBy { it.name }.take(CAST_LIMIT).toList()

    private fun findAniListId(title: String, titles: List<String>, year: Int?): Int? {
        val variables = JSONObject().put("search", title).apply { year?.let { put("year", it) } }
        val names = titles.map(::normalizeSearchTitle).filter(String::isNotBlank).toSet()
        val matches = aniList(SEARCH_QUERY, variables)?.optJSONObject("Page")?.optJSONArray("media").objects()
            .filter { result ->
                val candidate = result.optJSONObject("title") ?: return@filter false
                listOfNotNull(candidate.text("english"), candidate.text("romaji"), candidate.text("native"))
                    .any { normalizeSearchTitle(it) in names }
            }
            .map { it.optInt("id") }.filter { it > 0 }.distinct().toList()
        return matches.singleOrNull()
    }

    private fun aniList(query: String, variables: JSONObject): JSONObject? {
        val payload = JSONObject().put("query", query).put("variables", variables).toString()
        val request = Request.Builder().url("https://graphql.anilist.co")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()
        return fetchBody(request)?.let(::jsonObject)?.optJSONObject("data")
    }

    private fun fetchBody(request: Request): String? = try {
        http.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }
    } catch (_: IOException) {
        null
    }

    private fun jsonObject(body: String): JSONObject? = try {
        JSONObject(body)
    } catch (_: JSONException) {
        null
    }

    private fun animeId(contentId: String, source: String): Int? =
        contentId.takeIf { it.substringBefore(':').equals(source, ignoreCase = true) }
            ?.substringAfter(':')?.substringBefore(':')?.toIntOrNull()?.takeIf { it > 0 }

    private fun JSONArray?.objects(): Sequence<JSONObject> = sequence {
        val entries = this@objects ?: return@sequence
        for (index in 0 until entries.length()) {
            entries.optJSONObject(index)?.let { yield(it) }
        }
    }

    private fun JSONObject.text(key: String): String? =
        (opt(key) as? String)?.takeIf(String::isNotBlank)
}

private const val CAST_LIMIT = 20
private val STAFF_QUERY = """
    query (${'$'}name: String!) {
        Page(perPage: 8) {
            staff(search: ${'$'}name, sort: SEARCH_MATCH) {
                name { full native }
                characters(perPage: 6, sort: FAVOURITES_DESC) {
                    nodes { name { full } image { large } }
                }
            }
        }
    }
""".trimIndent()

private val CAST_QUERY = """
    query (${'$'}id: Int, ${'$'}mal: Int) {
        Media(type: ANIME, id: ${'$'}id, idMal: ${'$'}mal) {
            characters(perPage: 25, sort: [ROLE, RELEVANCE, ID]) {
                edges {
                    node { name { full } image { large medium } }
                    voiceActors(language: JAPANESE) { name { full } }
                }
            }
        }
    }
""".trimIndent()

private val SEARCH_QUERY = """
    query (${'$'}search: String!, ${'$'}year: Int) {
        Page(perPage: 8) {
            media(type: ANIME, search: ${'$'}search, seasonYear: ${'$'}year, sort: SEARCH_MATCH) {
                id
                title { english romaji native }
            }
        }
    }
""".trimIndent()
